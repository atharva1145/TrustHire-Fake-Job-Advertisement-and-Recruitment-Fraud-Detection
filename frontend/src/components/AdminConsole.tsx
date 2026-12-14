import React, { useEffect, useState } from "react";
import { Gavel, ShieldAlert } from "lucide-react";
import { api } from "../api/client";
import type { JobAnalysis } from "../types";
import { RiskBadge } from "./RiskBadge";

export const AdminConsole: React.FC<{
  onOpenDetail: (job: JobAnalysis) => void;
  onRefreshGlobal: () => void;
}> = ({ onOpenDetail, onRefreshGlobal }) => {
  const [queue, setQueue] = useState<JobAnalysis[]>([]);
  const [logs, setLogs] = useState<
    Array<{
      id: number;
      jobId: number;
      jobTitle: string;
      adminActor: string;
      previousStatus: string;
      newStatus: string;
      notes: string;
      createdAt: string;
    }>
  >([]);
  const [notesMap, setNotesMap] = useState<Record<number, string>>({});
  const [busyId, setBusyId] = useState<number | null>(null);
  const [authError, setAuthError] = useState("");

  const load = async () => {
    setAuthError("");
    try {
      const [q, l] = await Promise.all([api.getModerationQueue(), api.getAuditLogs()]);
      setQueue(q);
      setLogs(l);
    } catch (err) {
      setAuthError(err instanceof Error ? err.message : "Admin sign-in required to access moderation queue.");
    }
  };

  useEffect(() => {
    load();
  }, []);

  const decide = async (jobId: number, newStatus: string) => {
    setBusyId(jobId);
    setAuthError("");
    try {
      const notes =
        notesMap[jobId]?.trim() ||
        `Moderator decision ${newStatus} recorded after forensic & community report review.`;
      await api.decideJob(jobId, { adminActor: "trusthire-admin", newStatus, notes });
      await load();
      onRefreshGlobal();
    } catch (err) {
      setAuthError(err instanceof Error ? err.message : "Failed to submit moderation decision.");
    } finally {
      setBusyId(null);
    }
  };

  return (
    <div style={{ display: "grid", gap: "1rem" }}>
      {authError && (
        <div className="alert-banner alert-HIGH">
          <strong>Access Restricted:</strong> {authError} Use the <strong>Sign In</strong> button in the top bar (demo admin: <code>admin</code> / <code>TrustHireAdmin!2026</code>).
        </div>
      )}
      <div className="card">
        <h3 style={{ marginTop: 0, display: "flex", alignItems: "center", gap: "0.45rem" }}>
          <ShieldAlert size={18} /> Admin Investigation &amp; Moderation Queue (Module 8)
        </h3>
        <div className="table-wrap">
          <table>
            <thead>
              <tr>
                <th>Listing</th>
                <th>Company / Recruiter</th>
                <th>Risk Score</th>
                <th>Reports</th>
                <th>Status</th>
                <th>Moderator Notes</th>
                <th>Decision</th>
              </tr>
            </thead>
            <tbody>
              {queue.map((j) => (
                <tr key={j.id}>
                  <td>
                    <button
                      className="btn btn-sm"
                      style={{ textAlign: "left" }}
                      onClick={() => onOpenDetail(j)}
                    >
                      {j.title}
                    </button>
                  </td>
                  <td>
                    <div>{j.companyName || "—"}</div>
                    <div className="muted" style={{ fontSize: "0.76rem" }}>{j.recruiterEmail || "No email"}</div>
                  </td>
                  <td>
                    <RiskBadge value={j.riskLevel} label={`${j.overallRiskScore}/100`} />
                  </td>
                  <td>{j.communityReportCount}</td>
                  <td>
                    <RiskBadge value={j.moderationStatus} />
                  </td>
                  <td>
                    <input
                      style={{ width: "210px", padding: "0.35rem 0.5rem", background: "#0f172a", border: "1px solid var(--border)", color: "var(--text)", borderRadius: "6px", fontSize: "0.8rem" }}
                      placeholder="Investigation notes..."
                      value={notesMap[j.id] || ""}
                      onChange={(e) => setNotesMap((prev) => ({ ...prev, [j.id]: e.target.value }))}
                    />
                  </td>
                  <td>
                    <div style={{ display: "flex", gap: "0.3rem", flexWrap: "wrap" }}>
                      <button className="btn btn-sm btn-danger" disabled={busyId === j.id} onClick={() => decide(j.id, "CONFIRMED_FRAUD")}>
                        Confirm Fraud
                      </button>
                      <button className="btn btn-sm btn-danger" disabled={busyId === j.id} onClick={() => decide(j.id, "TAKEDOWN_ISSUED")}>
                        Takedown
                      </button>
                      <button className="btn btn-sm btn-success" disabled={busyId === j.id} onClick={() => decide(j.id, "VERIFIED_SAFE")}>
                        Safe
                      </button>
                    </div>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </div>

      <div className="card">
        <h3 style={{ marginTop: 0, display: "flex", alignItems: "center", gap: "0.45rem" }}>
          <Gavel size={18} /> Moderation Audit Log
        </h3>
        <div className="table-wrap">
          <table>
            <thead>
              <tr>
                <th>Time</th>
                <th>Actor</th>
                <th>Job Listing</th>
                <th>Transition</th>
                <th>Notes</th>
              </tr>
            </thead>
            <tbody>
              {logs.map((l) => (
                <tr key={l.id}>
                  <td className="muted" style={{ fontSize: "0.78rem" }}>{new Date(l.createdAt).toLocaleString()}</td>
                  <td><strong>{l.adminActor}</strong></td>
                  <td>#{l.jobId} — {l.jobTitle}</td>
                  <td>
                    <RiskBadge value={l.previousStatus} /> → <RiskBadge value={l.newStatus} />
                  </td>
                  <td style={{ fontSize: "0.82rem" }}>{l.notes}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </div>
    </div>
  );
};
