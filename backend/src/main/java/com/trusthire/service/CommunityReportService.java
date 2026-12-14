package com.trusthire.service;

import com.trusthire.dto.CommunityReportRequest;
import com.trusthire.dto.JobAnalysisResponse;
import com.trusthire.entity.CommunityReport;
import com.trusthire.entity.JobPosting;
import com.trusthire.entity.Recruiter;
import com.trusthire.repository.CommunityReportRepository;
import com.trusthire.repository.JobPostingRepository;
import com.trusthire.repository.RecruiterRepository;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CommunityReportService {

    private final CommunityReportRepository reportRepo;
    private final JobPostingRepository jobRepo;
    private final RecruiterRepository recruiterRepo;
    private final JobVerificationService jobVerificationService;

    public CommunityReportService(
            CommunityReportRepository reportRepo,
            JobPostingRepository jobRepo,
            RecruiterRepository recruiterRepo,
            JobVerificationService jobVerificationService
    ) {
        this.reportRepo = reportRepo;
        this.jobRepo = jobRepo;
        this.recruiterRepo = recruiterRepo;
        this.jobVerificationService = jobVerificationService;
    }

    @Transactional
    public JobAnalysisResponse submitReport(Long jobId, CommunityReportRequest req) {
        JobPosting job = jobRepo.findById(jobId)
                .orElseThrow(() -> new IllegalArgumentException("Job posting not found: " + jobId));

        String alias = req.reporterAlias().trim();
        if (reportRepo.existsByJobPostingIdAndReporterAliasIgnoreCase(jobId, alias)) {
            throw new IllegalStateException("Reporter '" + alias + "' has already reported this listing. Use upvote instead.");
        }
        long recentReports = reportRepo.countByReporterAliasIgnoreCaseAndCreatedAtAfter(
                alias, Instant.now().minus(5, ChronoUnit.MINUTES));
        if (recentReports >= 5) {
            throw new IllegalStateException("Rate limit exceeded for reporter '" + alias + "'. Please wait before submitting more reports.");
        }

        CommunityReport report = new CommunityReport();
        report.setJobPosting(job);
        report.setReporterAlias(alias);
        report.setReasonCategory(req.reasonCategory().trim().toUpperCase());
        report.setDetails(req.details().trim());
        report.setEvidenceUrl(req.evidenceUrl());
        report.setStatus("OPEN");
        report.setUpvotes(1);
        reportRepo.save(report);

        Recruiter recruiter = job.getRecruiter();
        if (recruiter != null) {
            recruiter.setFraudReportCount(recruiter.getFraudReportCount() + 1);
            recruiterRepo.save(recruiter);
        }

        if ("ACTIVE".equalsIgnoreCase(job.getModerationStatus())) {
            job.setModerationStatus("UNDER_REVIEW");
            jobRepo.save(job);
        }

        return jobVerificationService.recalculateJob(jobId);
    }

    @Transactional
    public CommunityReport upvoteReport(Long reportId) {
        CommunityReport report = reportRepo.findById(reportId)
                .orElseThrow(() -> new IllegalArgumentException("Report not found: " + reportId));
        report.setUpvotes(report.getUpvotes() + 1);
        return reportRepo.save(report);
    }

    @Transactional(readOnly = true)
    public List<JobAnalysisResponse.CommunityReportView> listAllReports() {
        return reportRepo.findAllByOrderByCreatedAtDesc().stream()
                .map(r -> new JobAnalysisResponse.CommunityReportView(
                        r.getId(), r.getReporterAlias(), r.getReasonCategory(), r.getDetails(),
                        r.getEvidenceUrl(), r.getStatus(), r.getUpvotes(), r.getCreatedAt()))
                .toList();
    }
}
