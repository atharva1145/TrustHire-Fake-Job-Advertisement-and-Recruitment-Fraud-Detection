import React, { useState } from "react";
import { FileUp, Link2, Play, ShieldCheck, Sparkles } from "lucide-react";
import { api } from "../api/client";
import type { JobAnalysis, JobSubmissionPayload, PdfAnalysisResult } from "../types";
import { RiskBadge, ScoreBar } from "./RiskBadge";

const PRESETS: Array<{ label: string; payload: JobSubmissionPayload }> = [
  {
    label: "Registration Fee + WhatsApp Scam",
    payload: {
      title: "Urgent Remote Data Entry Executive - Daily Payout",
      companyName: "Apex Digital Staffing",
      companyWebsite: "",
      companyProfile: "",
      description:
        "URGENT HIRING - NO INTERVIEW! Work 2 hours daily typing PDFs and earn Rs 45,000 weekly. Pay a refundable registration fee of Rs 1,499 for portal activation. Contact HR manager strictly on WhatsApp at http://pay-registration-fee.top/apply",
      requirements: "No experience needed. Pay refundable security deposit via UPI.",
      benefits: "Daily bank transfer, instant joining bonus.",
      salaryMin: 85000,
      salaryMax: 135000,
      salaryCurrency: "USD",
      salaryPeriod: "YEAR",
      employmentType: "Part-time",
      experienceLevel: "Entry level",
      location: "Work From Home",
      telecommuting: true,
      hasCompanyLogo: false,
      applicationUrl: "http://pay-registration-fee.top/apply",
      recruiterEmail: "hr.urgent@mailinator.com",
      recruiterName: "Vikram HR",
      recruiterPhone: "+91-90000-44556",
      recruiterProfileUrl: "",
    },
  },
  {
    label: "Brand Impersonation + PhishTank URL",
    payload: {
      title: "Microsoft Remote Campus Internship ($4500/mo)",
      companyName: "Microsoft",
      companyWebsite: "https://microsoft-hr-verify.xyz",
      companyProfile: "",
      description:
        "Direct selection without coding interview! Submit Aadhaar/SSN, bank account number, and pay $30 background verification fee at https://phishtest.trusthire.local/claim before midnight.",
      requirements: "Any student. Fast action required within 24 hours.",
      benefits: "Guaranteed PPO and free MacBook kit.",
      salaryMin: 54000,
      salaryMax: 60000,
      salaryCurrency: "USD",
      salaryPeriod: "YEAR",
      employmentType: "Internship",
      experienceLevel: "Internship",
      location: "Remote",
      telecommuting: true,
      hasCompanyLogo: false,
      applicationUrl: "https://phishtest.trusthire.local/claim",
      recruiterEmail: "msft.campus.hr@gmail.com",
      recruiterName: "Microsoft Hiring Desk",
      recruiterPhone: "",
      recruiterProfileUrl: "",
    },
  },
  {
    label: "Telegram Crypto Task Scam",
    payload: {
      title: "Part-Time App Rating & Hotel Review Specialist",
      companyName: "StarLight Promotions",
      companyWebsite: "",
      companyProfile: "",
      description:
        "Earn $300 to $800 per day liking videos and rating apps! Join our Telegram mentor at https://t.me/fastcash_hr_desk immediately. Initial refundable deposit of $50 in USDT required to unlock VIP tasks.",
      requirements: "Telegram account and crypto wallet. Limited 10 seats left today!",
      benefits: "Instant USDT payout, 30 minutes daily.",
      salaryMin: 110000,
      salaryMax: 180000,
      salaryCurrency: "USD",
      salaryPeriod: "YEAR",
      employmentType: "Part-time",
      experienceLevel: "Not Applicable",
      location: "Online Only",
      telecommuting: true,
      hasCompanyLogo: false,
      applicationUrl: "https://t.me/fastcash_hr_desk",
      recruiterEmail: "mentor@yopmail.com",
      recruiterName: "Elena CryptoHR",
      recruiterPhone: "",
      recruiterProfileUrl: "",
    },
  },
  {
    label: "Legitimate Backend Software Engineer",
    payload: {
      title: "Software Engineer I (Java / Spring Boot)",
      companyName: "Acme Cloud Systems",
      companyWebsite: "https://acmecloud.io",
      companyProfile:
        "Acme Cloud Systems builds enterprise observability software for distributed engineering teams since 2018 with SOC2 certification.",
      description:
        "Design and maintain Java 21 / Spring Boot microservices backed by PostgreSQL. Collaborate in two-week sprints, write integration tests, and participate in code reviews. Never pay any fee during our hiring process.",
      requirements: "Bachelor's in Computer Science, knowledge of Java, SQL, REST APIs, and Git.",
      benefits: "Medical coverage, PF/401k match, annual learning stipend.",
      salaryMin: 68000,
      salaryMax: 88000,
      salaryCurrency: "USD",
      salaryPeriod: "YEAR",
      employmentType: "Full-time",
      experienceLevel: "Entry level",
      location: "Bengaluru, IN",
      telecommuting: false,
      hasCompanyLogo: true,
      applicationUrl: "https://acmecloud.io/careers/swe-1",
      recruiterEmail: "priya.nair@acmecloud.io",
      recruiterName: "Priya Nair",
      recruiterPhone: "+91-80-4012-9900",
      recruiterProfileUrl: "https://www.linkedin.com/in/priya-nair-talent",
    },
  },
];

