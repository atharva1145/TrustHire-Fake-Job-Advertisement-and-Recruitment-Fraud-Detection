export type RiskLevel = "LOW" | "MEDIUM" | "HIGH" | "CRITICAL";

export interface ScoreBreakdown {
  nlpScore: number;
  linguisticScore: number;
  recruiterRiskScore: number;
  companyRiskScore: number;
  urlRiskScore: number;
  communityRiskScore: number;
}

export interface RiskFactorView {
  code: string;
  category: string;
  severity: string;
  scoreImpact: number;
  title: string;
  evidence: string;
}

export interface AuthSession {
  token: string;
  username: string;
  role: "STUDENT" | "ADMIN";
}

export interface UrlCheck {
  url: string;
  domain: string;
  risk_score: number;
  verdict: string;
  urlhaus_hit: boolean;
  phishtank_hit: boolean;
  domain_age_days?: number | null;
  flags: string[];
  threat_source?: string | null;
}

export interface ImportedJobDraft {
  source_url: string;
  title: string;
  company_name: string;
  company_website: string;
  location: string;
  employment_type: string;
  description: string;
  application_url: string;
}

export interface PdfAnalysisResult {
  pdfScan: {
    filename: string;
    page_count: number;
    extracted_title: string;
    extracted_text_preview: string;
    extracted_emails: string[];
    extracted_upi_ids: string[];
  };
  jobAnalysis: JobAnalysis;
}

export interface CommunityReportView {
  id: number;
  reporterAlias: string;
  reasonCategory: string;
  details: string;
  evidenceUrl?: string | null;
  status: string;
  upvotes: number;
  createdAt: string;
}

export interface ModerationActionView {
  id: number;
  adminActor: string;
  previousStatus: string;
  newStatus: string;
  notes: string;
  createdAt: string;
}

export interface JobAnalysis {
  id: number;
  title: string;
  companyName?: string;
  companyWebsite?: string;
  companyProfile?: string;
  companyVerificationStatus: string;
  description: string;
  requirements?: string;
  benefits?: string;
  salaryMin?: number;
  salaryMax?: number;
  salaryCurrency?: string;
  salaryPeriod?: string;
  employmentType?: string;
  experienceLevel?: string;
  location?: string;
  telecommuting: boolean;
  hasCompanyLogo: boolean;
  applicationUrl?: string;
  recruiterEmail?: string;
  recruiterName?: string;
  recruiterPhone?: string;
  recruiterProfileUrl?: string;
  recruiterVerificationStatus: string;
  moderationStatus: string;
  overallRiskScore: number;
  riskLevel: RiskLevel;
  communityReportCount: number;
  scoreBreakdown: ScoreBreakdown;
  nlpFraudProbability: number;
  summaryExplanation: string;
  recommendedAction: string;
  salaryReason?: string;
  highlightedPhrases: string[];
  urlChecks: UrlCheck[];
  factors: RiskFactorView[];
  reports: CommunityReportView[];
  moderationHistory: ModerationActionView[];
  createdAt: string;
  updatedAt: string;
}

export interface JobSubmissionPayload {
  title: string;
  companyName: string;
  companyWebsite: string;
  companyProfile: string;
  companyRegistrationNumber?: string;
  industry?: string;
  description: string;
  requirements: string;
  benefits: string;
  salaryMin?: number;
  salaryMax?: number;
  salaryCurrency: string;
  salaryPeriod: string;
  employmentType: string;
  experienceLevel: string;
  location: string;
  telecommuting: boolean;
  hasCompanyLogo: boolean;
  applicationUrl: string;
  recruiterEmail: string;
  recruiterName: string;
  recruiterPhone: string;
  recruiterProfileUrl: string;
}

export interface DashboardSummary {
  totalJobs: number;
  criticalCount: number;
  highCount: number;
  mediumCount: number;
  lowCount: number;
  confirmedFraudCount: number;
  verifiedSafeCount: number;
  underReviewCount: number;
  totalReports: number;
  verifiedCompaniesCount: number;
  verifiedRecruitersCount: number;
  averageRiskScore: number;
  riskDistribution: Record<string, number>;
  reportCategoryDistribution: Record<string, number>;
  recentJobs: Array<{
    id: number;
    title: string;
    companyName: string;
    companyVerificationStatus: string;
    recruiterEmail: string;
    recruiterVerificationStatus: string;
    location: string;
    overallRiskScore: number;
    riskLevel: RiskLevel;
    moderationStatus: string;
    communityReportCount: number;
    createdAt: string;
  }>;
  nlpModelMetrics: {
    model_type?: string;
    dataset_source?: string;
    sample_count?: number;
    fraud_count?: number;
    legit_count?: number;
    accuracy?: number;
    precision?: number;
    recall?: number;
    f1_score?: number;
    roc_auc?: number;
    top_fraud_terms?: string[];
    top_legit_terms?: string[];
    trained_at?: string;
    status?: string;
  };
  threatIntelStatus: {
    urlhaus_count?: number;
    phishtank_count?: number;
    last_sync_at?: string;
    last_sync_status?: string;
    urlhaus_source?: string;
    phishtank_source?: string;
    status?: string;
  };
  nlpWorkerOnline: boolean;
}

export interface RecruiterRecord {
  id: number;
  fullName?: string;
  email: string;
  emailDomain?: string;
  phone?: string;
  profileUrl?: string;
  verificationStatus: string;
  challengeToken?: string;
  disposableEmail: boolean;
  freeWebmail: boolean;
  fraudReportCount: number;
  companyName?: string;
}

export interface CompanyRecord {
  id: number;
  name: string;
  officialDomain?: string;
  websiteUrl?: string;
  registrationNumber?: string;
  industry?: string;
  profileDescription?: string;
  verificationStatus: string;
  domainAgeDays?: number;
}
