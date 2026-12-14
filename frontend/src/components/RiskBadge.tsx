import React from "react";

export function riskColor(score: number): string {
  if (score >= 75) return "#ef4444";
  if (score >= 50) return "#f97316";
  if (score >= 25) return "#eab308";
  return "#22c55e";
}

export const RiskBadge: React.FC<{ value: string; label?: string }> = ({ value, label }) => {
  const safeVal = (value || "UNKNOWN").toUpperCase();
  return <span className={`badge badge-${safeVal}`}>{label || safeVal.replace(/_/g, " ")}</span>;
};

export const ScoreBar: React.FC<{ label: string; score: number }> = ({ label, score }) => (
  <div style={{ marginBottom: "0.55rem" }}>
    <div style={{ display: "flex", justifyContent: "space-between", fontSize: "0.8rem", marginBottom: "0.2rem" }}>
      <span className="muted">{label}</span>
      <strong>{score}/100</strong>
    </div>
    <div className="progress-track">
      <div
        className="progress-fill"
        style={{ width: `${Math.min(100, Math.max(0, score))}%`, background: riskColor(score) }}
      />
    </div>
  </div>
);