interface Props {
  onAnalyzed: (result: JobAnalysis) => void;
  onOpenDetail: (job: JobAnalysis) => void;
}

export const JobSubmitAnalyzer: React.FC<Props> = ({ onAnalyzed, onOpenDetail }) => {
  const [form, setForm] = useState<JobSubmissionPayload>(PRESETS[0].payload);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState("");
  const [result, setResult] = useState<JobAnalysis | null>(null);
  const [importUrl, setImportUrl] = useState("");
  const [importing, setImporting] = useState(false);
  const [pdfMeta, setPdfMeta] = useState<PdfAnalysisResult["pdfScan"] | null>(null);

  const setField = <K extends keyof JobSubmissionPayload>(key: K, value: JobSubmissionPayload[K]) => {
    setForm((prev) => ({ ...prev, [key]: value }));
  };

  const handleImportUrl = async () => {
    if (!importUrl.trim()) return;
    setImporting(true);
    setError("");
    try {
      const draft = await api.importJobUrl(importUrl.trim());
      setForm((prev) => ({
        ...prev,
        title: draft.title || prev.title,
        companyName: draft.company_name || prev.companyName,
        companyWebsite: draft.company_website || prev.companyWebsite,
        location: draft.location || prev.location,
        employmentType: draft.employment_type || prev.employmentType,
        description: draft.description || prev.description,
        applicationUrl: draft.application_url || importUrl.trim(),
      }));
    } catch (err) {
      setError(err instanceof Error ? err.message : "Failed to import job URL");
    } finally {
      setImporting(false);
    }
  };

  const handlePdfUpload = async (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    if (!file) return;
    setLoading(true);
    setError("");
    setPdfMeta(null);
    try {
      const res = await api.analyzeOfferPdf(file, form.companyName, form.recruiterEmail);
      setPdfMeta(res.pdfScan);
      setResult(res.jobAnalysis);
      onAnalyzed(res.jobAnalysis);
    } catch (err) {
      setError(err instanceof Error ? err.message : "PDF offer scan failed");
    } finally {
      setLoading(false);
      e.target.value = "";
    }
  };

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setLoading(true);
    setError("");
    setPdfMeta(null);
    try {
      const res = await api.analyzeJob(form);
      setResult(res);
      onAnalyzed(res);
    } catch (err) {
      setError(err instanceof Error ? err.message : "Analysis failed");
    } finally {
      setLoading(false);
    }
  };

  return (
    <div>
      <div className="card" style={{ marginBottom: "1rem" }}>
        <div style={{ display: "flex", justifyContent: "space-between", alignItems: "center", flexWrap: "wrap", gap: "0.75rem" }}>
          <div>
            <h3 style={{ margin: 0 }}>Analyze & Verify a Job Advertisement or Offer Letter PDF</h3>
            <div className="muted" style={{ fontSize: "0.84rem" }}>
              Runs EMSCAD NLP classification, linguistic fee/scam detection, recruiter & company validation, RDAP age & URLhaus/PhishTank intel.
            </div>
          </div>
          <div className="pill-row">
            {PRESETS.map((p) => (
              <button
                key={p.label}
                type="button"
                className="btn btn-sm"
                onClick={() => {
                  setForm(p.payload);
                  setResult(null);
                  setPdfMeta(null);
                }}
              >
                <Sparkles size={13} /> {p.label}
              </button>
            ))}
          </div>
        </div>

        <div className="form-grid" style={{ marginTop: "0.85rem", alignItems: "end" }}>
          <div className="field">
            <label>Auto-Import from Job Posting URL</label>
            <div style={{ display: "flex", gap: "0.45rem" }}>
              <input
                placeholder="https://company.com/careers/role"
                value={importUrl}
                onChange={(e) => setImportUrl(e.target.value)}
              />
              <button type="button" className="btn btn-sm" onClick={handleImportUrl} disabled={importing}>
                <Link2 size={14} /> {importing ? "Importing..." : "Import URL"}
              </button>
            </div>
          </div>

          <div className="field">
            <label>Scan Offer Letter PDF (extracts text, links &amp; UPI handles)</label>
            <label className="btn btn-sm" style={{ cursor: "pointer", width: "fit-content" }}>
              <FileUp size={14} /> Upload &amp; Scan Offer PDF
              <input type="file" accept="application/pdf,.pdf" onChange={handlePdfUpload} style={{ display: "none" }} />
            </label>
          </div>
        </div>
      </div>

      {pdfMeta && (
        <div className="card" style={{ marginBottom: "1rem" }}>
          <div style={{ fontWeight: 700, fontSize: "0.88rem", marginBottom: "0.35rem" }}>
            PDF Extraction Summary: {pdfMeta.filename} ({pdfMeta.page_count} page{pdfMeta.page_count === 1 ? "" : "s"})
          </div>
          <div className="pill-row">
            {pdfMeta.extracted_upi_ids.map((u) => (
              <span key={u} className="chip chip-danger">UPI Payment Handle: {u}</span>
            ))}
            {pdfMeta.extracted_emails.map((em) => (
              <span key={em} className="chip">Email: {em}</span>
            ))}
          </div>
        </div>
      )}

      <div className="grid-2" style={{ gridTemplateColumns: result ? "1.15fr 0.85fr" : "1fr" }}>
        <form className="card" onSubmit={handleSubmit} style={{ display: "grid", gap: "0.85rem" }}>
          <div className="form-grid">
            <div className="field">
              <label>Job Title *</label>
              <input value={form.title} onChange={(e) => setField("title", e.target.value)} required />
            </div>
            <div className="field">
              <label>Location</label>
              <input value={form.location} onChange={(e) => setField("location", e.target.value)} />
            </div>
            <div className="field">
              <label>Company Name</label>
              <input value={form.companyName} onChange={(e) => setField("companyName", e.target.value)} />
            </div>
            <div className="field">
              <label>Official Company Website</label>
              <input value={form.companyWebsite} onChange={(e) => setField("companyWebsite", e.target.value)} placeholder="https://company.com" />
            </div>
            <div className="field">
              <label>Recruiter Email</label>
              <input value={form.recruiterEmail} onChange={(e) => setField("recruiterEmail", e.target.value)} placeholder="hr@company.com" />
            </div>
            <div className="field">
              <label>Recruiter Name</label>
              <input value={form.recruiterName} onChange={(e) => setField("recruiterName", e.target.value)} />
            </div>
            <div className="field">
              <label>Recruiter LinkedIn / Profile URL</label>
              <input value={form.recruiterProfileUrl} onChange={(e) => setField("recruiterProfileUrl", e.target.value)} />
            </div>
            <div className="field">
              <label>Application URL</label>
              <input value={form.applicationUrl} onChange={(e) => setField("applicationUrl", e.target.value)} />
            </div>
          </div>

          <div className="form-grid">
            <div className="field">
              <label>Salary Min</label>
              <input
                type="number"
                value={form.salaryMin ?? ""}
                onChange={(e) => setField("salaryMin", e.target.value ? Number(e.target.value) : undefined)}
              />
            </div>
            <div className="field">
              <label>Salary Max</label>
              <input
                type="number"
                value={form.salaryMax ?? ""}
                onChange={(e) => setField("salaryMax", e.target.value ? Number(e.target.value) : undefined)}
              />
            </div>
            <div className="field">
              <label>Currency / Period</label>
              <div style={{ display: "flex", gap: "0.4rem" }}>
                <select value={form.salaryCurrency} onChange={(e) => setField("salaryCurrency", e.target.value)}>
                  <option value="USD">USD</option>
                  <option value="INR">INR</option>
                  <option value="EUR">EUR</option>
                  <option value="GBP">GBP</option>
                </select>
                <select value={form.salaryPeriod} onChange={(e) => setField("salaryPeriod", e.target.value)}>
                  <option value="YEAR">YEAR</option>
                  <option value="MONTH">MONTH</option>
                  <option value="WEEK">WEEK</option>
                  <option value="HOUR">HOUR</option>
                </select>
              </div>
            </div>
            <div className="field">
              <label>Experience Level</label>
              <select value={form.experienceLevel} onChange={(e) => setField("experienceLevel", e.target.value)}>
                <option value="Internship">Internship</option>
                <option value="Entry level">Entry level</option>
                <option value="Associate">Associate</option>
                <option value="Mid-Senior level">Mid-Senior level</option>
                <option value="Not Applicable">Not Applicable</option>
              </select>
            </div>
          </div>

          <div className="field">
            <label>Company Profile / Background</label>
            <textarea rows={2} value={form.companyProfile} onChange={(e) => setField("companyProfile", e.target.value)} />
          </div>

          <div className="field">
            <label>Job Description *</label>
            <textarea rows={4} value={form.description} onChange={(e) => setField("description", e.target.value)} required />
          </div>

          <div className="form-grid">
            <div className="field">
              <label>Requirements</label>
              <textarea rows={2} value={form.requirements} onChange={(e) => setField("requirements", e.target.value)} />
            </div>
            <div className="field">
              <label>Benefits</label>
              <textarea rows={2} value={form.benefits} onChange={(e) => setField("benefits", e.target.value)} />
            </div>
          </div>

          <div style={{ display: "flex", gap: "1.2rem", alignItems: "center", flexWrap: "wrap" }}>
            <label style={{ display: "inline-flex", alignItems: "center", gap: "0.4rem", fontSize: "0.85rem" }}>
              <input type="checkbox" checked={form.telecommuting} onChange={(e) => setField("telecommuting", e.target.checked)} />
              Remote / Telecommuting
            </label>
            <label style={{ display: "inline-flex", alignItems: "center", gap: "0.4rem", fontSize: "0.85rem" }}>
              <input type="checkbox" checked={form.hasCompanyLogo} onChange={(e) => setField("hasCompanyLogo", e.target.checked)} />
              Verified Company Logo Present
            </label>
          </div>

          {error && <div style={{ color: "#f87171", fontSize: "0.85rem" }}>{error}</div>}

          <div>
            <button className="btn btn-primary" type="submit" disabled={loading}>
              <Play size={15} /> {loading ? "Running Multi-Module Verification..." : "Verify Job Advertisement"}
            </button>
          </div>
        </form>

        {result && (
          <div className="card" style={{ display: "flex", flexDirection: "column", gap: "0.85rem" }}>
            <div style={{ display: "flex", justifyContent: "space-between", alignItems: "center" }}>
              <div>
                <div className="muted" style={{ fontSize: "0.78rem", textTransform: "uppercase" }}>
                  Composite Fraud Risk Score
                </div>
                <div style={{ fontSize: "2.3rem", fontWeight: 800, lineHeight: 1.1 }}>
                  {result.overallRiskScore}
                  <span style={{ fontSize: "1rem", color: "var(--muted)" }}>/100</span>
                </div>
              </div>
              <RiskBadge value={result.riskLevel} />
            </div>

            <div className={`alert-banner alert-${result.riskLevel}`} style={{ marginBottom: 0 }}>
              <strong>Recommendation:</strong> {result.recommendedAction}
            </div>

            <div>
              <ScoreBar label="NLP Fraud Classifier" score={result.scoreBreakdown.nlpScore} />
              <ScoreBar label="Linguistic & Fee Signals" score={result.scoreBreakdown.linguisticScore} />
              <ScoreBar label="Recruiter Risk" score={result.scoreBreakdown.recruiterRiskScore} />
              <ScoreBar label="Company Risk" score={result.scoreBreakdown.companyRiskScore} />
              <ScoreBar label="URL & Domain Risk" score={result.scoreBreakdown.urlRiskScore} />
            </div>

            {result.highlightedPhrases.length > 0 && (
              <div>
                <div className="muted" style={{ fontSize: "0.78rem", marginBottom: "0.3rem" }}>Detected Fraud Phrases</div>
                <div className="pill-row">
                  {result.highlightedPhrases.map((p, idx) => (
                    <span key={idx} className="chip chip-danger">
                      {p}
                    </span>
                  ))}
                </div>
              </div>
            )}

            <div>
              <div className="muted" style={{ fontSize: "0.78rem", marginBottom: "0.35rem" }}>
                Top Explainable Factors ({result.factors.length})
              </div>
              <div style={{ display: "grid", gap: "0.45rem" }}>
                {result.factors.slice(0, 5).map((f, i) => (
                  <div key={i} style={{ fontSize: "0.81rem", padding: "0.5rem", background: "#0f172a", borderRadius: "8px", border: "1px solid var(--border)" }}>
                    <div style={{ display: "flex", justifyContent: "space-between", gap: "0.5rem" }}>
                      <strong>{f.title}</strong>
                      <RiskBadge value={f.severity} />
                    </div>
                    <div className="muted" style={{ marginTop: "0.15rem" }}>{f.evidence}</div>
                  </div>
                ))}
              </div>
            </div>

            <button className="btn" type="button" onClick={() => onOpenDetail(result)}>
              <ShieldCheck size={15} /> Open Full Forensic Report & Reporting Drawer
            </button>
          </div>
        )}
      </div>
    </div>
  );
};
