-- TrustHire PostgreSQL Reference Schema
-- Core tables for Job Verification, Recruiter & Company Validation,
-- Threat Intelligence, Risk Scoring & Explanation, Community Reporting, and Moderation.

CREATE TABLE IF NOT EXISTS user_accounts (
    id                  BIGSERIAL PRIMARY KEY,
    username            VARCHAR(64) NOT NULL UNIQUE,
    password_hash       VARCHAR(255) NOT NULL,
    role                VARCHAR(32) NOT NULL DEFAULT 'STUDENT',
    created_at          TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS companies (
    id                  BIGSERIAL PRIMARY KEY,
    name                VARCHAR(255) NOT NULL,
    official_domain     VARCHAR(255),
    website_url         VARCHAR(512),
    registration_number VARCHAR(128),
    industry            VARCHAR(128),
    profile_description TEXT,
    verification_status VARCHAR(32) NOT NULL DEFAULT 'UNVERIFIED', -- VERIFIED, UNVERIFIED, FLAGGED
    domain_age_days     INTEGER,
    created_at          TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS recruiters (
    id                  BIGSERIAL PRIMARY KEY,
    full_name           VARCHAR(255),
    email               VARCHAR(255) NOT NULL UNIQUE,
    email_domain        VARCHAR(255),
    phone               VARCHAR(64),
    profile_url         VARCHAR(512),
    company_id          BIGINT REFERENCES companies(id),
    verification_status VARCHAR(32) NOT NULL DEFAULT 'UNVERIFIED', -- VERIFIED, PENDING_CHALLENGE, UNVERIFIED, FLAGGED
    challenge_token     VARCHAR(64),
    is_disposable_email BOOLEAN NOT NULL DEFAULT FALSE,
    is_free_webmail     BOOLEAN NOT NULL DEFAULT FALSE,
    fraud_report_count  INTEGER NOT NULL DEFAULT 0,
    created_at          TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS job_postings (
    id                  BIGSERIAL PRIMARY KEY,
    title               VARCHAR(255) NOT NULL,
    company_id          BIGINT REFERENCES companies(id),
    recruiter_id        BIGINT REFERENCES recruiters(id),
    company_name        VARCHAR(255),
    company_website     VARCHAR(512),
    company_profile     TEXT,
    description         TEXT NOT NULL,
    requirements        TEXT,
    benefits            TEXT,
    salary_min          DOUBLE PRECISION,
    salary_max          DOUBLE PRECISION,
    salary_currency     VARCHAR(16) DEFAULT 'USD',
    salary_period       VARCHAR(16) DEFAULT 'YEAR',
    employment_type     VARCHAR(64),
    experience_level    VARCHAR(64),
    location            VARCHAR(255),
    telecommuting       BOOLEAN NOT NULL DEFAULT FALSE,
    has_company_logo    BOOLEAN NOT NULL DEFAULT FALSE,
    application_url     VARCHAR(1024),
    recruiter_email     VARCHAR(255),
    recruiter_name      VARCHAR(255),
    recruiter_phone     VARCHAR(64),
    recruiter_profile_url VARCHAR(512),
    moderation_status   VARCHAR(32) NOT NULL DEFAULT 'ACTIVE', -- ACTIVE, UNDER_REVIEW, VERIFIED_SAFE, CONFIRMED_FRAUD, TAKEDOWN_ISSUED
    overall_risk_score  INTEGER NOT NULL DEFAULT 0,
    risk_level          VARCHAR(16) NOT NULL DEFAULT 'LOW', -- LOW, MEDIUM, HIGH, CRITICAL
    community_report_count INTEGER NOT NULL DEFAULT 0,
    created_at          TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS risk_assessments (
    id                      BIGSERIAL PRIMARY KEY,
    job_id                  BIGINT NOT NULL REFERENCES job_postings(id) ON DELETE CASCADE,
    overall_score           INTEGER NOT NULL,
    risk_level              VARCHAR(16) NOT NULL,
    nlp_score               INTEGER NOT NULL,
    linguistic_score        INTEGER NOT NULL,
    recruiter_risk_score    INTEGER NOT NULL,
    company_risk_score      INTEGER NOT NULL,
    url_risk_score          INTEGER NOT NULL,
    community_risk_score    INTEGER NOT NULL,
    nlp_fraud_probability   DOUBLE PRECISION NOT NULL,
    summary_explanation     TEXT NOT NULL,
    recommended_action      TEXT NOT NULL,
    highlighted_phrases_json TEXT,
    url_checks_json         TEXT,
    salary_reason           TEXT,
    assessed_at             TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS risk_factors (
    id                  BIGSERIAL PRIMARY KEY,
    assessment_id       BIGINT NOT NULL REFERENCES risk_assessments(id) ON DELETE CASCADE,
    code                VARCHAR(64) NOT NULL,
    category            VARCHAR(32) NOT NULL, -- LINGUISTIC, RECRUITER, COMPANY, URL, COMMUNITY
    severity            VARCHAR(16) NOT NULL, -- LOW, MEDIUM, HIGH, CRITICAL
    score_impact        INTEGER NOT NULL,
    title               VARCHAR(255) NOT NULL,
    evidence            TEXT NOT NULL
);

CREATE TABLE IF NOT EXISTS community_reports (
    id                  BIGSERIAL PRIMARY KEY,
    job_id              BIGINT NOT NULL REFERENCES job_postings(id) ON DELETE CASCADE,
    reporter_alias      VARCHAR(128) NOT NULL,
    reason_category     VARCHAR(64) NOT NULL, -- REGISTRATION_FEE, FAKE_RECRUITER, PHISHING_URL, MISLEADING_SALARY, IDENTITY_HARVESTING, OTHER
    details             TEXT NOT NULL,
    evidence_url        VARCHAR(1024),
    status              VARCHAR(32) NOT NULL DEFAULT 'OPEN', -- OPEN, VALIDATED, DISMISSED
    upvotes             INTEGER NOT NULL DEFAULT 1,
    created_at          TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS moderation_actions (
    id                  BIGSERIAL PRIMARY KEY,
    job_id              BIGINT NOT NULL REFERENCES job_postings(id) ON DELETE CASCADE,
    admin_actor         VARCHAR(128) NOT NULL,
    previous_status     VARCHAR(32) NOT NULL,
    new_status          VARCHAR(32) NOT NULL,
    notes               TEXT NOT NULL,
    created_at          TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_jobs_risk_level ON job_postings(risk_level);
CREATE INDEX IF NOT EXISTS idx_jobs_moderation_status ON job_postings(moderation_status);
CREATE INDEX IF NOT EXISTS idx_reports_job_id ON community_reports(job_id);
CREATE INDEX IF NOT EXISTS idx_assessments_job_id ON risk_assessments(job_id);
