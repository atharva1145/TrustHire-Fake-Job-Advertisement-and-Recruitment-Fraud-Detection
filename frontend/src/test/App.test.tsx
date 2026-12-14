import { describe, expect, it, vi, beforeEach } from "vitest";
import { fireEvent, render, screen, waitFor } from "@testing-library/react";
import { JobSubmitAnalyzer } from "../components/JobSubmitAnalyzer";
import { JobDetailDrawer } from "../components/JobDetailDrawer";
import { api } from "../api/client";
import type { JobAnalysis } from "../types";

const sampleJob: JobAnalysis = {
  id: 42,
  title: "Urgent Remote Data Entry - Rs 45,000 Weekly",
  companyName: "Apex Digital Staffing",
  companyVerificationStatus: "UNVERIFIED",
  description: "No interview required! Pay Rs 1499 registration fee.",
  telecommuting: true,
  hasCompanyLogo: false,
  recruiterEmail: "hr@mailinator.com",
  recruiterVerificationStatus: "UNVERIFIED",
  moderationStatus: "UNDER_REVIEW",
  overallRiskScore: 88,
  riskLevel: "CRITICAL",
  communityReportCount: 1,
  scoreBreakdown: {
    nlpScore: 95,
    linguisticScore: 90,
    recruiterRiskScore: 75,
    companyRiskScore: 45,
    urlRiskScore: 100,
    communityRiskScore: 28,
  },
  nlpFraudProbability: 0.95,
  summaryExplanation: "Composite risk score 88/100 (CRITICAL).",
  recommendedAction: "DO NOT PAY any registration, training, or deposit fee.",
  highlightedPhrases: ["registration fee", "no interview"],
  urlChecks: [
    {
      url: "https://google-hr-onboarding.click/verify",
      domain: "google-hr-onboarding.click",
      risk_score: 100,
      verdict: "MALICIOUS",
      urlhaus_hit: false,
      phishtank_hit: true,
      domain_age_days: 7,
      flags: ["PhishTank verified phishing match"],
    },
  ],
  factors: [
    {
      code: "REGISTRATION_FEE_REQUEST",
      category: "LINGUISTIC",
      severity: "CRITICAL",
      scoreImpact: 45,
      title: "Upfront registration, deposit, or kit fee requested",
      evidence: "Detected registration fee solicitation",
    },
  ],
  reports: [],
  moderationHistory: [],
  createdAt: new Date().toISOString(),
  updatedAt: new Date().toISOString(),
};

describe("TrustHire Frontend Components", () => {
  beforeEach(() => {
    vi.restoreAllMocks();
  });

  it("submits a job advertisement and renders risk score breakdown", async () => {
    const analyzeSpy = vi.spyOn(api, "analyzeJob").mockResolvedValue(sampleJob);
    const onAnalyzed = vi.fn();

    render(<JobSubmitAnalyzer onAnalyzed={onAnalyzed} onOpenDetail={vi.fn()} />);

    fireEvent.click(screen.getByRole("button", { name: /Verify Job Advertisement/i }));

    await waitFor(() => expect(analyzeSpy).toHaveBeenCalledTimes(1));
    expect(await screen.findByText(/Composite Fraud Risk Score/i)).toBeInTheDocument();
    expect(screen.getByText(/DO NOT PAY any registration/i)).toBeInTheDocument();
    expect(onAnalyzed).toHaveBeenCalledWith(sampleJob);
  });

  it("imports job fields from URL into the submission form", async () => {
    vi.spyOn(api, "importJobUrl").mockResolvedValue({
      source_url: "https://acmecloud.io/jobs/1",
      title: "Imported Cloud Intern",
      company_name: "Acme Cloud",
      company_website: "https://acmecloud.io",
      location: "Austin, TX",
      employment_type: "INTERN",
      description: "Work on cloud observability.",
      application_url: "https://acmecloud.io/jobs/1",
    });

    render(<JobSubmitAnalyzer onAnalyzed={vi.fn()} onOpenDetail={vi.fn()} />);

    const urlInput = screen.getByPlaceholderText("https://company.com/careers/role");
    fireEvent.change(urlInput, { target: { value: "https://acmecloud.io/jobs/1" } });
    fireEvent.click(screen.getByRole("button", { name: /Import URL/i }));

    await waitFor(() => expect(screen.getByDisplayValue("Imported Cloud Intern")).toBeInTheDocument());
  });

  it("renders RDAP domain age and submits community fraud report in drawer", async () => {
    const reportSpy = vi.spyOn(api, "submitReport").mockResolvedValue({
      ...sampleJob,
      communityReportCount: 2,
    });

    render(<JobDetailDrawer job={sampleJob} onClose={vi.fn()} onUpdated={vi.fn()} />);
    expect(screen.getByText(/RDAP Age: 7d/i)).toBeInTheDocument();
    expect(screen.getByText(/PhishTank Match/i)).toBeInTheDocument();

    fireEvent.change(screen.getByPlaceholderText(/Describe fee demands/i), {
      target: { value: "Asked for Rs 1499 UPI fee" },
    });
    fireEvent.click(screen.getByRole("button", { name: /Submit Community Fraud Report/i }));

    await waitFor(() => expect(reportSpy).toHaveBeenCalledTimes(1));
  });
});
