package com.trusthire.controller;

import com.trusthire.dto.NlpAnalysisResponse;
import com.trusthire.entity.Company;
import com.trusthire.entity.Recruiter;
import com.trusthire.service.CompanyValidationService;
import com.trusthire.service.NlpWorkerClient;
import com.trusthire.service.RecruiterVerificationService;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class VerificationController {

    private final RecruiterVerificationService recruiterService;
    private final CompanyValidationService companyService;
    private final NlpWorkerClient nlpClient;

    public VerificationController(
            RecruiterVerificationService recruiterService,
            CompanyValidationService companyService,
            NlpWorkerClient nlpClient
    ) {
        this.recruiterService = recruiterService;
        this.companyService = companyService;
        this.nlpClient = nlpClient;
    }

    @GetMapping("/recruiters")
    public List<Map<String, Object>> listRecruiters() {
        return recruiterService.listAll().stream().map(this::toRecruiterView).toList();
    }

    @PostMapping("/recruiters/{id}/challenge")
    public Map<String, Object> initiateChallenge(@PathVariable Long id) {
        return toRecruiterView(recruiterService.initiateDomainChallenge(id));
    }

    @PostMapping("/recruiters/{id}/verify")
    public Map<String, Object> verifyChallenge(@PathVariable Long id, @RequestBody Map<String, String> body) {
        String token = body.getOrDefault("token", "");
        return toRecruiterView(recruiterService.confirmDomainChallenge(id, token));
    }

    @GetMapping("/companies")
    public List<Company> listCompanies() {
        return companyService.listAll();
    }

    @PostMapping("/companies/{id}/verify")
    public Company verifyCompany(@PathVariable Long id, @RequestBody Map<String, String> body) {
        String status = body.getOrDefault("status", "VERIFIED");
        String reg = body.get("registrationNumber");
        return companyService.updateVerificationStatus(id, status, reg);
    }

    @PostMapping("/urls/check")
    public NlpAnalysisResponse.UrlCheck checkUrl(@RequestBody Map<String, String> body) {
        return nlpClient.checkSingleUrl(
                body.getOrDefault("url", ""),
                body.getOrDefault("companyName", ""),
                body.getOrDefault("companyWebsite", "")
        );
    }

    private Map<String, Object> toRecruiterView(Recruiter r) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", r.getId());
        m.put("fullName", r.getFullName());
        m.put("email", r.getEmail());
        m.put("emailDomain", r.getEmailDomain());
        m.put("phone", r.getPhone());
        m.put("profileUrl", r.getProfileUrl());
        m.put("verificationStatus", r.getVerificationStatus());
        m.put("challengeToken", r.getChallengeToken());
        m.put("disposableEmail", r.isDisposableEmail());
        m.put("freeWebmail", r.isFreeWebmail());
        m.put("fraudReportCount", r.getFraudReportCount());
        m.put("companyName", r.getCompany() != null ? r.getCompany().getName() : null);
        return m;
    }
}
