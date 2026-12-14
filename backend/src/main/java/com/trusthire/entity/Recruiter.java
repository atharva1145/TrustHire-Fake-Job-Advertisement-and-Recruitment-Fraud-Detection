package com.trusthire.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "recruiters")
public class Recruiter {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "full_name")
    private String fullName;

    @Column(nullable = false, unique = true)
    private String email;

    @Column(name = "email_domain")
    private String emailDomain;

    @Column(length = 64)
    private String phone;

    @Column(name = "profile_url", length = 512)
    private String profileUrl;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "company_id")
    private Company company;

    @Column(name = "verification_status", nullable = false, length = 32)
    private String verificationStatus = "UNVERIFIED";

    @Column(name = "challenge_token", length = 64)
    private String challengeToken;

    @Column(name = "is_disposable_email", nullable = false)
    private boolean disposableEmail = false;

    @Column(name = "is_free_webmail", nullable = false)
    private boolean freeWebmail = false;

    @Column(name = "fraud_report_count", nullable = false)
    private int fraudReportCount = 0;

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

    public String getFullName() { return fullName; }
    public void setFullName(String fullName) { this.fullName = fullName; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public String getEmailDomain() { return emailDomain; }
    public void setEmailDomain(String emailDomain) { this.emailDomain = emailDomain; }

    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }

    public String getProfileUrl() { return profileUrl; }
    public void setProfileUrl(String profileUrl) { this.profileUrl = profileUrl; }

    public Company getCompany() { return company; }
    public void setCompany(Company company) { this.company = company; }

    public String getVerificationStatus() { return verificationStatus; }
    public void setVerificationStatus(String verificationStatus) { this.verificationStatus = verificationStatus; }

    public String getChallengeToken() { return challengeToken; }
    public void setChallengeToken(String challengeToken) { this.challengeToken = challengeToken; }

    public boolean isDisposableEmail() { return disposableEmail; }
    public void setDisposableEmail(boolean disposableEmail) { this.disposableEmail = disposableEmail; }

    public boolean isFreeWebmail() { return freeWebmail; }
    public void setFreeWebmail(boolean freeWebmail) { this.freeWebmail = freeWebmail; }

    public int getFraudReportCount() { return fraudReportCount; }
    public void setFraudReportCount(int fraudReportCount) { this.fraudReportCount = fraudReportCount; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }

    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
