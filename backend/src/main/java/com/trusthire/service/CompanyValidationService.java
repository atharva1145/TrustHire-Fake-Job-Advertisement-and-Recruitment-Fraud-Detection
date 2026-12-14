package com.trusthire.service;

import com.trusthire.dto.JobSubmissionRequest;
import com.trusthire.entity.Company;
import com.trusthire.entity.RiskFactor;
import com.trusthire.repository.CompanyRepository;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Service;

@Service
public class CompanyValidationService {

    public record CompanyAssessment(
            Company company,
            int riskScore,
            List<RiskFactor> factors
    ) {}

    private final CompanyRepository companyRepository;

    public CompanyValidationService(CompanyRepository companyRepository) {
        this.companyRepository = companyRepository;
    }

    public CompanyAssessment evaluateAndUpsert(JobSubmissionRequest req) {
        List<RiskFactor> factors = new ArrayList<>();
        String name = req.companyName() != null ? req.companyName().trim() : "";
        String website = req.companyWebsite() != null ? req.companyWebsite().trim() : "";
        String domain = extractHost(website);

        if (name.isBlank()) {
            factors.add(factor("MISSING_COMPANY_NAME", "COMPANY", "HIGH", 45,
                    "Company name omitted from job advertisement",
                    "Anonymous job listings prevent applicants from verifying the hiring entity."));
            return new CompanyAssessment(null, 65, factors);
        }

        Optional<Company> existing = !domain.isBlank()
                ? companyRepository.findByOfficialDomainIgnoreCase(domain)
                : companyRepository.findFirstByNameIgnoreCase(name);
        if (existing.isEmpty()) {
            existing = companyRepository.findFirstByNameIgnoreCase(name);
        }

        Company company = existing.orElseGet(() -> {
            Company c = new Company();
            c.setName(name);
            c.setOfficialDomain(domain.isBlank() ? null : domain);
            c.setWebsiteUrl(website.isBlank() ? null : website);
            c.setIndustry(req.industry());
            c.setRegistrationNumber(req.companyRegistrationNumber());
            c.setProfileDescription(req.companyProfile());
            c.setVerificationStatus("UNVERIFIED");
            return companyRepository.save(c);
        });

        int score = 0;

        if ("FLAGGED".equalsIgnoreCase(company.getVerificationStatus())) {
            score += 80;
            factors.add(factor("FLAGGED_COMPANY", "COMPANY", "CRITICAL", 80,
                    "Company profile flagged in TrustHire registry",
                    "Entity '" + company.getName() + "' has been flagged during prior moderation."));
        } else if ("VERIFIED".equalsIgnoreCase(company.getVerificationStatus())) {
            // Verified company, but check if submitted website mismatches verified official domain
            if (!domain.isBlank() && company.getOfficialDomain() != null
                    && !domain.equalsIgnoreCase(company.getOfficialDomain())
                    && !domain.endsWith("." + company.getOfficialDomain())) {
                score += 65;
                factors.add(factor("COMPANY_DOMAIN_SPOOFING", "COMPANY", "CRITICAL", 65,
                        "Submitted website does not match verified company domain",
                        "Expected official domain '" + company.getOfficialDomain() + "', received '" + domain + "'."));
            }
        } else {
            score += 20;
            factors.add(factor("UNVERIFIED_COMPANY_REGISTRY", "COMPANY", "LOW", 20,
                    "Company is not yet verified in TrustHire employer registry",
                    "No verified corporate registration on file for '" + company.getName() + "'."));
        }

        if (website.isBlank()) {
            score += 25;
            factors.add(factor("MISSING_COMPANY_WEBSITE", "COMPANY", "MEDIUM", 25,
                    "No official company website provided",
                    "Missing official domain prevents corporate identity cross-validation."));
        }

        if (req.companyProfile() == null || req.companyProfile().trim().length() < 25) {
            score += 18;
            factors.add(factor("SPARSE_COMPANY_PROFILE", "COMPANY", "MEDIUM", 18,
                    "Company profile description is missing or overly brief",
                    "Authentic job postings typically include verifiable company overview details."));
        }

        if (!req.hasCompanyLogo()) {
            score += 8;
        }

        return new CompanyAssessment(company, Math.min(100, score), factors);
    }

    public Company updateVerificationStatus(Long companyId, String status, String registrationNumber) {
        Company c = companyRepository.findById(companyId)
                .orElseThrow(() -> new IllegalArgumentException("Company not found: " + companyId));
        c.setVerificationStatus(status.toUpperCase());
        if (registrationNumber != null && !registrationNumber.isBlank()) {
            c.setRegistrationNumber(registrationNumber.trim());
        }
        return companyRepository.save(c);
    }

    public List<Company> listAll() {
        return companyRepository.findAll();
    }

    public static String extractHost(String url) {
        if (url == null || url.isBlank()) return "";
        try {
            String normalized = url.contains("://") ? url : "https://" + url;
            String host = URI.create(normalized).getHost();
            if (host == null) return "";
            return host.toLowerCase().replaceFirst("^www\\.", "");
        } catch (Exception e) {
            return "";
        }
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
