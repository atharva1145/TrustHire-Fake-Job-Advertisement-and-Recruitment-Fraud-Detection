package com.trusthire.service;

import com.trusthire.dto.JobSubmissionRequest;
import com.trusthire.dto.NlpAnalysisResponse;
import com.trusthire.entity.Company;
import com.trusthire.entity.Recruiter;
import com.trusthire.entity.RiskFactor;
import com.trusthire.repository.RecruiterRepository;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;

@Service
public class RecruiterVerificationService {

    public record RecruiterAssessment(
            Recruiter recruiter,
            int riskScore,
            List<RiskFactor> factors
    ) {}

    private final RecruiterRepository recruiterRepository;

    public RecruiterVerificationService(RecruiterRepository recruiterRepository) {
        this.recruiterRepository = recruiterRepository;
    }

    public RecruiterAssessment evaluateAndUpsert(
            JobSubmissionRequest req,
            Company company,
            NlpAnalysisResponse nlp
    ) {
        List<RiskFactor> factors = new ArrayList<>();
        String email = req.recruiterEmail() != null ? req.recruiterEmail().trim().toLowerCase() : "";

        if (email.isBlank() || !email.contains("@")) {
            RiskFactor f = factor("MISSING_RECRUITER_EMAIL", "RECRUITER", "HIGH", 35,
                    "No verifiable recruiter email provided",
                    "Job advertisement omits a corporate recruiter email address.");
            factors.add(f);
            return new RecruiterAssessment(null, 55, factors);
        }

        String emailDomain = email.substring(email.indexOf('@') + 1);
        NlpAnalysisResponse.DomainIntel intel = nlp.recruiterDomainIntel();
        boolean disposable = intel != null && intel.disposableEmail();
        boolean freeWebmail = intel != null && intel.freeWebmail();

        Recruiter recruiter = recruiterRepository.findByEmailIgnoreCase(email).orElseGet(Recruiter::new);
        recruiter.setEmail(email);
        recruiter.setEmailDomain(emailDomain);
        if (req.recruiterName() != null && !req.recruiterName().isBlank()) {
            recruiter.setFullName(req.recruiterName().trim());
        }
        if (req.recruiterPhone() != null && !req.recruiterPhone().isBlank()) {
            recruiter.setPhone(req.recruiterPhone().trim());
        }
        if (req.recruiterProfileUrl() != null && !req.recruiterProfileUrl().isBlank()) {
            recruiter.setProfileUrl(req.recruiterProfileUrl().trim());
        }
        if (company != null) {
            recruiter.setCompany(company);
        }
        recruiter.setDisposableEmail(disposable);
        recruiter.setFreeWebmail(freeWebmail);

        int score = 0;

        if ("FLAGGED".equalsIgnoreCase(recruiter.getVerificationStatus())) {
            score += 75;
            factors.add(factor("FLAGGED_RECRUITER", "RECRUITER", "CRITICAL", 75,
                    "Recruiter previously flagged for recruitment fraud",
                    "Email '" + email + "' has been flagged by moderators."));
        } else if ("VERIFIED".equalsIgnoreCase(recruiter.getVerificationStatus())) {
            score = Math.max(0, score - 10);
        }

        if (disposable) {
            score += 65;
            factors.add(factor("DISPOSABLE_RECRUITER_EMAIL", "RECRUITER", "CRITICAL", 65,
                    "Recruiter uses temporary/disposable email domain",
                    "Email domain '" + emailDomain + "' is a known throwaway mail service."));
        } else if (freeWebmail) {
            score += 35;
            factors.add(factor("FREE_WEBMAIL_RECRUITER", "RECRUITER", "MEDIUM", 35,
                    "Recruiter uses free webmail instead of corporate email",
                    "Legitimate employers rarely conduct official hiring via '" + emailDomain + "'."));
        }

        if (intel != null && Boolean.FALSE.equals(intel.matchesCompanyDomain()) && !freeWebmail && !disposable) {
            score += 40;
            factors.add(factor("RECRUITER_DOMAIN_MISMATCH", "RECRUITER", "HIGH", 40,
                    "Recruiter email domain does not match company website",
                    "Recruiter domain '" + emailDomain + "' diverges from declared company website."));
        }

        if (intel != null && intel.brandImpersonationTarget() != null) {
            score += 50;
            factors.add(factor("RECRUITER_BRAND_IMPERSONATION", "RECRUITER", "CRITICAL", 50,
                    "Recruiter email mimics protected brand",
                    "Domain impersonation check matched: " + intel.brandImpersonationTarget()));
        }

        if (intel != null && intel.domainAgeDays() != null && intel.domainAgeDays() < 60) {
            score += 25;
            factors.add(factor("NEWLY_REGISTERED_RECRUITER_DOMAIN", "RECRUITER", "HIGH", 25,
                    "Recruiter email domain registered recently (" + intel.domainAgeDays() + " days ago)",
                    "RDAP domain age check flagged newly created domain '" + emailDomain + "'."));
        }

        if (recruiter.getFraudReportCount() > 0) {
            int penalty = Math.min(45, recruiter.getFraudReportCount() * 15);
            score += penalty;
            factors.add(factor("PRIOR_RECRUITER_REPORTS", "RECRUITER", "HIGH", penalty,
                    "Recruiter has prior community fraud reports",
                    recruiter.getFraudReportCount() + " prior report(s) linked to " + email));
        }

        if (req.recruiterProfileUrl() == null || req.recruiterProfileUrl().isBlank()) {
            score += 10;
            factors.add(factor("MISSING_RECRUITER_PROFILE", "RECRUITER", "LOW", 10,
                    "No LinkedIn or verifiable recruiter profile URL",
                    "Recruiter identity cannot be cross-checked against an employment profile."));
        } else if (!req.recruiterProfileUrl().toLowerCase().contains("linkedin.com/in/")) {
            score += 15;
            factors.add(factor("NON_STANDARD_RECRUITER_PROFILE", "RECRUITER", "MEDIUM", 15,
                    "Recruiter profile URL is not a standard LinkedIn profile",
                    "Provided profile URL: " + req.recruiterProfileUrl()));
        }

        recruiter = recruiterRepository.save(recruiter);
        return new RecruiterAssessment(recruiter, Math.min(100, score), factors);
    }

