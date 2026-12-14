import React, { useCallback, useEffect, useState } from "react";
import {
  Activity,
  AlertOctagon,
  CheckCircle,
  FileSearch,
  Globe,
  LayoutDashboard,
  Lock,
  LogOut,
  Shield,
  ShieldAlert,
  UserCheck,
} from "lucide-react";
import { api, getStoredSession } from "./api/client";
import { AdminConsole } from "./components/AdminConsole";
import { JobDetailDrawer } from "./components/JobDetailDrawer";
import { JobSubmitAnalyzer } from "./components/JobSubmitAnalyzer";
import { RiskBadge, riskColor } from "./components/RiskBadge";
import { ThreatIntelPanel } from "./components/ThreatIntelPanel";
import { VerificationCenter } from "./components/VerificationCenter";
import type { AuthSession, DashboardSummary, JobAnalysis } from "./types";

type Tab = "overview" | "analyze" | "verification" | "intel" | "admin";

export function App() {
  const [tab, setTab] = useState<Tab>("overview");
  const [summary, setSummary] = useState<DashboardSummary | null>(null);
  const [jobs, setJobs] = useState<JobAnalysis[]>([]);
  const [riskFilter, setRiskFilter] = useState("ALL");
  const [searchTerm, setSearchTerm] = useState("");
  const [selectedJob, setSelectedJob] = useState<JobAnalysis | null>(null);
  const [error, setError] = useState("");
  const [session, setSession] = useState<AuthSession | null>(() => getStoredSession());
  const [showAuthModal, setShowAuthModal] = useState(false);
  const [loginUser, setLoginUser] = useState("admin");
  const [loginPass, setLoginPass] = useState("TrustHireAdmin!2026");
  const [authError, setAuthError] = useState("");

  const handleLogin = async (e: React.FormEvent) => {
    e.preventDefault();
    setAuthError("");
    try {
      const s = await api.login(loginUser, loginPass);
      setSession(s);
      setShowAuthModal(false);
      refreshAll();
    } catch (err) {
      setAuthError(err instanceof Error ? err.message : "Login failed");
    }
  };

  const handleLogout = () => {
    api.logout();
    setSession(null);
  };

  const refreshAll = useCallback(async () => {
    try {
      setError("");
      const [sum, jobList] = await Promise.all([
        api.getDashboard(),
        api.listJobs(riskFilter === "ALL" ? undefined : riskFilter),
      ]);
      setSummary(sum);
      setJobs(jobList);
    } catch (e) {
      setError(e instanceof Error ? e.message : "Failed to reach TrustHire backend API");
    }
  }, [riskFilter]);

  useEffect(() => {
    refreshAll();
  }, [refreshAll]);

  const filteredJobs = jobs.filter((j) => {
    if (!searchTerm.trim()) return true;
    const q = searchTerm.toLowerCase();
    return (
      j.title.toLowerCase().includes(q) ||
      (j.companyName || "").toLowerCase().includes(q) ||
      (j.recruiterEmail || "").toLowerCase().includes(q)
    );
  });

  return (
    <div className="app-shell">
      <header className="topbar">
        <div className="brand">
          <div className="brand-icon">
            <Shield size={20} />
          </div>
          <div>
            <h1>TrustHire</h1>
            <span>Fake Job Advertisement &amp; Recruitment Fraud Detection</span>
          </div>
        </div>

        <nav className="nav-tabs">
          <button className={`nav-btn ${tab === "overview" ? "active" : ""}`} onClick={() => setTab("overview")}>
            <LayoutDashboard size={15} /> Risk Dashboard
          </button>
          <button className={`nav-btn ${tab === "analyze" ? "active" : ""}`} onClick={() => setTab("analyze")}>
            <FileSearch size={15} /> Verify Job Ad
          </button>
          <button className={`nav-btn ${tab === "verification" ? "active" : ""}`} onClick={() => setTab("verification")}>
            <UserCheck size={15} /> Recruiters &amp; Companies
          </button>
          <button className={`nav-btn ${tab === "intel" ? "active" : ""}`} onClick={() => setTab("intel")}>
            <Globe size={15} /> Threat Intel &amp; NLP
          </button>
          <button className={`nav-btn ${tab === "admin" ? "active" : ""}`} onClick={() => setTab("admin")}>
            <ShieldAlert size={15} /> Admin Moderation
          </button>
        </nav>

        <div style={{ display: "flex", alignItems: "center", gap: "0.7rem", fontSize: "0.78rem" }}>
          <div style={{ display: "flex", alignItems: "center", gap: "0.35rem" }}>
            <span
              className="status-dot"
              style={{ background: summary?.nlpWorkerOnline ? "#22c55e" : "#eab308" }}
            />
            <span className="muted">
              {summary?.nlpWorkerOnline ? "NLP Online" : "Fallback Mode"}
            </span>
          </div>
          {session ? (
            <div style={{ display: "flex", alignItems: "center", gap: "0.4rem" }}>
              <RiskBadge value={session.role === "ADMIN" ? "VERIFIED" : "ACTIVE"} label={`${session.username} (${session.role})`} />
              <button className="btn btn-sm" onClick={handleLogout} title="Sign Out">
                <LogOut size={13} />
              </button>
            </div>
          ) : (
            <button className="btn btn-sm" onClick={() => setShowAuthModal(true)}>
              <Lock size={13} /> Admin Sign In
            </button>
          )}
        </div>
      </header>

      <main className="main-container">
        {error && <div className="alert-banner alert-CRITICAL">{error}</div>}

        {tab === "overview" && summary && (
          <>
            <div className="kpi-grid">
              <div className="card">
                <div className="kpi-label">
                  Listings Analyzed <Activity size={15} />
                </div>
                <div className="kpi-value">{summary.totalJobs}</div>
                <div className="kpi-sub">Avg Composite Risk: {summary.averageRiskScore}/100</div>
              </div>
              <div className="card">
                <div className="kpi-label">
                  Critical &amp; High Risk <AlertOctagon size={15} color="#f87171" />
                </div>
                <div className="kpi-value" style={{ color: "#f87171" }}>
                  {summary.criticalCount + summary.highCount}
                </div>
                <div className="kpi-sub">
                  {summary.criticalCount} Critical • {summary.highCount} High
                </div>
              </div>
              <div className="card">
                <div className="kpi-label">
                  Verified Safe <CheckCircle size={15} color="#4ade80" />
                </div>
                <div className="kpi-value" style={{ color: "#4ade80" }}>
                  {summary.verifiedSafeCount}
                </div>
                <div className="kpi-sub">
                  {summary.verifiedCompaniesCount} Verified Companies • {summary.verifiedRecruitersCount} Recruiters
                </div>
              </div>
              <div className="card">
                <div className="kpi-label">
                  Community Reports &amp; Queue <ShieldAlert size={15} color="#fb923c" />
                </div>
                <div className="kpi-value">{summary.totalReports}</div>
                <div className="kpi-sub">
                  {summary.underReviewCount} Under Review • {summary.confirmedFraudCount} Confirmed Fraud
                </div>
              </div>
            </div>

            <div className="grid-2">
              <div className="card">
                <h3 style={{ marginTop: 0, marginBottom: "0.75rem" }}>Risk Level Distribution</h3>
                {(["CRITICAL", "HIGH", "MEDIUM", "LOW"] as const).map((lvl) => {
                  const count = summary.riskDistribution[lvl] || 0;
                  const pct = summary.totalJobs ? Math.round((count / summary.totalJobs) * 100) : 0;
                  const color =
                    lvl === "CRITICAL" ? "#ef4444" : lvl === "HIGH" ? "#f97316" : lvl === "MEDIUM" ? "#eab308" : "#22c55e";
                  return (
                    <div key={lvl} style={{ marginBottom: "0.6rem" }}>
                      <div style={{ display: "flex", justifyContent: "space-between", fontSize: "0.82rem", marginBottom: "0.2rem" }}>
                        <span>{lvl}</span>
                        <span>
                          {count} ({pct}%)
                        </span>
                      </div>
                      <div className="progress-track">
                        <div className="progress-fill" style={{ width: `${pct}%`, background: color }} />
                      </div>
                    </div>
                  );
                })}
              </div>

              <div className="card">
                <h3 style={{ marginTop: 0, marginBottom: "0.75rem" }}>Community Fraud Report Categories</h3>
                {Object.keys(summary.reportCategoryDistribution).length === 0 ? (
                  <div className="muted">No community fraud reports submitted yet.</div>
                ) : (
                  <div style={{ display: "grid", gap: "0.5rem" }}>
                    {Object.entries(summary.reportCategoryDistribution).map(([cat, count]) => (
                      <div
                        key={cat}
                        style={{
                          display: "flex",
                          justifyContent: "space-between",
                          padding: "0.5rem 0.7rem",
                          background: "#0f172a",
                          borderRadius: "8px",
                          border: "1px solid var(--border)",
                          fontSize: "0.84rem",
                        }}
                      >
                        <span>{cat.replace(/_/g, " ")}</span>
                        <strong>{count}</strong>
                      </div>
                    ))}
                  </div>
                )}
              </div>
            </div>

            <div className="card">
              <div style={{ display: "flex", justifyContent: "space-between", alignItems: "center", flexWrap: "wrap", gap: "0.75rem", marginBottom: "0.85rem" }}>
                <h3 style={{ margin: 0 }}>Analyzed Job Advertisements</h3>
                <div style={{ display: "flex", gap: "0.5rem", flexWrap: "wrap", alignItems: "center" }}>
                  <input
                    style={{ background: "#0f172a", border: "1px solid var(--border)", color: "var(--text)", padding: "0.42rem 0.65rem", borderRadius: "8px", fontSize: "0.84rem" }}
                    placeholder="Search title, company, email..."
                    value={searchTerm}
                    onChange={(e) => setSearchTerm(e.target.value)}
                  />
                  {(["ALL", "CRITICAL", "HIGH", "MEDIUM", "LOW"] as const).map((lvl) => (
                    <button
                      key={lvl}
                      className={`btn btn-sm ${riskFilter === lvl ? "btn-primary" : ""}`}
                      onClick={() => setRiskFilter(lvl)}
                    >
                      {lvl}
                    </button>
                  ))}
                  <button className="btn btn-sm btn-primary" onClick={() => setTab("analyze")}>
                    + Analyze New Ad
                  </button>
                </div>
              </div>

              <div className="table-wrap">
                <table>
                  <thead>
                    <tr>
                      <th>Job Title</th>
                      <th>Company</th>
                      <th>Recruiter</th>
                      <th>Risk Score</th>
                      <th>Moderation Status</th>
                      <th>Reports</th>
                      <th>Action</th>
                    </tr>
                  </thead>
                  <tbody>
                    {filteredJobs.map((j) => (
                      <tr key={j.id} className="clickable" onClick={() => setSelectedJob(j)}>
                        <td>
                          <strong>{j.title}</strong>
                          <div className="muted" style={{ fontSize: "0.76rem" }}>{j.location || "Remote / Unspecified"}</div>
                        </td>
                        <td>
                          <div>{j.companyName || "Unknown"}</div>
                          <RiskBadge value={j.companyVerificationStatus} />
                        </td>
                        <td>
                          <div style={{ fontSize: "0.82rem" }}>{j.recruiterEmail || "N/A"}</div>
                          <RiskBadge value={j.recruiterVerificationStatus} />
                        </td>
                        <td>
                          <div style={{ display: "flex", alignItems: "center", gap: "0.45rem" }}>
                            <strong style={{ color: riskColor(j.overallRiskScore) }}>{j.overallRiskScore}</strong>
                            <RiskBadge value={j.riskLevel} />
                          </div>
                        </td>
                        <td>
                          <RiskBadge value={j.moderationStatus} />
                        </td>
                        <td>{j.communityReportCount}</td>
                        <td>
                          <button
                            className="btn btn-sm"
                            onClick={(e) => {
                              e.stopPropagation();
                              setSelectedJob(j);
                            }}
                          >
                            Inspect
                          </button>
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            </div>
          </>
        )}

        {tab === "analyze" && (
          <JobSubmitAnalyzer
            onAnalyzed={() => {
              refreshAll();
            }}
            onOpenDetail={(job) => setSelectedJob(job)}
          />
        )}

        {tab === "verification" && <VerificationCenter onRefreshGlobal={refreshAll} />}

        {tab === "intel" && summary && <ThreatIntelPanel summary={summary} onRefresh={refreshAll} />}

        {tab === "admin" && (
          <AdminConsole
            onOpenDetail={(job) => setSelectedJob(job)}
            onRefreshGlobal={refreshAll}
          />
        )}
      </main>

      {selectedJob && (
        <JobDetailDrawer
          job={selectedJob}
          onClose={() => setSelectedJob(null)}
          onUpdated={(updated) => {
            setSelectedJob(updated);
            refreshAll();
          }}
        />
      )}

      {showAuthModal && (
        <div className="modal-backdrop" onClick={() => setShowAuthModal(false)} style={{ justifyContent: "center", alignItems: "center" }}>
          <form className="card" style={{ width: "min(400px, 92vw)", display: "grid", gap: "0.8rem" }} onClick={(e) => e.stopPropagation()} onSubmit={handleLogin}>
            <h3 style={{ margin: 0 }}>TrustHire Role Sign-In</h3>
            <div className="muted" style={{ fontSize: "0.82rem" }}>
              Admin authentication (JWT) is required for Moderation Queue, Takedowns, and Recruiter/Company Verification.
            </div>
            <div className="field">
              <label>Username</label>
              <input value={loginUser} onChange={(e) => setLoginUser(e.target.value)} required />
            </div>
            <div className="field">
              <label>Password</label>
              <input type="password" value={loginPass} onChange={(e) => setLoginPass(e.target.value)} required />
            </div>
            {authError && <div style={{ color: "#f87171", fontSize: "0.82rem" }}>{authError}</div>}
            <div style={{ display: "flex", justifyContent: "space-between", gap: "0.5rem" }}>
              <button type="button" className="btn btn-sm" onClick={() => setShowAuthModal(false)}>Cancel</button>
              <button type="submit" className="btn btn-primary btn-sm">Sign In with JWT</button>
            </div>
          </form>
        </div>
      )}
    </div>
  );
}

export default App;
