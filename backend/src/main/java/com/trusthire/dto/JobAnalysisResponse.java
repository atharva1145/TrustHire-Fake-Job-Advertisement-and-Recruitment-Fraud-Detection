package com.trusthire.dto;

import java.time.Instant;
import java.util.List;

public record JobAnalysisResponse(
        Long id,
        String title,
        String companyName,
        String companyWebsite,
        String companyProfile,
        String companyVerificationStatus,
        String description,
        String requirements,
        String benefits,
        Double salaryMin,
        Double salaryMax,
        String salaryCurrency,
        String salaryPeriod,
        String employmentType,
        String experienceLevel,
        String location,
        boolean telecommuting,
        boolean hasCompanyLogo,
        String applicationUrl,
        String recruiterEmail,
        String recruiterName,
        String recruiterPhone,
        String recruiterProfileUrl,
        String recruiterVerificationStatus,
        String moderationStatus,
        int overallRiskScore,
        String riskLevel,
        int communityReportCount,
        ScoreBreakdown scoreBreakdown,
        double nlpFraudProbability,
        String summaryExplanation,
        String recommendedAction,
        String salaryReason,
        List<String> highlightedPhrases,
        List<NlpAnalysisResponse.UrlCheck> urlChecks,
        List<RiskFactorView> factors,
        List<CommunityReportView> reports,
        List<ModerationActionView> moderationHistory,
        Instant createdAt,
        Instant updatedAt
) {
    public record ScoreBreakdown(
            int nlpScore,
            int linguisticScore,
            int recruiterRiskScore,
            int companyRiskScore,
            int urlRiskScore,
            int communityRiskScore
    ) {}

    public record RiskFactorView(
            String code,
            String category,
            String severity,
            int scoreImpact,
            String title,
            String evidence
    ) {}

    public record CommunityReportView(
            Long id,
            String reporterAlias,
            String reasonCategory,
            String details,
            String evidenceUrl,
            String status,
            int upvotes,
            Instant createdAt
    ) {}

    public record ModerationActionView(
            Long id,
            String adminActor,
            String previousStatus,
            String newStatus,
            String notes,
            Instant createdAt
    ) {}
}
