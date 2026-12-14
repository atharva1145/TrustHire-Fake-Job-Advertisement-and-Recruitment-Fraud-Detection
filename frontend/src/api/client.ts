import type {
  AuthSession,
  CompanyRecord,
  DashboardSummary,
  ImportedJobDraft,
  JobAnalysis,
  JobSubmissionPayload,
  PdfAnalysisResult,
  RecruiterRecord,
  UrlCheck,
} from "../types";

const BASE = "/api";
const SESSION_KEY = "trusthire_auth_session";

export function getStoredSession(): AuthSession | null {
  try {
    const raw = localStorage.getItem(SESSION_KEY);
    return raw ? (JSON.parse(raw) as AuthSession) : null;
  } catch {
    return null;
  }
}

export function setStoredSession(session: AuthSession | null): void {
  try {
    if (session) {
      localStorage.setItem(SESSION_KEY, JSON.stringify(session));
    } else {
      localStorage.removeItem(SESSION_KEY);
    }
  } catch {
    // ignore storage errors
  }
}

async function request<T>(path: string, options?: RequestInit): Promise<T> {
  const session = getStoredSession();
  const headers = new Headers(options?.headers);
  if (!(options?.body instanceof FormData) && !headers.has("Content-Type")) {
    headers.set("Content-Type", "application/json");
  }
  if (session?.token && !headers.has("Authorization")) {
    headers.set("Authorization", `Bearer ${session.token}`);
  }

  const res = await fetch(`${BASE}${path}`, {
    ...options,
    headers,
  });
  if (!res.ok) {
    let msg = `Request failed (${res.status})`;
    if (res.status === 401) msg = "Admin authentication required. Please sign in.";
    if (res.status === 403) msg = "Admin role required for this action.";
    try {
      const body = await res.json();
      if (body?.error) msg = body.error;
    } catch {
      // ignore
    }
    throw new Error(msg);
  }
  return res.json() as Promise<T>;
}

export const api = {
  login: async (username: string, password: string): Promise<AuthSession> => {
    const session = await request<AuthSession>("/auth/login", {
      method: "POST",
      body: JSON.stringify({ username, password }),
    });
    setStoredSession(session);
    return session;
  },
  register: async (username: string, password: string): Promise<AuthSession> => {
    const session = await request<AuthSession>("/auth/register", {
      method: "POST",
      body: JSON.stringify({ username, password }),
    });
    setStoredSession(session);
    return session;
  },
  logout: () => setStoredSession(null),

  getDashboard: () => request<DashboardSummary>("/dashboard"),
  listJobs: (riskLevel?: string, moderationStatus?: string) => {
    const params = new URLSearchParams();
    if (riskLevel && riskLevel !== "ALL") params.set("riskLevel", riskLevel);
    if (moderationStatus && moderationStatus !== "ALL") params.set("moderationStatus", moderationStatus);
    const qs = params.toString();
    return request<JobAnalysis[]>(`/jobs${qs ? `?${qs}` : ""}`);
  },
  getJob: (id: number) => request<JobAnalysis>(`/jobs/${id}`),
  analyzeJob: (payload: JobSubmissionPayload) =>
    request<JobAnalysis>("/jobs/analyze", { method: "POST", body: JSON.stringify(payload) }),
  importJobUrl: (url: string) =>
    request<ImportedJobDraft>("/jobs/import-url", { method: "POST", body: JSON.stringify({ url }) }),
  analyzeOfferPdf: (file: File, companyName = "", recruiterEmail = "") => {
    const fd = new FormData();
    fd.append("file", file);
    if (companyName) fd.append("companyName", companyName);
    if (recruiterEmail) fd.append("recruiterEmail", recruiterEmail);
    return request<PdfAnalysisResult>("/jobs/analyze-pdf", { method: "POST", body: fd });
  },
  reanalyzeJob: (id: number) => request<JobAnalysis>(`/jobs/${id}/reanalyze`, { method: "POST" }),
  submitReport: (
    jobId: number,
    payload: { reporterAlias: string; reasonCategory: string; details: string; evidenceUrl?: string }
  ) => request<JobAnalysis>(`/jobs/${jobId}/reports`, { method: "POST", body: JSON.stringify(payload) }),
  upvoteReport: (reportId: number) =>
    request<{ id: number; upvotes: number }>(`/reports/${reportId}/upvote`, { method: "POST" }),
  listRecruiters: () => request<RecruiterRecord[]>("/recruiters"),
  initiateRecruiterChallenge: (id: number) =>
    request<RecruiterRecord>(`/recruiters/${id}/challenge`, { method: "POST" }),
  verifyRecruiterChallenge: (id: number, token: string) =>
    request<RecruiterRecord>(`/recruiters/${id}/verify`, { method: "POST", body: JSON.stringify({ token }) }),
  listCompanies: () => request<CompanyRecord[]>("/companies"),
  verifyCompany: (id: number, status: string, registrationNumber?: string) =>
    request<CompanyRecord>(`/companies/${id}/verify`, {
      method: "POST",
      body: JSON.stringify({ status, registrationNumber }),
    }),
  checkUrl: (url: string, companyName = "", companyWebsite = "") =>
    request<UrlCheck>("/urls/check", {
      method: "POST",
      body: JSON.stringify({ url, companyName, companyWebsite }),
    }),
  getModerationQueue: () => request<JobAnalysis[]>("/admin/queue"),
  decideJob: (jobId: number, payload: { adminActor: string; newStatus: string; notes: string }) =>
    request<JobAnalysis>(`/admin/jobs/${jobId}/decision`, { method: "POST", body: JSON.stringify(payload) }),
  getAuditLogs: () =>
    request<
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
    >("/admin/audit-logs"),
  syncThreatIntel: () => request<Record<string, unknown>>("/admin/threat-intel/sync", { method: "POST" }),
};
