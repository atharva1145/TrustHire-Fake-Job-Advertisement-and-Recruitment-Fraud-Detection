package com.trusthire.dto;

import java.util.List;
import java.util.Map;

public record DashboardSummaryResponse(
        long totalJobs,
        long criticalCount,
        long highCount,
        long mediumCount,
        long lowCount,
        long confirmedFraudCount,
        long verifiedSafeCount,
        long underReviewCount,
        long totalReports,
        long verifiedCompaniesCount,
        long verifiedRecruitersCount,
        double averageRiskScore,
        Map<String, Long> riskDistribution,
        Map<String, Long> reportCategoryDistribution,
        List<JobSummaryItem> recentJobs,
        Object nlpModelMetrics,
        Object threatIntelStatus,
        boolean nlpWorkerOnline
) {
    public record JobSummaryItem(
            Long id,
            String title,
            String companyName,
            String companyVerificationStatus,
            String recruiterEmail,
            String recruiterVerificationStatus,
            String location,
            int overallRiskScore,
            String riskLevel,
            String moderationStatus,
            int communityReportCount,
            String createdAt
    ) {}
}
