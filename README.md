# TrustHire — Fake Job Advertisement & Recruitment Fraud Detection

TrustHire is a full-stack job verification and recruitment fraud intelligence platform designed to protect students and job seekers from fake job postings, impersonated recruiters, misleading salary claims, registration fee scams, and malicious application links.

## Architecture

```text
React Risk Dashboard (Vite + TypeScript)
   │  REST / JSON (/api/*)
   ▼
Spring Boot Verification Services (Java 21)
   ├── Job Submission & Orchestration
   ├── Recruiter Verification & Domain Challenge
   ├── Company Registry Validation
   ├── Composite Risk Scoring & Explainability
   ├── Community Fraud Reporting
   └── Admin Investigation & Moderation Console
   │
   ├──► Python FastAPI NLP & Threat-Intel Worker (:8001)
   │      ├── EMSCAD + Synthetic TF-IDF/LogisticRegression Classifier
   │      ├── Linguistic Fee/Urgency/Salary Scam Rules
   │      └── URLhaus & PhishTank Intelligence + Domain Heuristics
   │
   └──► PostgreSQL (:5432)  [or local H2 PostgreSQL-compatibility mode]
```

## Core Modules & Enhancements Implemented

1. **Job Advertisement Submission, URL Auto-Import & PDF Scanner** (`POST /api/jobs/analyze`, `POST /api/jobs/import-url`, `POST /api/jobs/analyze-pdf`) — Captures full posting metadata, imports Schema.org `JobPosting` / OpenGraph metadata from URLs (with SSRF protection), and scans uploaded Offer Letter PDFs for hidden links, fees, and UPI payment handles.
2. **Recruiter Verification** (`GET /api/recruiters`, `POST /api/recruiters/{id}/challenge`, `POST /api/recruiters/{id}/verify`) — Flags disposable/free webmail domains, corporate domain mismatches, newly registered domains (RDAP), brand impersonation, prior fraud reports, and supports a simulated domain-challenge verification workflow.
3. **Company Profile Validation** (`GET /api/companies`, `POST /api/companies/{id}/verify`) — Validates employer registry status, official website domain alignment, registration numbers, and company profile completeness.
4. **URL & Domain Analysis** (`POST /api/urls/check`) — Extracts URLs from descriptions/application fields and checks them against **URLhaus** recent feeds, **PhishTank** (configurable feed/API key + controlled test indicators), RDAP domain age, URL shorteners, IPv4 links, suspicious TLDs, and brand typosquatting.
5. **Text-Based Fraud Detection** (`nlp-worker/app/nlp_model.py`, `linguistic_analyzer.py`) — Calibrated soft-voting ensemble (`LogisticRegression` + `MultinomialNB` on TF-IDF 1–2 grams + EMSCAD structural features) alongside explicit rule-based detectors for registration/deposit fees, WhatsApp/Telegram interviews, ID/bank harvesting, urgency pressure, and misleading salary claims.
6. **Risk Scoring & Explanation** (`RiskScoringService.java`) — Produces a weighted 0–100 composite score across 6 dimensions (`LOW`, `MEDIUM`, `HIGH`, `CRITICAL`) with critical overrides, explainable risk factors, highlighted scam phrases, and student safety recommendations.
7. **Community Reporting with Anti-Spam Guard** (`POST /api/jobs/{id}/reports`, `POST /api/reports/{id}/upvote`) — Lets job seekers report suspicious listings by category (`REGISTRATION_FEE`, `FAKE_RECRUITER`, `PHISHING_URL`, `MISLEADING_SALARY`, `IDENTITY_HARVESTING`) with per-alias deduplication (`409 Conflict`) and 5-minute rate-limiting.
8. **Admin Investigation, Moderation & JWT RBAC** (`POST /api/auth/login`, `GET /api/admin/queue`, `POST /api/admin/jobs/{id}/decision`, `GET /api/admin/audit-logs`) — Protects moderation, company validation, and recruiter challenge actions behind Spring Security JWT RBAC (`ROLE_ADMIN`). Default demo accounts: `admin` / `TrustHireAdmin!2026` and `student` / `TrustHireStudent!2026`.

## Datasets & Threat Intelligence

- **EMSCAD (Employment Scam Aegean Dataset)**: Drop Kaggle's `fake_job_postings.csv` into `nlp-worker/data/raw/fake_job_postings.csv` to train on the full EMSCAD dataset automatically. Out of the box, `nlp-worker/data/dataset_builder.py` generates a balanced EMSCAD-schema synthetic dataset (`synthetic_emscad_jobs.csv`) covering both classic EMSCAD patterns and modern student/UPI/WhatsApp/crypto recruitment scams.
- **URLhaus & PhishTank**: Controlled deterministic test indicators are seeded in `nlp-worker/data/threat_intel_seed.json`, and `/threat-intel/sync` pulls recent live indicators from URLhaus (and PhishTank when `PHISHTANK_API_KEY` or `PHISHTANK_FEED_URL` is configured).

## Running with Docker Compose (PostgreSQL + Full Stack)

```bash
docker compose up --build
```

- Risk Dashboard: http://localhost:5173
- Spring Boot API: http://localhost:8080/api/dashboard
- Python NLP Worker: http://localhost:8001/health

## Running Locally on Windows (No Docker/PostgreSQL Required)

Spring Boot defaults to **H2 in PostgreSQL compatibility mode** (`MODE=PostgreSQL`), or you can enable real PostgreSQL via `--spring.profiles.active=postgres`.

1. **Start Python NLP Worker**:
   ```powershell
   cd nlp-worker
   python -m uvicorn app.main:app --host 0.0.0.0 --port 8001
   ```
2. **Start Spring Boot Backend** (using Maven or the included `scripts/start-local.ps1`):
   ```powershell
   cd backend
   mvn spring-boot:run
   ```
3. **Start React Dashboard**:
   ```powershell
   cd frontend
   npm run dev
   ```

Or launch all three together in background jobs with:
```powershell
.\scripts\start-local.ps1
```

## Verification & Tests

- Python NLP Worker: `cd nlp-worker && python -m pytest -v`
- Spring Boot Integration Suite: `cd backend && mvn test`
- Frontend TypeScript + Production Build: `cd frontend && npm run build`
