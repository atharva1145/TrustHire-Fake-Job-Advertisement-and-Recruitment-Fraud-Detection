from __future__ import annotations

import os
from contextlib import asynccontextmanager

from fastapi import FastAPI, File, Form, HTTPException, UploadFile

from app.linguistic_analyzer import analyze_linguistic_signals
from app.nlp_model import FraudNlpClassifier
from app.pdf_scanner import extract_pdf_offer_content
from app.schemas import (
    AnalyzeJobRequest,
    AnalyzeJobResponse,
    AnalyzeUrlRequest,
    ImportJobUrlRequest,
    ImportJobUrlResponse,
    LinguisticSignal,
    ModelMetrics,
    PdfScanResponse,
    ThreatIntelStatus,
    UrlCheckResult,
)
from app.threat_intel import ThreatIntelEngine

classifier = FraudNlpClassifier()
threat_intel = ThreatIntelEngine()


@asynccontextmanager
async def lifespan(_: FastAPI):
    classifier.ensure_loaded()
    if os.getenv("THREAT_INTEL_SYNC_ON_STARTUP", "false").lower() == "true":
        threat_intel.sync_live_feeds()
    yield


app = FastAPI(
    title="TrustHire NLP & Threat Intelligence Worker",
    version="1.1.0",
    lifespan=lifespan,
)


@app.get("/health")
def health() -> dict:
    classifier.ensure_loaded()
    return {
        "status": "UP",
        "model_loaded": classifier.classifier is not None,
        "dataset_source": classifier.metrics.dataset_source if classifier.metrics else "unloaded",
        "threat_intel": threat_intel.status().model_dump(),
    }


@app.post("/analyze", response_model=AnalyzeJobResponse)
def analyze_job(req: AnalyzeJobRequest) -> AnalyzeJobResponse:
    classifier.ensure_loaded()
    prob, top_features = classifier.predict(
        title=req.title,
        company_profile=req.company_profile,
        description=req.description,
        requirements=req.requirements,
        benefits=req.benefits,
        employment_type=req.employment_type,
        telecommuting=req.telecommuting,
        has_company_logo=req.has_company_logo,
    )

    ling_score, signals, highlights, salary_res = analyze_linguistic_signals(
        title=req.title,
        company_profile=req.company_profile,
        description=req.description,
        requirements=req.requirements,
        benefits=req.benefits,
        salary_min=req.salary_min,
        salary_max=req.salary_max,
        salary_currency=req.salary_currency,
        salary_period=req.salary_period,
        experience_level=req.experience_level,
    )

    extracted_urls = threat_intel.extract_urls(
        [req.application_url, req.recruiter_profile_url, req.description, req.requirements, req.benefits]
    )
    url_checks = [
        threat_intel.check_url(u, company_name=req.company_name, company_website=req.company_website)
        for u in extracted_urls
    ]
    url_risk_score = max((c.risk_score for c in url_checks), default=0)

    recruiter_domain_intel = threat_intel.inspect_recruiter_domain(
        recruiter_email=req.recruiter_email,
        company_name=req.company_name,
        company_website=req.company_website,
        run_dns=os.getenv("ENABLE_LIVE_DNS", "false").lower() == "true",
    )

    nlp_score = int(round(prob * 100))
    return AnalyzeJobResponse(
        nlp_fraud_probability=round(prob, 4),
        nlp_score=nlp_score,
        linguistic_score=ling_score,
        url_risk_score=url_risk_score,
        dataset_source=classifier.metrics.dataset_source if classifier.metrics else "unknown",
        signals=signals,
        highlighted_phrases=highlights,
        salary_analysis=salary_res,
        url_checks=url_checks,
        recruiter_domain_intel=recruiter_domain_intel,
        extracted_urls=extracted_urls,
        top_model_features=top_features,
    )


@app.post("/analyze-url", response_model=UrlCheckResult)
def analyze_url(req: AnalyzeUrlRequest) -> UrlCheckResult:
    return threat_intel.check_url(req.url, company_name=req.company_name, company_website=req.company_website)


@app.post("/import-url", response_model=ImportJobUrlResponse)
def import_job_url(req: ImportJobUrlRequest) -> ImportJobUrlResponse:
    try:
        return threat_intel.import_job_from_url(req.url)
    except ValueError as exc:
        raise HTTPException(status_code=400, detail=str(exc)) from exc
    except Exception as exc:
        raise HTTPException(status_code=502, detail=f"Failed to import job URL: {exc}") from exc


@app.post("/analyze-pdf", response_model=PdfScanResponse)
async def analyze_offer_pdf(
    file: UploadFile = File(...),
    company_name: str = Form(""),
    recruiter_email: str = Form(""),
) -> PdfScanResponse:
    if not file.filename or not file.filename.lower().endswith(".pdf"):
        raise HTTPException(status_code=400, detail="Only .pdf files are supported.")
    pdf_bytes = await file.read()
    if len(pdf_bytes) > 5 * 1024 * 1024:
        raise HTTPException(status_code=413, detail="PDF file exceeds 5 MB limit.")

    try:
        page_count, text, embedded_urls, emails, upi_ids = extract_pdf_offer_content(pdf_bytes)
    except Exception as exc:
        raise HTTPException(status_code=400, detail=f"Unable to parse PDF: {exc}") from exc

    if not text.strip() and not embedded_urls:
        raise HTTPException(status_code=422, detail="No extractable text or URLs found in PDF.")

    first_line = next((ln.strip() for ln in text.splitlines() if len(ln.strip()) > 4), "Uploaded Offer Letter PDF")
    combined_desc = text + ("\nEmbedded links: " + " ".join(embedded_urls) if embedded_urls else "")
    chosen_email = recruiter_email.strip() or (emails[0] if emails else "")

    analysis = analyze_job(
        AnalyzeJobRequest(
            title=first_line[:140],
            company_name=company_name,
            description=combined_desc[:6000] or "Offer letter attachment",
            application_url=embedded_urls[0] if embedded_urls else "",
            recruiter_email=chosen_email,
        )
    )
    if upi_ids:
        analysis.signals.append(
            LinguisticSignal(
                code="PDF_UPI_PAYMENT_HANDLE",
                category="LINGUISTIC",
                severity="CRITICAL",
                weight=45,
                title="Offer letter PDF contains UPI payment handle/link",
                evidence=f"Detected payment handle(s) inside PDF: {', '.join(upi_ids[:4])}",
                matched_terms=upi_ids,
            )
        )
        analysis.linguistic_score = min(100, analysis.linguistic_score + 40)
        analysis.highlighted_phrases = list(dict.fromkeys(analysis.highlighted_phrases + upi_ids))

    return PdfScanResponse(
        filename=file.filename,
        page_count=page_count,
        extracted_title=first_line[:140],
        extracted_text_preview=text[:600],
        extracted_emails=emails,
        extracted_upi_ids=upi_ids,
        analysis=analysis,
    )


@app.post("/train", response_model=ModelMetrics)
def retrain_model() -> ModelMetrics:
    return classifier.train()


@app.get("/model/metrics", response_model=ModelMetrics)
def model_metrics() -> ModelMetrics:
    classifier.ensure_loaded()
    assert classifier.metrics is not None
    return classifier.metrics


@app.get("/threat-intel/status", response_model=ThreatIntelStatus)
def threat_intel_status() -> ThreatIntelStatus:
    return threat_intel.status()


@app.post("/threat-intel/sync", response_model=ThreatIntelStatus)
def threat_intel_sync() -> ThreatIntelStatus:
    return threat_intel.sync_live_feeds()
