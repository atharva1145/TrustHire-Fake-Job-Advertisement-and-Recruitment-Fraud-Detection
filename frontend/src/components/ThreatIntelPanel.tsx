import React, { useState } from "react";
import { Brain, Globe, RefreshCw, Search } from "lucide-react";
import { api } from "../api/client";
import type { DashboardSummary, UrlCheck } from "../types";
import { RiskBadge } from "./RiskBadge";

export const ThreatIntelPanel: React.FC<{
  summary: DashboardSummary;
  onRefresh: () => void;
}> = ({ summary, onRefresh }) => {
  const [urlInput, setUrlInput] = useState("https://google-hr-onboarding.click/verify");
  const [companyName, setCompanyName] = useState("Google");
  const [urlResult, setUrlResult] = useState<UrlCheck | null>(null);
  const [syncing, setSyncing] = useState(false);
  const [checking, setChecking] = useState(false);

  const metrics = summary.nlpModelMetrics;
  const intel = summary.threatIntelStatus;

  const handleCheckUrl = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!urlInput.trim()) return;
    setChecking(true);
    try {
      const res = await api.checkUrl(urlInput.trim(), companyName);
      setUrlResult(res);
    } finally {
      setChecking(false);
    }
  };

  const handleSync = async () => {
    setSyncing(true);
    try {
      await api.syncThreatIntel();
      onRefresh();
    } finally {
      setSyncing(false);
    }
  };

  return (
    <div style={{ display: "grid", gap: "1rem" }}>
      <div className="grid-2">
        <div className="card">
          <div style={{ display: "flex", justifyContent: "space-between", alignItems: "center", marginBottom: "0.75rem" }}>
            <h3 style={{ margin: 0, display: "flex", alignItems: "center", gap: "0.45rem" }}>
              <Globe size={18} /> Threat Intelligence Feeds (URLhaus &amp; PhishTank)
            </h3>
            <button className="btn btn-sm" onClick={handleSync} disabled={syncing}>
              <RefreshCw size={13} /> {syncing ? "Syncing..." : "Sync Feeds"}
            </button>
          </div>
          {!summary.nlpWorkerOnline ? (
            <div className="alert-banner alert-MEDIUM">
              Python NLP &amp; Threat Intel Worker is offline; Spring Boot fallback scanner is active.
            </div>
          ) : (
            <div style={{ display: "grid", gap: "0.55rem", fontSize: "0.86rem" }}>
              <div>
                <span className="muted">URLhaus Malicious Indicators: </span>
                <strong>{intel.urlhaus_count ?? 0}</strong>{" "}
                <span className="chip">{intel.urlhaus_source}</span>
              </div>
              <div>
                <span className="muted">PhishTank Phishing Indicators: </span>
                <strong>{intel.phishtank_count ?? 0}</strong>{" "}
                <span className="chip">{intel.phishtank_source}</span>
              </div>
              <div>
                <span className="muted">Last Sync Status: </span>
                <code>{intel.last_sync_status || "seeded"}</code>
              </div>
            </div>
          )}

          <hr style={{ borderColor: "var(--border)", margin: "1rem 0" }} />

          <form onSubmit={handleCheckUrl} style={{ display: "grid", gap: "0.65rem" }}>
            <div style={{ fontWeight: 600, fontSize: "0.88rem" }}>URL &amp; Domain Scanner (Module 4)</div>
            <div className="form-grid">
              <div className="field">
                <label>URL to Inspect</label>
                <input value={urlInput} onChange={(e) => setUrlInput(e.target.value)} />
              </div>
              <div className="field">
                <label>Claimed Employer Name (for Typosquat Check)</label>
                <input value={companyName} onChange={(e) => setCompanyName(e.target.value)} />
              </div>
            </div>
            <div className="pill-row">
              <button className="btn btn-primary btn-sm" type="submit" disabled={checking}>
                <Search size={13} /> {checking ? "Scanning..." : "Scan URL"}
              </button>
              <button
                type="button"
                className="btn btn-sm"
                onClick={() => setUrlInput("http://urlhaus-test.trusthire.local/payload")}
              >
                Test URLhaus Hit
              </button>
              <button
                type="button"
                className="btn btn-sm"
                onClick={() => setUrlInput("https://phishtest.trusthire.local/claim")}
              >
                Test PhishTank Hit
              </button>
            </div>
          </form>

          {urlResult && (
            <div style={{ marginTop: "0.85rem", padding: "0.75rem", background: "#0f172a", borderRadius: "8px", border: "1px solid var(--border)" }}>
              <div style={{ display: "flex", justifyContent: "space-between", alignItems: "center", gap: "0.5rem" }}>
                <strong>{urlResult.domain}</strong>
                <RiskBadge value={urlResult.verdict} label={`${urlResult.verdict} (${urlResult.risk_score}/100)`} />
              </div>
              <div className="pill-row" style={{ marginTop: "0.4rem" }}>
                {urlResult.urlhaus_hit && <span className="chip chip-danger">URLhaus Match</span>}
                {urlResult.phishtank_hit && <span className="chip chip-danger">PhishTank Match</span>}
                {urlResult.flags.map((f, i) => (
                  <span key={i} className="chip">{f}</span>
                ))}
                {urlResult.flags.length === 0 && <span className="chip">No threat indicators matched</span>}
              </div>
            </div>
          )}
        </div>

        <div className="card">
          <h3 style={{ marginTop: 0, display: "flex", alignItems: "center", gap: "0.45rem" }}>
            <Brain size={18} /> EMSCAD + Synthetic NLP Classifier Metrics (Module 5)
          </h3>
          {metrics.status === "OFFLINE" ? (
            <div className="muted">NLP worker metrics unavailable while worker is offline.</div>
          ) : (
            <div style={{ display: "grid", gap: "0.65rem", fontSize: "0.86rem" }}>
              <div>
                <span className="muted">Model: </span>
                <strong>{metrics.model_type}</strong>
              </div>
              <div>
                <span className="muted">Dataset: </span>
                <strong>{metrics.dataset_source}</strong> ({metrics.fraud_count} fraud / {metrics.legit_count} legit)
              </div>
              <div className="kpi-grid" style={{ gridTemplateColumns: "repeat(4, 1fr)", marginBottom: 0 }}>
                <div className="card" style={{ padding: "0.6rem" }}>
                  <div className="kpi-label">Accuracy</div>
                  <div style={{ fontSize: "1.25rem", fontWeight: 700 }}>{((metrics.accuracy ?? 0) * 100).toFixed(1)}%</div>
                </div>
                <div className="card" style={{ padding: "0.6rem" }}>
                  <div className="kpi-label">Precision</div>
                  <div style={{ fontSize: "1.25rem", fontWeight: 700 }}>{((metrics.precision ?? 0) * 100).toFixed(1)}%</div>
                </div>
                <div className="card" style={{ padding: "0.6rem" }}>
                  <div className="kpi-label">Recall</div>
                  <div style={{ fontSize: "1.25rem", fontWeight: 700 }}>{((metrics.recall ?? 0) * 100).toFixed(1)}%</div>
                </div>
                <div className="card" style={{ padding: "0.6rem" }}>
                  <div className="kpi-label">F1 / AUC</div>
                  <div style={{ fontSize: "1.25rem", fontWeight: 700 }}>
                    {((metrics.f1_score ?? 0) * 100).toFixed(0)}% / {((metrics.roc_auc ?? 0) * 100).toFixed(0)}%
                  </div>
                </div>
              </div>

              <div>
                <div className="muted" style={{ fontSize: "0.78rem", marginBottom: "0.3rem" }}>Top Fraud Predictive N-grams</div>
                <div className="pill-row">
                  {(metrics.top_fraud_terms || []).map((t) => (
                    <span key={t} className="chip chip-danger">{t}</span>
                  ))}
                </div>
              </div>
              <div>
                <div className="muted" style={{ fontSize: "0.78rem", marginBottom: "0.3rem" }}>Top Legitimate Predictive N-grams</div>
                <div className="pill-row">
                  {(metrics.top_legit_terms || []).map((t) => (
                    <span key={t} className="chip">{t}</span>
                  ))}
                </div>
              </div>
            </div>
          )}
        </div>
      </div>
    </div>
  );
};
