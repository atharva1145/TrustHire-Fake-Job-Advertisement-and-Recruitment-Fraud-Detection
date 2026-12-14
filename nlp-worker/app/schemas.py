from __future__ import annotations

from typing import List, Optional
from pydantic import BaseModel, Field


class AnalyzeJobRequest(BaseModel):
    title: str = Field(..., min_length=1)
    company_name: str = ""
    company_website: str = ""
    company_profile: str = ""
    description: str = Field(..., min_length=1)
    requirements: str = ""
    benefits: str = ""
    salary_min: Optional[float] = None
    salary_max: Optional[float] = None
    salary_currency: str = "USD"
    salary_period: str = "YEAR"
    employment_type: str = ""
    experience_level: str = ""
    location: str = ""
    telecommuting: bool = False
    has_company_logo: bool = False
    application_url: str = ""
    recruiter_email: str = ""
    recruiter_name: str = ""
    recruiter_phone: str = ""
    recruiter_profile_url: str = ""


class LinguisticSignal(BaseModel):
    code: str
    category: str
    severity: str  # LOW, MEDIUM, HIGH, CRITICAL
    weight: int
    title: str
    evidence: str
    matched_terms: List[str] = Field(default_factory=list)


class SalaryAnalysisResult(BaseModel):
    suspicious: bool
    score: int  # 0-100
    annualized_min_usd: Optional[float] = None
    annualized_max_usd: Optional[float] = None
    reason: str


class UrlCheckResult(BaseModel):
    url: str
    domain: str
    risk_score: int  # 0-100
    verdict: str  # SAFE, SUSPICIOUS, MALICIOUS
    urlhaus_hit: bool = False
    phishtank_hit: bool = False
    domain_age_days: Optional[int] = None
    flags: List[str] = Field(default_factory=list)
    threat_source: Optional[str] = None


class DomainIntelResult(BaseModel):
    domain: str
    is_disposable_email: bool = False
    is_free_webmail: bool = False
    matches_company_domain: Optional[bool] = None
    has_mx_record: Optional[bool] = None
    has_a_record: Optional[bool] = None
    domain_age_days: Optional[int] = None
    brand_impersonation_target: Optional[str] = None
    notes: List[str] = Field(default_factory=list)


class AnalyzeJobResponse(BaseModel):
    nlp_fraud_probability: float  # 0.0 - 1.0
    nlp_score: int  # 0 - 100
    linguistic_score: int  # 0 - 100
    url_risk_score: int  # 0 - 100
    dataset_source: str
    signals: List[LinguisticSignal] = Field(default_factory=list)
    highlighted_phrases: List[str] = Field(default_factory=list)
    salary_analysis: SalaryAnalysisResult
    url_checks: List[UrlCheckResult] = Field(default_factory=list)
    recruiter_domain_intel: Optional[DomainIntelResult] = None
    extracted_urls: List[str] = Field(default_factory=list)
    top_model_features: List[str] = Field(default_factory=list)


class AnalyzeUrlRequest(BaseModel):
    url: str
    company_name: str = ""
    company_website: str = ""


class ImportJobUrlRequest(BaseModel):
    url: str = Field(..., min_length=5)


class ImportJobUrlResponse(BaseModel):
    source_url: str
    title: str
    company_name: str
    company_website: str
    location: str
    employment_type: str
    description: str
    application_url: str


class PdfScanResponse(BaseModel):
    filename: str
    page_count: int
    extracted_title: str
    extracted_text_preview: str
    extracted_emails: List[str] = Field(default_factory=list)
    extracted_upi_ids: List[str] = Field(default_factory=list)
    analysis: AnalyzeJobResponse


class ModelMetrics(BaseModel):
    model_type: str
    dataset_source: str
    sample_count: int
    fraud_count: int
    legit_count: int
    accuracy: float
    precision: float
    recall: float
    f1_score: float
    roc_auc: float
    top_fraud_terms: List[str]
    top_legit_terms: List[str]
    trained_at: str


class ThreatIntelStatus(BaseModel):
    urlhaus_count: int
    phishtank_count: int
    last_sync_at: Optional[str] = None
    last_sync_status: str
    urlhaus_source: str
    phishtank_source: str
