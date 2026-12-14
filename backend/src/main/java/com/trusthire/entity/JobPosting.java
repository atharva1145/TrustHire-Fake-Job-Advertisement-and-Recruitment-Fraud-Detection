package com.trusthire.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "job_postings")
public class JobPosting {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String title;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "company_id")
    private Company company;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "recruiter_id")
    private Recruiter recruiter;

    @Column(name = "company_name")
    private String companyName;

    @Column(name = "company_website", length = 512)
    private String companyWebsite;

    @Column(name = "company_profile", columnDefinition = "TEXT")
    private String companyProfile;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String description;

    @Column(columnDefinition = "TEXT")
    private String requirements;

    @Column(columnDefinition = "TEXT")
    private String benefits;

    @Column(name = "salary_min")
    private Double salaryMin;

    @Column(name = "salary_max")
    private Double salaryMax;

    @Column(name = "salary_currency", length = 16)
    private String salaryCurrency = "USD";

    @Column(name = "salary_period", length = 16)
    private String salaryPeriod = "YEAR";

    @Column(name = "employment_type", length = 64)
    private String employmentType;

    @Column(name = "experience_level", length = 64)
    private String experienceLevel;

    private String location;

    @Column(nullable = false)
    private boolean telecommuting = false;

    @Column(name = "has_company_logo", nullable = false)
    private boolean hasCompanyLogo = false;

    @Column(name = "application_url", length = 1024)
    private String applicationUrl;

    @Column(name = "recruiter_email")
    private String recruiterEmail;

    @Column(name = "recruiter_name")
    private String recruiterName;

    @Column(name = "recruiter_phone", length = 64)
    private String recruiterPhone;

    @Column(name = "recruiter_profile_url", length = 512)
    private String recruiterProfileUrl;

    @Column(name = "moderation_status", nullable = false, length = 32)
    private String moderationStatus = "ACTIVE";

    @Column(name = "overall_risk_score", nullable = false)
    private int overallRiskScore = 0;

    @Column(name = "risk_level", nullable = false, length = 16)
    private String riskLevel = "LOW";

    @Column(name = "community_report_count", nullable = false)
    private int communityReportCount = 0;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    @PreUpdate
    public void onUpdate() {
        this.updatedAt = Instant.now();
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public Company getCompany() { return company; }
    public void setCompany(Company company) { this.company = company; }

    public Recruiter getRecruiter() { return recruiter; }
    public void setRecruiter(Recruiter recruiter) { this.recruiter = recruiter; }

    public String getCompanyName() { return companyName; }
    public void setCompanyName(String companyName) { this.companyName = companyName; }

    public String getCompanyWebsite() { return companyWebsite; }
    public void setCompanyWebsite(String companyWebsite) { this.companyWebsite = companyWebsite; }

    public String getCompanyProfile() { return companyProfile; }
    public void setCompanyProfile(String companyProfile) { this.companyProfile = companyProfile; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public String getRequirements() { return requirements; }
    public void setRequirements(String requirements) { this.requirements = requirements; }

    public String getBenefits() { return benefits; }
    public void setBenefits(String benefits) { this.benefits = benefits; }

    public Double getSalaryMin() { return salaryMin; }
    public void setSalaryMin(Double salaryMin) { this.salaryMin = salaryMin; }

    public Double getSalaryMax() { return salaryMax; }
    public void setSalaryMax(Double salaryMax) { this.salaryMax = salaryMax; }

    public String getSalaryCurrency() { return salaryCurrency; }
    public void setSalaryCurrency(String salaryCurrency) { this.salaryCurrency = salaryCurrency; }

    public String getSalaryPeriod() { return salaryPeriod; }
    public void setSalaryPeriod(String salaryPeriod) { this.salaryPeriod = salaryPeriod; }

    public String getEmploymentType() { return employmentType; }
    public void setEmploymentType(String employmentType) { this.employmentType = employmentType; }

    public String getExperienceLevel() { return experienceLevel; }
    public void setExperienceLevel(String experienceLevel) { this.experienceLevel = experienceLevel; }

    public String getLocation() { return location; }
    public void setLocation(String location) { this.location = location; }

    public boolean isTelecommuting() { return telecommuting; }
    public void setTelecommuting(boolean telecommuting) { this.telecommuting = telecommuting; }

    public boolean isHasCompanyLogo() { return hasCompanyLogo; }
    public void setHasCompanyLogo(boolean hasCompanyLogo) { this.hasCompanyLogo = hasCompanyLogo; }

    public String getApplicationUrl() { return applicationUrl; }
    public void setApplicationUrl(String applicationUrl) { this.applicationUrl = applicationUrl; }

    public String getRecruiterEmail() { return recruiterEmail; }
    public void setRecruiterEmail(String recruiterEmail) { this.recruiterEmail = recruiterEmail; }

    public String getRecruiterName() { return recruiterName; }
    public void setRecruiterName(String recruiterName) { this.recruiterName = recruiterName; }

    public String getRecruiterPhone() { return recruiterPhone; }
    public void setRecruiterPhone(String recruiterPhone) { this.recruiterPhone = recruiterPhone; }

    public String getRecruiterProfileUrl() { return recruiterProfileUrl; }
    public void setRecruiterProfileUrl(String recruiterProfileUrl) { this.recruiterProfileUrl = recruiterProfileUrl; }

    public String getModerationStatus() { return moderationStatus; }
    public void setModerationStatus(String moderationStatus) { this.moderationStatus = moderationStatus; }

    public int getOverallRiskScore() { return overallRiskScore; }
    public void setOverallRiskScore(int overallRiskScore) { this.overallRiskScore = overallRiskScore; }

    public String getRiskLevel() { return riskLevel; }
    public void setRiskLevel(String riskLevel) { this.riskLevel = riskLevel; }

    public int getCommunityReportCount() { return communityReportCount; }
    public void setCommunityReportCount(int communityReportCount) { this.communityReportCount = communityReportCount; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }

    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
