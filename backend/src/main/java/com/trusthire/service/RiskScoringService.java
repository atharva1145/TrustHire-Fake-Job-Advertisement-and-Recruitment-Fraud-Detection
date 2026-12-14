package com.trusthire.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.trusthire.dto.NlpAnalysisResponse;
import com.trusthire.entity.JobPosting;
import com.trusthire.entity.RiskAssessment;
import com.trusthire.entity.RiskFactor;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Service;

@Service
public class RiskScoringService {

    private final ObjectMapper objectMapper;

    public RiskScoringService(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public RiskAssessment computeAssessment(
            JobPosting job,
            NlpAnalysisResponse nlp,
            RecruiterVerificationService.RecruiterAssessment recruiterEval,
            CompanyValidationService.CompanyAssessment companyEval,
            int communityReportCount
    ) {
        int combinedTextScore = Math.min(100, (int) Math.round(0.45 * nlp.nlpScore() + 0.55 * nlp.linguisticScore()));
        int recruiterScore = recruiterEval.riskScore();
        int companyScore = companyEval.riskScore();
        int urlScore = nlp.urlRiskScore();
        int communityScore = Math.min(100, communityReportCount * 28);

        double weighted = 0.35 * combinedTextScore
                + 0.20 * recruiterScore
                + 0.15 * companyScore
                + 0.20 * urlScore
                + 0.10 * communityScore;

        int overall = (int) Math.round(weighted);

        List<RiskFactor> factors = new ArrayList<>();

        // Convert NLP linguistic signals
        if (nlp.signals() != null) {
            for (NlpAnalysisResponse.NlpSignal s : nlp.signals()) {
                RiskFactor rf = new RiskFactor();
                rf.setCode(s.code());
                rf.setCategory(s.category());
                rf.setSeverity(s.severity());
                rf.setScoreImpact(s.weight());
                rf.setTitle(s.title());
                rf.setEvidence(s.evidence());
                factors.add(rf);
            }
        }

        // Convert URL threat intel checks
        boolean confirmedMaliciousUrl = false;
        if (nlp.urlChecks() != null) {
            for (NlpAnalysisResponse.UrlCheck u : nlp.urlChecks()) {
                if (u.urlhausHit() || u.phishtankHit() || "MALICIOUS".equalsIgnoreCase(u.verdict())) {
                    confirmedMaliciousUrl = true;
                }
                if (u.riskScore() > 0) {
                    RiskFactor rf = new RiskFactor();
                    rf.setCode(u.phishtankHit() ? "PHISHTANK_MATCH" : (u.urlhausHit() ? "URLHAUS_MATCH" : "SUSPICIOUS_URL"));
                    rf.setCategory("URL");
                    rf.setSeverity(u.riskScore() >= 70 ? "CRITICAL" : "HIGH");
                    rf.setScoreImpact(u.riskScore());
                    rf.setTitle("Suspicious or malicious URL detected: " + u.domain());
                    rf.setEvidence(String.join("; ", u.flags()));
                    factors.add(rf);
                }
            }
        }

        factors.addAll(recruiterEval.factors());
        factors.addAll(companyEval.factors());

        if (communityReportCount > 0) {
            RiskFactor rf = new RiskFactor();
            rf.setCode("COMMUNITY_REPORTS");
            rf.setCategory("COMMUNITY");
            rf.setSeverity(communityReportCount >= 3 ? "CRITICAL" : "HIGH");
            rf.setScoreImpact(communityScore);
            rf.setTitle("Flagged by " + communityReportCount + " community fraud report(s)");
            rf.setEvidence("Job seekers have submitted " + communityReportCount + " report(s) regarding this listing.");
            factors.add(rf);
        }

        // Critical override rules so confirmed phishing/malware or registration-fee scams cannot be diluted
        boolean hasFeeSignal = factors.stream().anyMatch(f -> "REGISTRATION_FEE_REQUEST".equals(f.getCode()));
        if (confirmedMaliciousUrl) {
            overall = Math.max(overall, 85);
        }
        if (hasFeeSignal && recruiterScore >= 35) {
            overall = Math.max(overall, 80);
        } else if (hasFeeSignal) {
            overall = Math.max(overall, 68);
        }
        if ("CONFIRMED_FRAUD".equalsIgnoreCase(job.getModerationStatus())
                || "TAKEDOWN_ISSUED".equalsIgnoreCase(job.getModerationStatus())) {
            overall = Math.max(overall, 92);
        } else if ("VERIFIED_SAFE".equalsIgnoreCase(job.getModerationStatus())) {
            overall = Math.min(overall, 25);
        }

        overall = Math.max(0, Math.min(100, overall));
        String riskLevel = toRiskLevel(overall);

        String summary = buildSummary(riskLevel, overall, factors);
        String recommendation = buildRecommendation(riskLevel, confirmedMaliciousUrl, hasFeeSignal);

        RiskAssessment assessment = new RiskAssessment();
        assessment.setJobPosting(job);
        assessment.setOverallScore(overall);
        assessment.setRiskLevel(riskLevel);
        assessment.setNlpScore(nlp.nlpScore());
        assessment.setLinguisticScore(nlp.linguisticScore());
        assessment.setRecruiterRiskScore(recruiterScore);
        assessment.setCompanyRiskScore(companyScore);
        assessment.setUrlRiskScore(urlScore);
        assessment.setCommunityRiskScore(communityScore);
        assessment.setNlpFraudProbability(nlp.nlpFraudProbability());
        assessment.setSummaryExplanation(summary);
        assessment.setRecommendedAction(recommendation);
        assessment.setSalaryReason(nlp.salaryAnalysis() != null ? nlp.salaryAnalysis().reason() : "");
        assessment.setHighlightedPhrasesJson(toJson(nlp.highlightedPhrases()));
        assessment.setUrlChecksJson(toJson(nlp.urlChecks()));

        for (RiskFactor rf : factors) {
            assessment.addFactor(rf);
        }
        return assessment;
    }

    public static String toRiskLevel(int score) {
        if (score >= 75) return "CRITICAL";
        if (score >= 50) return "HIGH";
        if (score >= 25) return "MEDIUM";
        return "LOW";
    }

    private String buildSummary(String level, int score, List<RiskFactor> factors) {
        if (factors.isEmpty()) {
            return "Risk score " + score + "/100 (" + level + "). No significant fraud indicators detected across text, recruiter, company, or URL checks.";
        }
        String topTitles = factors.stream()
                .sorted((a, b) -> Integer.compare(b.getScoreImpact(), a.getScoreImpact()))
                .limit(3)
                .map(RiskFactor::getTitle)
                .reduce((a, b) -> a + "; " + b)
                .orElse("");
        return "Composite risk score " + score + "/100 (" + level + "). Primary signals: " + topTitles + ".";
    }

    private String buildRecommendation(String level, boolean maliciousUrl, boolean feeSignal) {
        if (maliciousUrl) {
            return "DO NOT CLICK application links or enter credentials. URL matched phishing/malware intelligence.";
        }
        if (feeSignal) {
            return "DO NOT PAY any registration, training, or deposit fee. Legitimate employers never charge candidates.";
        }
        return switch (level) {
            case "CRITICAL" -> "High probability of recruitment fraud. Avoid sharing personal documents, bank details, or money.";
            case "HIGH" -> "Multiple strong fraud indicators detected. Independently verify this role on the employer's official careers domain.";
            case "MEDIUM" -> "Some unverified recruiter or company attributes found. Confirm recruiter identity via official company channels before applying.";
            default -> "Low fraud risk detected. Standard job-search precautions still apply—never pay upfront fees.";
        };
    }

    private String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value != null ? value : List.of());
        } catch (JsonProcessingException e) {
            return "[]";
        }
    }
}
