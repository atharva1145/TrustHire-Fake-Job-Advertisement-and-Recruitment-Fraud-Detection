package com.trusthire.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;

public record NlpAnalysisResponse(
        @JsonProperty("nlp_fraud_probability") double nlpFraudProbability,
        @JsonProperty("nlp_score") int nlpScore,
        @JsonProperty("linguistic_score") int linguisticScore,
        @JsonProperty("url_risk_score") int urlRiskScore,
        @JsonProperty("dataset_source") String datasetSource,
        List<NlpSignal> signals,
        @JsonProperty("highlighted_phrases") List<String> highlightedPhrases,
        @JsonProperty("salary_analysis") SalaryAnalysis salaryAnalysis,
        @JsonProperty("url_checks") List<UrlCheck> urlChecks,
        @JsonProperty("recruiter_domain_intel") DomainIntel recruiterDomainIntel,
        @JsonProperty("extracted_urls") List<String> extractedUrls,
        @JsonProperty("top_model_features") List<String> topModelFeatures
) {
    public record NlpSignal(
            String code,
            String category,
            String severity,
            int weight,
            String title,
            String evidence,
            @JsonProperty("matched_terms") List<String> matchedTerms
    ) {}

    public record SalaryAnalysis(
            boolean suspicious,
            int score,
            @JsonProperty("annualized_min_usd") Double annualizedMinUsd,
            @JsonProperty("annualized_max_usd") Double annualizedMaxUsd,
            String reason
    ) {}

    public record UrlCheck(
            String url,
            String domain,
            @JsonProperty("risk_score") int riskScore,
            String verdict,
            @JsonProperty("urlhaus_hit") boolean urlhausHit,
            @JsonProperty("phishtank_hit") boolean phishtankHit,
            @JsonProperty("domain_age_days") Integer domainAgeDays,
            List<String> flags,
            @JsonProperty("threat_source") String threatSource
    ) {}

    public record DomainIntel(
            String domain,
            @JsonProperty("is_disposable_email") boolean disposableEmail,
            @JsonProperty("is_free_webmail") boolean freeWebmail,
            @JsonProperty("matches_company_domain") Boolean matchesCompanyDomain,
            @JsonProperty("has_mx_record") Boolean hasMxRecord,
            @JsonProperty("has_a_record") Boolean hasARecord,
            @JsonProperty("domain_age_days") Integer domainAgeDays,
            @JsonProperty("brand_impersonation_target") String brandImpersonationTarget,
            List<String> notes
    ) {}
}
