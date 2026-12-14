package com.trusthire.entity;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "risk_assessments")
public class RiskAssessment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "job_id", nullable = false)
    private JobPosting jobPosting;

    @Column(name = "overall_score", nullable = false)
    private int overallScore;

    @Column(name = "risk_level", nullable = false, length = 16)
    private String riskLevel;

    @Column(name = "nlp_score", nullable = false)
    private int nlpScore;

    @Column(name = "linguistic_score", nullable = false)
    private int linguisticScore;

    @Column(name = "recruiter_risk_score", nullable = false)
    private int recruiterRiskScore;

    @Column(name = "company_risk_score", nullable = false)
    private int companyRiskScore;

    @Column(name = "url_risk_score", nullable = false)
    private int urlRiskScore;

    @Column(name = "community_risk_score", nullable = false)
    private int communityRiskScore;

    @Column(name = "nlp_fraud_probability", nullable = false)
    private double nlpFraudProbability;

    @Column(name = "summary_explanation", nullable = false, columnDefinition = "TEXT")
    private String summaryExplanation;

    @Column(name = "recommended_action", nullable = false, columnDefinition = "TEXT")
    private String recommendedAction;

    @Column(name = "highlighted_phrases_json", columnDefinition = "TEXT")
    private String highlightedPhrasesJson;

    @Column(name = "url_checks_json", columnDefinition = "TEXT")
    private String urlChecksJson;

    @Column(name = "salary_reason", columnDefinition = "TEXT")
    private String salaryReason;

    @Column(name = "assessed_at", nullable = false)
    private Instant assessedAt = Instant.now();

    @OneToMany(mappedBy = "assessment", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
    private List<RiskFactor> factors = new ArrayList<>();

    public void addFactor(RiskFactor factor) {
        factor.setAssessment(this);
        this.factors.add(factor);
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public JobPosting getJobPosting() { return jobPosting; }
    public void setJobPosting(JobPosting jobPosting) { this.jobPosting = jobPosting; }

    public int getOverallScore() { return overallScore; }
    public void setOverallScore(int overallScore) { this.overallScore = overallScore; }

    public String getRiskLevel() { return riskLevel; }
    public void setRiskLevel(String riskLevel) { this.riskLevel = riskLevel; }

    public int getNlpScore() { return nlpScore; }
    public void setNlpScore(int nlpScore) { this.nlpScore = nlpScore; }

    public int getLinguisticScore() { return linguisticScore; }
    public void setLinguisticScore(int linguisticScore) { this.linguisticScore = linguisticScore; }

    public int getRecruiterRiskScore() { return recruiterRiskScore; }
    public void setRecruiterRiskScore(int recruiterRiskScore) { this.recruiterRiskScore = recruiterRiskScore; }

    public int getCompanyRiskScore() { return companyRiskScore; }
    public void setCompanyRiskScore(int companyRiskScore) { this.companyRiskScore = companyRiskScore; }

    public int getUrlRiskScore() { return urlRiskScore; }
    public void setUrlRiskScore(int urlRiskScore) { this.urlRiskScore = urlRiskScore; }

    public int getCommunityRiskScore() { return communityRiskScore; }
    public void setCommunityRiskScore(int communityRiskScore) { this.communityRiskScore = communityRiskScore; }

    public double getNlpFraudProbability() { return nlpFraudProbability; }
    public void setNlpFraudProbability(double nlpFraudProbability) { this.nlpFraudProbability = nlpFraudProbability; }

    public String getSummaryExplanation() { return summaryExplanation; }
    public void setSummaryExplanation(String summaryExplanation) { this.summaryExplanation = summaryExplanation; }

    public String getRecommendedAction() { return recommendedAction; }
    public void setRecommendedAction(String recommendedAction) { this.recommendedAction = recommendedAction; }

    public String getHighlightedPhrasesJson() { return highlightedPhrasesJson; }
    public void setHighlightedPhrasesJson(String highlightedPhrasesJson) { this.highlightedPhrasesJson = highlightedPhrasesJson; }

    public String getUrlChecksJson() { return urlChecksJson; }
    public void setUrlChecksJson(String urlChecksJson) { this.urlChecksJson = urlChecksJson; }

    public String getSalaryReason() { return salaryReason; }
    public void setSalaryReason(String salaryReason) { this.salaryReason = salaryReason; }

    public Instant getAssessedAt() { return assessedAt; }
    public void setAssessedAt(Instant assessedAt) { this.assessedAt = assessedAt; }

    public List<RiskFactor> getFactors() { return factors; }
    public void setFactors(List<RiskFactor> factors) { this.factors = factors; }
}
