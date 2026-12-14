import React, { useState } from "react";
import { AlertTriangle, CheckCircle2, Flag, Globe, ShieldAlert, ThumbsUp, X } from "lucide-react";
import { api } from "../api/client";
import type { JobAnalysis } from "../types";
import { RiskBadge, ScoreBar, riskColor } from "./RiskBadge";

interface Props {
  job: JobAnalysis;
  onClose: () => void;
  onUpdated: (updated: JobAnalysis) => void;
}

export const JobDetailDrawer: React.FC<Props> = ({ job, onClose, onUpdated }) => {
  const [alias, setAlias] = useState("student_reporter");
  const [reason, setReason] = useState("REGISTRATION_FEE");
  const [details, setDetails] = useState("");
  const [evidenceUrl, setEvidenceUrl] = useState("");
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState("");

  const handleReport = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!details.trim()) return;
    setSubmitting(true);
    setError("");
    try {
      const updated = await api.submitReport(job.id, {
        reporterAlias: alias || "anonymous",
        reasonCategory: reason,
        details,
        evidenceUrl: evidenceUrl || undefined,
      });
      onUpdated(updated);
      setDetails("");
      setEvidenceUrl("");
    } catch (err) {
      setError(err instanceof Error ? err.message : "Failed to submit report");
    } finally {
      setSubmitting(false);
    }
  };

  const handleUpvote = async (reportId: number) => {
    try {
      await api.upvoteReport(reportId);
      const refreshed = await api.getJob(job.id);
      onUpdated(refreshed);
    } catch {
      // ignore
    }
  };

  const handleQuickModeration = async (newStatus: string) => {
    setSubmitting(true);
    try {
      const updated = await api.decideJob(job.id, {
        adminActor: "trusthire-admin",
        newStatus,
        notes: `Quick moderation action (${newStatus}) from Forensic Detail Drawer.`,
      });
      onUpdated(updated);
    } catch (err) {
      setError(err instanceof Error ? err.message : "Moderation update failed");
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="modal-backdrop" onClick={onClose}>
      <div className="modal-drawer" onClick={(e) => e.stopPropagation()}>
        <div style={{ display: "flex", justifyContent: "space-between", alignItems: "flex-start", gap: "1rem", marginBottom: "1rem" }}>
          <div>
            <div style={{ display: "flex", gap: "0.5rem", alignItems: "center", flexWrap: "wrap", marginBottom: "0.35rem" }}>
              <RiskBadge value={job.riskLevel} label={`${job.riskLevel} (${job.overallRiskScore}/100)`} />
              <RiskBadge value={job.moderationStatus} />
            </div>
            <h2 style={{ margin: 0, fontSize: "1.25rem" }}>{job.title}</h2>
            <div className="muted" style={{ fontSize: "0.86rem", marginTop: "0.2rem" }}>
              {job.companyName || "Unknown Company"} • {job.location || "Unspecified Location"} • Recruiter:{" "}
              {job.recruiterEmail || "N/A"}
            </div>
          </div>
          <button className="btn btn-sm" onClick={onClose} aria-label="Close detail">
            <X size={16} /> Close
          </button>
        </div>

        <div className={`alert-banner alert-${job.riskLevel}`}>
          <div style={{ fontWeight: 700, marginBottom: "0.2rem", display: "flex", alignItems: "center", gap: "0.4rem" }}>
            <ShieldAlert size={16} /> Safety Guidance
          </div>
          <div>{job.recommendedAction}</div>
          <div style={{ marginTop: "0.35rem", fontSize: "0.82rem", opacity: 0.9 }}>{job.summaryExplanation}</div>
        </div>

        <div className="grid-2" style={{ gridTemplateColumns: "1fr 1fr", marginBottom: "1rem" }}>
          <div className="card">
            <h4 style={{ marginTop: 0, marginBottom: "0.75rem" }}>6-Dimension Risk Breakdown</h4>
            <ScoreBar label="NLP Fraud Classifier (EMSCAD)" score={job.scoreBreakdown.nlpScore} />
            <ScoreBar label="Linguistic & Fee Signals" score={job.scoreBreakdown.linguisticScore} />
            <ScoreBar label="Recruiter Verification Risk" score={job.scoreBreakdown.recruiterRiskScore} />
            <ScoreBar label="Company Validation Risk" score={job.scoreBreakdown.companyRiskScore} />
            <ScoreBar label="URL & Domain Threat Intel" score={job.scoreBreakdown.urlRiskScore} />
            <ScoreBar label="Community Reporting Risk" score={job.scoreBreakdown.communityRiskScore} />
          </div>

          <div className="card">
            <h4 style={{ marginTop: 0, marginBottom: "0.75rem" }}>Entity Verification Status</h4>
            <div style={{ display: "grid", gap: "0.55rem", fontSize: "0.85rem" }}>
              <div>
                <span className="muted">Company Registry: </span>
                <RiskBadge value={job.companyVerificationStatus} />
              </div>
              <div>
                <span className="muted">Recruiter Identity: </span>
                <RiskBadge value={job.recruiterVerificationStatus} />
              </div>
              <div>
                <span className="muted">NLP Fraud Probability: </span>
                <strong style={{ color: riskColor(job.overallRiskScore) }}>
                  {(job.nlpFraudProbability * 100).toFixed(1)}%
                </strong>
              </div>
              <div>
                <span className="muted">Salary Assessment: </span>
                <span>{job.salaryReason || "No anomaly flagged"}</span>
              </div>
              {job.highlightedPhrases.length > 0 && (
                <div>
                  <div className="muted" style={{ marginBottom: "0.3rem" }}>Matched Fraud Phrases:</div>
                  <div className="pill-row">
                    {job.highlightedPhrases.map((p, idx) => (
                      <span key={idx} className="chip chip-danger">
                        {p}
                      </span>
                    ))}
                  </div>
                </div>
              )}
            </div>
          </div>
        </div>

        {/* Explainable Factors */}
        <div className="card" style={{ marginBottom: "1rem" }}>
          <h4 style={{ marginTop: 0, marginBottom: "0.65rem" }}>Explainable Risk Factors ({job.factors.length})</h4>
          {job.factors.length === 0 ? (
            <div className="muted" style={{ fontSize: "0.86rem" }}>
              <CheckCircle2 size={15} style={{ verticalAlign: "middle", marginRight: "0.35rem", color: "#4ade80" }} />
              No risk factors triggered.
            </div>
          ) : (
            <div style={{ display: "grid", gap: "0.55rem" }}>
              {job.factors.map((f, i) => (
                <div
                  key={i}
                  style={{
                    padding: "0.6rem 0.75rem",
                    borderRadius: "8px",
                    background: "#0f172a",
                    border: "1px solid var(--border)",
                  }}
                >
                  <div style={{ display: "flex", justifyContent: "space-between", alignItems: "center", gap: "0.5rem" }}>
                    <strong style={{ fontSize: "0.86rem" }}>{f.title}</strong>
                    <div style={{ display: "flex", gap: "0.35rem", alignItems: "center" }}>
                      <span className="chip">{f.category}</span>
                      <RiskBadge value={f.severity} label={`${f.severity} (+${f.scoreImpact})`} />
                    </div>
                  </div>
                  <div className="muted" style={{ fontSize: "0.81rem", marginTop: "0.25rem" }}>
                    {f.evidence}
                  </div>
                </div>
              ))}
            </div>
          )}
        </div>

        {/* URL & Domain Analysis */}
        {job.urlChecks.length > 0 && (
          <div className="card" style={{ marginBottom: "1rem" }}>
            <h4 style={{ marginTop: 0, marginBottom: "0.65rem" }}>
              <Globe size={15} style={{ verticalAlign: "middle", marginRight: "0.4rem" }} />
              URL & Threat Intelligence Checks (URLhaus / PhishTank)
            </h4>
            <div style={{ display: "grid", gap: "0.5rem" }}>
              {job.urlChecks.map((u, idx) => (
                <div key={idx} style={{ padding: "0.6rem", background: "#0f172a", borderRadius: "8px", border: "1px solid var(--border)" }}>
                  <div style={{ display: "flex", justifyContent: "space-between", alignItems: "center", flexWrap: "wrap", gap: "0.4rem" }}>
                    <code style={{ fontSize: "0.8rem", wordBreak: "break-all" }}>{u.url}</code>
                    <RiskBadge value={u.verdict} label={`${u.verdict} (${u.risk_score}/100)`} />
                  </div>
                  <div className="pill-row" style={{ marginTop: "0.35rem" }}>
                    {u.urlhaus_hit && <span className="chip chip-danger">URLhaus Match</span>}
                    {u.phishtank_hit && <span className="chip chip-danger">PhishTank Match</span>}
                    {typeof u.domain_age_days === "number" && (
                      <span className={`chip ${u.domain_age_days < 60 ? "chip-danger" : ""}`}>
                        RDAP Age: {u.domain_age_days}d
                      </span>
                    )}
                    {u.flags.map((fl, j) => (
                      <span key={j} className="chip">
                        {fl}
                      </span>
                    ))}
                  </div>
                </div>
              ))}
            </div>
          </div>
        )}

        {/* Advertisement Text */}
        <div className="card" style={{ marginBottom: "1rem" }}>
          <h4 style={{ marginTop: 0, marginBottom: "0.5rem" }}>Submitted Job Advertisement</h4>
          <p style={{ margin: "0 0 0.5rem", fontSize: "0.86rem", whiteSpace: "pre-wrap" }}>{job.description}</p>
          {job.requirements && (
            <p className="muted" style={{ margin: 0, fontSize: "0.82rem" }}>
              <strong>Requirements:</strong> {job.requirements}
            </p>
          )}
        </div>

        {/* Community Reporting */}
        <div className="card" style={{ marginBottom: "1rem" }}>
          <h4 style={{ marginTop: 0, marginBottom: "0.65rem" }}>
            <Flag size={15} style={{ verticalAlign: "middle", marginRight: "0.4rem" }} />
            Community Fraud Reports ({job.reports.length})
          </h4>
          {job.reports.length > 0 && (
            <div style={{ display: "grid", gap: "0.5rem", marginBottom: "0.9rem" }}>
              {job.reports.map((r) => (
                <div key={r.id} style={{ padding: "0.6rem", background: "#0f172a", borderRadius: "8px", border: "1px solid var(--border)" }}>
                  <div style={{ display: "flex", justifyContent: "space-between", alignItems: "center" }}>
                    <div>
                      <strong style={{ fontSize: "0.84rem" }}>{r.reporterAlias}</strong>{" "}
                      <span className="chip">{r.reasonCategory}</span>{" "}
                      <span className="muted" style={{ fontSize: "0.76rem" }}>({r.status})</span>
                    </div>
                    <button className="btn btn-sm" onClick={() => handleUpvote(r.id)}>
                      <ThumbsUp size={13} /> {r.upvotes}
                    </button>
                  </div>
                  <div style={{ fontSize: "0.83rem", marginTop: "0.3rem" }}>{r.details}</div>
                </div>
              ))}
            </div>
          )}

          <form onSubmit={handleReport} style={{ display: "grid", gap: "0.65rem" }}>
            <div style={{ fontWeight: 600, fontSize: "0.85rem" }}>Report Suspicious Activity on This Listing</div>
            <div className="form-grid">
              <div className="field">
                <label>Your Name / Student Alias</label>
                <input value={alias} onChange={(e) => setAlias(e.target.value)} required />
              </div>
              <div className="field">
                <label>Fraud Reason Category</label>
                <select value={reason} onChange={(e) => setReason(e.target.value)}>
                  <option value="REGISTRATION_FEE">Registration / Security Fee Requested</option>
                  <option value="FAKE_RECRUITER">Fake Recruiter / Impersonation</option>
                  <option value="PHISHING_URL">Phishing or Malicious URL</option>
                  <option value="MISLEADING_SALARY">Misleading Salary Claim</option>
                  <option value="IDENTITY_HARVESTING">ID / Bank Credential Harvesting</option>
                  <option value="OTHER">Other Fraud Indicator</option>
                </select>
              </div>
            </div>
            <div className="field">
              <label>Evidence / What happened?</label>
              <textarea
                rows={2}
                placeholder="Describe fee demands, WhatsApp messages, or suspicious links..."
                value={details}
                onChange={(e) => setDetails(e.target.value)}
                required
              />
            </div>
            <div className="field">
              <label>Suspicious URL / Payment Link (optional)</label>
              <input
                placeholder="https://..."
                value={evidenceUrl}
                onChange={(e) => setEvidenceUrl(e.target.value)}
              />
            </div>
            {error && <div style={{ color: "#f87171", fontSize: "0.82rem" }}>{error}</div>}
            <div>
              <button className="btn btn-danger" type="submit" disabled={submitting}>
                <AlertTriangle size={15} /> {submitting ? "Submitting..." : "Submit Community Fraud Report"}
              </button>
            </div>
          </form>
        </div>

        {/* Quick Admin Decisions */}
        <div className="card">
          <h4 style={{ marginTop: 0, marginBottom: "0.65rem" }}>Admin Investigation & Moderation</h4>
          <div className="pill-row" style={{ marginBottom: "0.75rem" }}>
            <button className="btn btn-sm btn-danger" disabled={submitting} onClick={() => handleQuickModeration("CONFIRMED_FRAUD")}>
              Confirm Fraud
            </button>
            <button className="btn btn-sm btn-danger" disabled={submitting} onClick={() => handleQuickModeration("TAKEDOWN_ISSUED")}>
              Issue Takedown
            </button>
            <button className="btn btn-sm btn-success" disabled={submitting} onClick={() => handleQuickModeration("VERIFIED_SAFE")}>
              Mark Verified Safe
            </button>
          </div>
          {job.moderationHistory.length > 0 && (
            <div style={{ display: "grid", gap: "0.4rem", fontSize: "0.8rem" }}>
              {job.moderationHistory.map((m) => (
                <div key={m.id} className="muted">
                  <strong>{m.adminActor}</strong>: {m.previousStatus} → <strong>{m.newStatus}</strong> — {m.notes}
                </div>
              ))}
            </div>
          )}
        </div>
      </div>
    </div>
  );
};
