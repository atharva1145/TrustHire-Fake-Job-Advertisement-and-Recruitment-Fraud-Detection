package com.trusthire.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.trusthire.dto.JobAnalysisResponse;
import com.trusthire.dto.JobSubmissionRequest;
import com.trusthire.dto.NlpAnalysisResponse;
import com.trusthire.entity.CommunityReport;
import com.trusthire.entity.JobPosting;
import com.trusthire.entity.ModerationAction;
import com.trusthire.entity.RiskAssessment;
import com.trusthire.repository.CommunityReportRepository;
import com.trusthire.repository.JobPostingRepository;
import com.trusthire.repository.ModerationActionRepository;
import com.trusthire.repository.RiskAssessmentRepository;
import java.util.Collections;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class JobVerificationService {

    private final JobPostingRepository jobRepo;
    private final RiskAssessmentRepository assessmentRepo;
    private final CommunityReportRepository reportRepo;
    private final ModerationActionRepository moderationRepo;
    private final NlpWorkerClient nlpClient;
    private final CompanyValidationService companyService;
    private final RecruiterVerificationService recruiterService;
    private final RiskScoringService riskScoringService;
    private final ObjectMapper objectMapper;

    public JobVerificationService(
            JobPostingRepository jobRepo,
            RiskAssessmentRepository assessmentRepo,
            CommunityReportRepository reportRepo,
            ModerationActionRepository moderationRepo,
            NlpWorkerClient nlpClient,
            CompanyValidationService companyService,
            RecruiterVerificationService recruiterService,
            RiskScoringService riskScoringService,
            ObjectMapper objectMapper
    ) {
        this.jobRepo = jobRepo;
        this.assessmentRepo = assessmentRepo;
        this.reportRepo = reportRepo;
        this.moderationRepo = moderationRepo;
        this.nlpClient = nlpClient;
        this.companyService = companyService;
        this.recruiterService = recruiterService;
        this.riskScoringService = riskScoringService;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public JobAnalysisResponse submitAndAnalyze(JobSubmissionRequest req) {
        NlpAnalysisResponse nlp = nlpClient.analyzeJob(req);
        CompanyValidationService.CompanyAssessment companyEval = companyService.evaluateAndUpsert(req);
        RecruiterVerificationService.RecruiterAssessment recruiterEval =
                recruiterService.evaluateAndUpsert(req, companyEval.company(), nlp);

        JobPosting job = new JobPosting();
        job.setTitle(req.title().trim());
        job.setCompany(companyEval.company());
        job.setRecruiter(recruiterEval.recruiter());
        job.setCompanyName(req.companyName());
        job.setCompanyWebsite(req.companyWebsite());
        job.setCompanyProfile(req.companyProfile());
        job.setDescription(req.description());
        job.setRequirements(req.requirements());
        job.setBenefits(req.benefits());
        job.setSalaryMin(req.salaryMin());
        job.setSalaryMax(req.salaryMax());
        job.setSalaryCurrency(req.salaryCurrency() != null ? req.salaryCurrency() : "USD");
        job.setSalaryPeriod(req.salaryPeriod() != null ? req.salaryPeriod() : "YEAR");
        job.setEmploymentType(req.employmentType());
        job.setExperienceLevel(req.experienceLevel());
        job.setLocation(req.location());
        job.setTelecommuting(req.telecommuting());
        job.setHasCompanyLogo(req.hasCompanyLogo());
        job.setApplicationUrl(req.applicationUrl());
        job.setRecruiterEmail(req.recruiterEmail());
        job.setRecruiterName(req.recruiterName());
        job.setRecruiterPhone(req.recruiterPhone());
        job.setRecruiterProfileUrl(req.recruiterProfileUrl());
        job.setModerationStatus("ACTIVE");

        job = jobRepo.save(job);

        RiskAssessment assessment = riskScoringService.computeAssessment(job, nlp, recruiterEval, companyEval, 0);
        if ("CRITICAL".equalsIgnoreCase(assessment.getRiskLevel())) {
            job.setModerationStatus("UNDER_REVIEW");
        }
        job.setOverallRiskScore(assessment.getOverallScore());
        job.setRiskLevel(assessment.getRiskLevel());
        jobRepo.save(job);
        assessmentRepo.save(assessment);

        return toDetailResponse(job, assessment);
    }

    @Transactional
    public JobAnalysisResponse recalculateJob(Long jobId) {
        JobPosting job = jobRepo.findById(jobId)
                .orElseThrow(() -> new IllegalArgumentException("Job posting not found: " + jobId));

        JobSubmissionRequest req = new JobSubmissionRequest(
                job.getTitle(), job.getCompanyName(), job.getCompanyWebsite(), job.getCompanyProfile(),
                null, null, job.getDescription(), job.getRequirements(), job.getBenefits(),
                job.getSalaryMin(), job.getSalaryMax(), job.getSalaryCurrency(), job.getSalaryPeriod(),
                job.getEmploymentType(), job.getExperienceLevel(), job.getLocation(),
                job.isTelecommuting(), job.isHasCompanyLogo(), job.getApplicationUrl(),
                job.getRecruiterEmail(), job.getRecruiterName(), job.getRecruiterPhone(), job.getRecruiterProfileUrl()
        );
        NlpAnalysisResponse nlp = nlpClient.analyzeJob(req);
        CompanyValidationService.CompanyAssessment companyEval = companyService.evaluateAndUpsert(req);
        RecruiterVerificationService.RecruiterAssessment recruiterEval =
                recruiterService.evaluateAndUpsert(req, companyEval.company(), nlp);

        int openReports = (int) reportRepo.countByJobPostingIdAndStatusNot(jobId, "DISMISSED");
        job.setCommunityReportCount(openReports);

        RiskAssessment assessment = riskScoringService.computeAssessment(job, nlp, recruiterEval, companyEval, openReports);
        job.setOverallRiskScore(assessment.getOverallScore());
        job.setRiskLevel(assessment.getRiskLevel());
        jobRepo.save(job);
        assessmentRepo.save(assessment);

        return toDetailResponse(job, assessment);
    }

    @Transactional(readOnly = true)
    public List<JobAnalysisResponse> listJobs(String riskLevel, String moderationStatus) {
        List<JobPosting> jobs;
        if (riskLevel != null && !riskLevel.isBlank() && !"ALL".equalsIgnoreCase(riskLevel)) {
            jobs = jobRepo.findByRiskLevelOrderByCreatedAtDesc(riskLevel.toUpperCase());
        } else if (moderationStatus != null && !moderationStatus.isBlank() && !"ALL".equalsIgnoreCase(moderationStatus)) {
            jobs = jobRepo.findByModerationStatusOrderByCreatedAtDesc(moderationStatus.toUpperCase());
        } else {
            jobs = jobRepo.findAllByOrderByCreatedAtDesc();
        }
        return jobs.stream()
                .map(j -> toDetailResponse(j, assessmentRepo.findTopByJobPostingIdOrderByAssessedAtDesc(j.getId()).orElse(null)))
                .toList();
    }

    @Transactional(readOnly = true)
    public JobAnalysisResponse getJob(Long id) {
        JobPosting job = jobRepo.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Job posting not found: " + id));
        RiskAssessment assessment = assessmentRepo.findTopByJobPostingIdOrderByAssessedAtDesc(id).orElse(null);
        return toDetailResponse(job, assessment);
    }

    public JobAnalysisResponse toDetailResponse(JobPosting job, RiskAssessment assessment) {
        List<CommunityReport> reports = reportRepo.findByJobPostingIdOrderByCreatedAtDesc(job.getId());
        List<ModerationAction> actions = moderationRepo.findByJobPostingIdOrderByCreatedAtDesc(job.getId());

        List<String> highlights = Collections.emptyList();
        List<NlpAnalysisResponse.UrlCheck> urlChecks = Collections.emptyList();
        if (assessment != null) {
            highlights = parseJson(assessment.getHighlightedPhrasesJson(), new TypeReference<>() {});
            urlChecks = parseJson(assessment.getUrlChecksJson(), new TypeReference<>() {});
        }

        JobAnalysisResponse.ScoreBreakdown breakdown = assessment != null
                ? new JobAnalysisResponse.ScoreBreakdown(
                        assessment.getNlpScore(),
                        assessment.getLinguisticScore(),
                        assessment.getRecruiterRiskScore(),
                        assessment.getCompanyRiskScore(),
                        assessment.getUrlRiskScore(),
                        assessment.getCommunityRiskScore()
                )
                : new JobAnalysisResponse.ScoreBreakdown(0, 0, 0, 0, 0, 0);

        List<JobAnalysisResponse.RiskFactorView> factorViews = assessment != null
                ? assessment.getFactors().stream()
                        .map(f -> new JobAnalysisResponse.RiskFactorView(
                                f.getCode(), f.getCategory(), f.getSeverity(), f.getScoreImpact(), f.getTitle(), f.getEvidence()))
                        .toList()
                : List.of();

        return new JobAnalysisResponse(
                job.getId(),
                job.getTitle(),
                job.getCompanyName(),
                job.getCompanyWebsite(),
                job.getCompanyProfile(),
                job.getCompany() != null ? job.getCompany().getVerificationStatus() : "UNVERIFIED",
                job.getDescription(),
                job.getRequirements(),
                job.getBenefits(),
                job.getSalaryMin(),
                job.getSalaryMax(),
                job.getSalaryCurrency(),
                job.getSalaryPeriod(),
                job.getEmploymentType(),
                job.getExperienceLevel(),
                job.getLocation(),
                job.isTelecommuting(),
                job.isHasCompanyLogo(),
                job.getApplicationUrl(),
                job.getRecruiterEmail(),
                job.getRecruiterName(),
                job.getRecruiterPhone(),
                job.getRecruiterProfileUrl(),
                job.getRecruiter() != null ? job.getRecruiter().getVerificationStatus() : "UNVERIFIED",
                job.getModerationStatus(),
                job.getOverallRiskScore(),
                job.getRiskLevel(),
                job.getCommunityReportCount(),
                breakdown,
                assessment != null ? assessment.getNlpFraudProbability() : 0.0,
                assessment != null ? assessment.getSummaryExplanation() : "",
                assessment != null ? assessment.getRecommendedAction() : "",
                assessment != null ? assessment.getSalaryReason() : "",
                highlights,
                urlChecks,
                factorViews,
                reports.stream()
                        .map(r -> new JobAnalysisResponse.CommunityReportView(
                                r.getId(), r.getReporterAlias(), r.getReasonCategory(),
                                r.getDetails(), r.getEvidenceUrl(), r.getStatus(), r.getUpvotes(), r.getCreatedAt()))
                        .toList(),
                actions.stream()
                        .map(a -> new JobAnalysisResponse.ModerationActionView(
                                a.getId(), a.getAdminActor(), a.getPreviousStatus(), a.getNewStatus(), a.getNotes(), a.getCreatedAt()))
                        .toList(),
                job.getCreatedAt(),
                job.getUpdatedAt()
        );
    }

    private <T> List<T> parseJson(String json, TypeReference<List<T>> typeRef) {
        if (json == null || json.isBlank()) return List.of();
        try {
            return objectMapper.readValue(json, typeRef);
        } catch (Exception e) {
            return List.of();
        }
    }
}
