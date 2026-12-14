package com.trusthire.service;

import com.trusthire.dto.DashboardSummaryResponse;
import com.trusthire.dto.JobAnalysisResponse;
import com.trusthire.dto.ModerationDecisionRequest;
import com.trusthire.entity.CommunityReport;
import com.trusthire.entity.JobPosting;
import com.trusthire.entity.ModerationAction;
import com.trusthire.entity.Recruiter;
import com.trusthire.repository.*;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AdminModerationService {

    private final JobPostingRepository jobRepo;
    private final CommunityReportRepository reportRepo;
    private final ModerationActionRepository moderationRepo;
    private final CompanyRepository companyRepo;
    private final RecruiterRepository recruiterRepo;
    private final JobVerificationService jobVerificationService;
    private final NlpWorkerClient nlpClient;

    public AdminModerationService(
            JobPostingRepository jobRepo,
            CommunityReportRepository reportRepo,
            ModerationActionRepository moderationRepo,
            CompanyRepository companyRepo,
            RecruiterRepository recruiterRepo,
            JobVerificationService jobVerificationService,
            NlpWorkerClient nlpClient
    ) {
        this.jobRepo = jobRepo;
        this.reportRepo = reportRepo;
        this.moderationRepo = moderationRepo;
        this.companyRepo = companyRepo;
        this.recruiterRepo = recruiterRepo;
        this.jobVerificationService = jobVerificationService;
        this.nlpClient = nlpClient;
    }

    @Transactional
    public JobAnalysisResponse decideJob(Long jobId, ModerationDecisionRequest req) {
        JobPosting job = jobRepo.findById(jobId)
                .orElseThrow(() -> new IllegalArgumentException("Job posting not found: " + jobId));

        String previous = job.getModerationStatus();
        String next = req.newStatus().trim().toUpperCase();
        job.setModerationStatus(next);
        jobRepo.save(job);

        // Cascade moderation intelligence to recruiter/reports
        if ("CONFIRMED_FRAUD".equals(next) || "TAKEDOWN_ISSUED".equals(next)) {
            if (job.getRecruiter() != null) {
                Recruiter r = job.getRecruiter();
                r.setVerificationStatus("FLAGGED");
                recruiterRepo.save(r);
            }
            for (CommunityReport cr : reportRepo.findByJobPostingIdOrderByCreatedAtDesc(jobId)) {
                cr.setStatus("VALIDATED");
                reportRepo.save(cr);
            }
        } else if ("VERIFIED_SAFE".equals(next)) {
            for (CommunityReport cr : reportRepo.findByJobPostingIdOrderByCreatedAtDesc(jobId)) {
                if ("OPEN".equals(cr.getStatus())) {
                    cr.setStatus("DISMISSED");
                    reportRepo.save(cr);
                }
            }
        }

        ModerationAction action = new ModerationAction();
        action.setJobPosting(job);
        action.setAdminActor(req.adminActor().trim());
        action.setPreviousStatus(previous);
        action.setNewStatus(next);
        action.setNotes(req.notes().trim());
        moderationRepo.save(action);

        return jobVerificationService.recalculateJob(jobId);
    }

    @Transactional(readOnly = true)
    public List<JobAnalysisResponse> getModerationQueue() {
        return jobRepo.findAllByOrderByCreatedAtDesc().stream()
                .filter(j -> "UNDER_REVIEW".equals(j.getModerationStatus())
                        || "HIGH".equals(j.getRiskLevel())
                        || "CRITICAL".equals(j.getRiskLevel())
                        || j.getCommunityReportCount() > 0)
                .map(j -> jobVerificationService.getJob(j.getId()))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> getAuditLogs() {
        return moderationRepo.findAllByOrderByCreatedAtDesc().stream()
                .map(a -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("id", a.getId());
                    m.put("jobId", a.getJobPosting().getId());
                    m.put("jobTitle", a.getJobPosting().getTitle());
                    m.put("adminActor", a.getAdminActor());
                    m.put("previousStatus", a.getPreviousStatus());
                    m.put("newStatus", a.getNewStatus());
                    m.put("notes", a.getNotes());
                    m.put("createdAt", a.getCreatedAt().toString());
                    return m;
                })
                .toList();
    }

    @Transactional(readOnly = true)
    public DashboardSummaryResponse getDashboardSummary() {
        List<JobPosting> allJobs = jobRepo.findAllByOrderByCreatedAtDesc();
        long critical = allJobs.stream().filter(j -> "CRITICAL".equals(j.getRiskLevel())).count();
        long high = allJobs.stream().filter(j -> "HIGH".equals(j.getRiskLevel())).count();
        long medium = allJobs.stream().filter(j -> "MEDIUM".equals(j.getRiskLevel())).count();
        long low = allJobs.stream().filter(j -> "LOW".equals(j.getRiskLevel())).count();

        long confirmedFraud = allJobs.stream()
                .filter(j -> "CONFIRMED_FRAUD".equals(j.getModerationStatus()) || "TAKEDOWN_ISSUED".equals(j.getModerationStatus()))
                .count();
        long verifiedSafe = allJobs.stream().filter(j -> "VERIFIED_SAFE".equals(j.getModerationStatus())).count();
        long underReview = allJobs.stream().filter(j -> "UNDER_REVIEW".equals(j.getModerationStatus())).count();

        double avgRisk = allJobs.stream().mapToInt(JobPosting::getOverallRiskScore).average().orElse(0.0);

        Map<String, Long> riskDist = new LinkedHashMap<>();
        riskDist.put("CRITICAL", critical);
        riskDist.put("HIGH", high);
        riskDist.put("MEDIUM", medium);
        riskDist.put("LOW", low);

        Map<String, Long> reportCats = new LinkedHashMap<>();
        for (CommunityReport r : reportRepo.findAll()) {
            reportCats.merge(r.getReasonCategory(), 1L, Long::sum);
        }

        long verifiedCompanies = companyRepo.findAll().stream()
                .filter(c -> "VERIFIED".equalsIgnoreCase(c.getVerificationStatus()))
                .count();
        long verifiedRecruiters = recruiterRepo.findAll().stream()
                .filter(r -> "VERIFIED".equalsIgnoreCase(r.getVerificationStatus()))
                .count();

        List<DashboardSummaryResponse.JobSummaryItem> recent = allJobs.stream()
                .limit(20)
                .map(j -> new DashboardSummaryResponse.JobSummaryItem(
                        j.getId(),
                        j.getTitle(),
                        j.getCompanyName(),
                        j.getCompany() != null ? j.getCompany().getVerificationStatus() : "UNVERIFIED",
                        j.getRecruiterEmail(),
                        j.getRecruiter() != null ? j.getRecruiter().getVerificationStatus() : "UNVERIFIED",
                        j.getLocation(),
                        j.getOverallRiskScore(),
                        j.getRiskLevel(),
                        j.getModerationStatus(),
                        j.getCommunityReportCount(),
                        j.getCreatedAt().toString()
                ))
                .toList();

        boolean nlpOnline = nlpClient.isOnline();
        return new DashboardSummaryResponse(
                allJobs.size(),
                critical,
                high,
                medium,
                low,
                confirmedFraud,
                verifiedSafe,
                underReview,
                reportRepo.count(),
                verifiedCompanies,
                verifiedRecruiters,
                Math.round(avgRisk * 10.0) / 10.0,
                riskDist,
                reportCats,
                recent,
                nlpOnline ? nlpClient.getModelMetrics() : Map.of("status", "OFFLINE"),
                nlpOnline ? nlpClient.getThreatIntelStatus() : Map.of("status", "OFFLINE"),
                nlpOnline
        );
    }
}
