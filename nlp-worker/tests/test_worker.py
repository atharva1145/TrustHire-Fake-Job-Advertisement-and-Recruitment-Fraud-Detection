import io
from fastapi.testclient import TestClient
from reportlab.pdfgen import canvas

from app.main import app
from app.threat_intel import _parse_job_html


def _build_pdf_bytes(lines: list[str]) -> bytes:
    buf = io.BytesIO()
    c = canvas.Canvas(buf)
    y = 750
    for line in lines:
        c.drawString(50, y, line)
        y -= 20
    c.save()
    return buf.getvalue()


def test_health_retrain_and_metrics():
    with TestClient(app) as client:
        train_resp = client.post("/train")
        assert train_resp.status_code == 200
        metrics = train_resp.json()
        assert "Calibrated Ensemble" in metrics["model_type"]
        assert metrics["accuracy"] >= 0.85
        assert metrics["f1_score"] >= 0.85

        resp = client.get("/health")
        assert resp.status_code == 200
        assert resp.json()["model_loaded"] is True


def test_fraudulent_job_detection_with_fee_phishing_and_domain_age():
    with TestClient(app) as client:
        payload = {
            "title": "Urgent Remote Data Entry - Rs 45,000 Weekly",
            "company_name": "Google",
            "company_website": "https://google.com",
            "company_profile": "",
            "description": (
                "No interview required! Instant joining. Pay Rs 1499 refundable registration fee "
                "and contact HR on WhatsApp. Apply at https://google-hr-onboarding.click/verify"
            ),
            "requirements": "No experience needed. Must pay upfront fee.",
            "salary_min": 90000,
            "salary_max": 140000,
            "salary_currency": "USD",
            "salary_period": "YEAR",
            "experience_level": "Entry level",
            "telecommuting": True,
            "has_company_logo": False,
            "application_url": "https://google-hr-onboarding.click/verify",
            "recruiter_email": "hr.desk@mailinator.com",
        }
        resp = client.post("/analyze", json=payload)
        assert resp.status_code == 200
        res = resp.json()
        assert res["nlp_score"] >= 70
        assert res["linguistic_score"] >= 60
        assert res["url_risk_score"] >= 90
        codes = {s["code"] for s in res["signals"]}
        assert "REGISTRATION_FEE_REQUEST" in codes
        assert "OFF_PLATFORM_INTERVIEW" in codes
        assert res["recruiter_domain_intel"]["is_disposable_email"] is True
        assert res["url_checks"][0]["phishtank_hit"] is True
        assert res["url_checks"][0]["domain_age_days"] == 7
        assert any("Newly registered domain" in f for f in res["url_checks"][0]["flags"])


def test_legitimate_job_low_risk():
    with TestClient(app) as client:
        payload = {
            "title": "Junior Backend Engineer (Java / Spring Boot)",
            "company_name": "Acme Cloud Systems",
            "company_website": "https://acmecloud.io",
            "company_profile": (
                "Acme Cloud Systems builds enterprise observability software for distributed "
                "engineering teams since 2018 with SOC2 certification."
            ),
            "description": (
                "Develop REST microservices using Java 21, Spring Boot, and PostgreSQL. "
                "Participate in code reviews and write JUnit integration tests. "
                "Never pay any fee during our recruitment process."
            ),
            "requirements": "Bachelor's degree in Computer Science, familiarity with Java, SQL, and Git.",
            "benefits": "Health insurance, paid time off, learning stipend.",
            "salary_min": 65000,
            "salary_max": 85000,
            "salary_currency": "USD",
            "salary_period": "YEAR",
            "experience_level": "Entry level",
            "telecommuting": False,
            "has_company_logo": True,
            "application_url": "https://acmecloud.io/careers/junior-backend",
            "recruiter_email": "talent@acmecloud.io",
        }
        resp = client.post("/analyze", json=payload)
        assert resp.status_code == 200
        res = resp.json()
        assert res["nlp_score"] <= 35
        assert res["linguistic_score"] <= 20
        assert res["url_risk_score"] == 0
        assert res["recruiter_domain_intel"]["matches_company_domain"] is True
        assert res["recruiter_domain_intel"]["domain_age_days"] == 2450


def test_pdf_offer_letter_scan_and_url_ssrf_guard():
    with TestClient(app) as client:
        pdf_bytes = _build_pdf_bytes([
            "OFFER LETTER - GLOBAL TECH SOLUTIONS",
            "Congratulations! Direct selection with no interview required.",
            "Pay Rs 2500 refundable registration fee via UPI: scamhr@okicici",
            "Contact HR on WhatsApp or visit http://pay-registration-fee.top/apply",
            "Contact: hr.offers@mailinator.com",
        ])
        resp = client.post(
            "/analyze-pdf",
            files={"file": ("offer_letter.pdf", pdf_bytes, "application/pdf")},
            data={"company_name": "Global Tech Solutions"},
        )
        assert resp.status_code == 200
        data = resp.json()
        assert data["page_count"] == 1
        assert "scamhr@okicici" in data["extracted_upi_ids"]
        assert "hr.offers@mailinator.com" in data["extracted_emails"]
        assert data["analysis"]["linguistic_score"] >= 80
        assert data["analysis"]["url_risk_score"] >= 90

        ssrf = client.post("/import-url", json={"url": "http://127.0.0.1:8001/health"})
        assert ssrf.status_code == 400


def test_html_job_posting_jsonld_parser():
    html = """
    <html><head>
      <title>Ignored Title</title>
      <script type="application/ld+json">
      {
        "@context": "https://schema.org/",
        "@type": "JobPosting",
        "title": "Cloud Security Intern",
        "employmentType": "INTERN",
        "description": "<p>Join our security engineering team.</p>",
        "hiringOrganization": {"@type": "Organization", "name": "Acme Cloud Systems"},
        "jobLocation": {"@type": "Place", "address": {"addressLocality": "Austin", "addressRegion": "TX", "addressCountry": "US"}}
      }
      </script>
    </head><body></body></html>
    """
    parsed = _parse_job_html("https://acmecloud.io/jobs/123", html)
    assert parsed.title == "Cloud Security Intern"
    assert parsed.company_name == "Acme Cloud Systems"
    assert parsed.location == "Austin, TX, US"
    assert "security engineering team" in parsed.description