    public Recruiter initiateDomainChallenge(Long recruiterId) {
        Recruiter r = recruiterRepository.findById(recruiterId)
                .orElseThrow(() -> new IllegalArgumentException("Recruiter not found: " + recruiterId));
        String token = "TH-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        r.setChallengeToken(token);
        r.setVerificationStatus("PENDING_CHALLENGE");
        return recruiterRepository.save(r);
    }

    public Recruiter confirmDomainChallenge(Long recruiterId, String token) {
        Recruiter r = recruiterRepository.findById(recruiterId)
                .orElseThrow(() -> new IllegalArgumentException("Recruiter not found: " + recruiterId));
        if (r.isDisposableEmail()) {
            throw new IllegalStateException("Disposable email domains cannot be verified.");
        }
        if (r.getChallengeToken() == null || !r.getChallengeToken().equalsIgnoreCase(token.trim())) {
            throw new IllegalArgumentException("Invalid verification challenge token.");
        }
        r.setVerificationStatus("VERIFIED");
        r.setChallengeToken(null);
        return recruiterRepository.save(r);
    }

    public List<Recruiter> listAll() {
        return recruiterRepository.findAll();
    }

    public Optional<Recruiter> findById(Long id) {
        return recruiterRepository.findById(id);
    }

    private static RiskFactor factor(String code, String category, String severity, int impact, String title, String evidence) {
        RiskFactor f = new RiskFactor();
        f.setCode(code);
        f.setCategory(category);
        f.setSeverity(severity);
        f.setScoreImpact(impact);
        f.setTitle(title);
        f.setEvidence(evidence);
        return f;
    }
}
