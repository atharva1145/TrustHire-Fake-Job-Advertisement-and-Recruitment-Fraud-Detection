import React, { useEffect, useState } from "react";
import { Building2, CheckCircle2, KeyRound, UserCheck } from "lucide-react";
import { api } from "../api/client";
import type { CompanyRecord, RecruiterRecord } from "../types";
import { RiskBadge } from "./RiskBadge";

export const VerificationCenter: React.FC<{ onRefreshGlobal: () => void }> = ({ onRefreshGlobal }) => {
  const [recruiters, setRecruiters] = useState<RecruiterRecord[]>([]);
  const [companies, setCompanies] = useState<CompanyRecord[]>([]);
  const [tokenInputs, setTokenInputs] = useState<Record<number, string>>({});
  const [msg, setMsg] = useState("");
  const [err, setErr] = useState("");

  const load = async () => {
    const [r, c] = await Promise.all([api.listRecruiters(), api.listCompanies()]);
    setRecruiters(r);
    setCompanies(c);
  };

  useEffect(() => {
    load().catch(() => {});
  }, []);

  const initiateChallenge = async (id: number) => {
    setErr("");
    setMsg("");
    try {
      const updated = await api.initiateRecruiterChallenge(id);
      setTokenInputs((prev) => ({ ...prev, [id]: updated.challengeToken || "" }));
      setMsg(`Simulated domain verification challenge issued for ${updated.email}: token ${updated.challengeToken}`);
      await load();
    } catch (e) {
      setErr(e instanceof Error ? e.message : "Failed to initiate challenge");
    }
  };

  const confirmChallenge = async (id: number) => {
    setErr("");
    setMsg("");
    try {
      const token = tokenInputs[id] || "";
      const updated = await api.verifyRecruiterChallenge(id, token);
      setMsg(`Recruiter ${updated.email} verified successfully.`);
      await load();
      onRefreshGlobal();
    } catch (e) {
      setErr(e instanceof Error ? e.message : "Challenge confirmation failed");
    }
  };

  const updateCompanyStatus = async (id: number, status: string) => {
    setErr("");
    setMsg("");
    try {
      const updated = await api.verifyCompany(id, status);
      setMsg(`Company '${updated.name}' updated to ${updated.verificationStatus}.`);
      await load();
      onRefreshGlobal();
    } catch (e) {
      setErr(e instanceof Error ? e.message : "Company update failed");
    }
  };

  return (
    <div style={{ display: "grid", gap: "1rem" }}>
      {msg && <div className="alert-banner alert-LOW">{msg}</div>}
      {err && <div className="alert-banner alert-CRITICAL">{err}</div>}

      <div className="card">
        <h3 style={{ marginTop: 0, display: "flex", alignItems: "center", gap: "0.5rem" }}>
          <UserCheck size={18} /> Recruiter Verification Registry (Module 2)
        </h3>
        <div className="muted" style={{ fontSize: "0.84rem", marginBottom: "0.75rem" }}>
          Evaluates corporate vs. free/disposable email domains, historical fraud reports, and supports simulated domain-ownership challenge verification.
        </div>
        <div className="table-wrap">
          <table>
            <thead>
              <tr>
                <th>Recruiter</th>
                <th>Email &amp; Domain</th>
                <th>Company</th>
                <th>Flags</th>
                <th>Reports</th>
                <th>Status</th>
                <th>Simulated Verification</th>
              </tr>
            </thead>
            <tbody>
              {recruiters.map((r) => (
                <tr key={r.id}>
                  <td>
                    <strong>{r.fullName || "Unknown"}</strong>
                    {r.profileUrl && (
                      <div style={{ fontSize: "0.75rem" }} className="muted">
                        {r.profileUrl}
                      </div>
                    )}
                  </td>
                  <td>
                    <code>{r.email}</code>
                  </td>
                  <td>{r.companyName || "—"}</td>
                  <td>
                    <div className="pill-row">
                      {r.disposableEmail && <span className="chip chip-danger">Disposable</span>}
                      {r.freeWebmail && <span className="chip">Free Webmail</span>}
                      {!r.disposableEmail && !r.freeWebmail && <span className="chip">Corporate Domain</span>}
                    </div>
                  </td>
                  <td>{r.fraudReportCount}</td>
                  <td>
                    <RiskBadge value={r.verificationStatus} />
                  </td>
                  <td>
                    {r.verificationStatus === "VERIFIED" ? (
                      <span style={{ color: "#4ade80", fontSize: "0.8rem", display: "inline-flex", alignItems: "center", gap: "0.25rem" }}>
                        <CheckCircle2 size={14} /> Verified
                      </span>
                    ) : r.disposableEmail ? (
                      <span className="muted" style={{ fontSize: "0.78rem" }}>Blocked (Disposable)</span>
                    ) : (
                      <div style={{ display: "flex", gap: "0.35rem", flexWrap: "wrap", alignItems: "center" }}>
                        <button className="btn btn-sm" onClick={() => initiateChallenge(r.id)}>
                          <KeyRound size={12} /> Send Challenge
                        </button>
                        {(r.challengeToken || tokenInputs[r.id]) && (
                          <>
                            <input
                              style={{ width: "105px", padding: "0.25rem 0.4rem", background: "#0f172a", border: "1px solid var(--border)", color: "var(--text)", borderRadius: "6px", fontSize: "0.78rem" }}
                              placeholder="Token"
                              value={tokenInputs[r.id] ?? r.challengeToken ?? ""}
                              onChange={(e) => setTokenInputs((prev) => ({ ...prev, [r.id]: e.target.value }))}
                            />
                            <button className="btn btn-sm btn-success" onClick={() => confirmChallenge(r.id)}>
                              Confirm
                            </button>
                          </>
                        )}
                      </div>
                    )}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </div>

      <div className="card">
        <h3 style={{ marginTop: 0, display: "flex", alignItems: "center", gap: "0.5rem" }}>
          <Building2 size={18} /> Company Profile Validation Registry (Module 3)
        </h3>
        <div className="table-wrap">
          <table>
            <thead>
              <tr>
                <th>Company Name</th>
                <th>Official Domain</th>
                <th>Reg / CIN</th>
                <th>Industry</th>
                <th>Status</th>
                <th>Validation Action</th>
              </tr>
            </thead>
            <tbody>
              {companies.map((c) => (
                <tr key={c.id}>
                  <td><strong>{c.name}</strong></td>
                  <td><code>{c.officialDomain || "—"}</code></td>
                  <td>{c.registrationNumber || "—"}</td>
                  <td>{c.industry || "—"}</td>
                  <td><RiskBadge value={c.verificationStatus} /></td>
                  <td>
                    <div style={{ display: "flex", gap: "0.35rem" }}>
                      <button className="btn btn-sm btn-success" onClick={() => updateCompanyStatus(c.id, "VERIFIED")}>
                        Verify
                      </button>
                      <button className="btn btn-sm btn-danger" onClick={() => updateCompanyStatus(c.id, "FLAGGED")}>
                        Flag
                      </button>
                    </div>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </div>
    </div>
  );
};
