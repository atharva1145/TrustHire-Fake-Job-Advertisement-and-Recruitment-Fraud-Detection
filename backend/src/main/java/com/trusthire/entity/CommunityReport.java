package com.trusthire.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "community_reports")
public class CommunityReport {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "job_id", nullable = false)
    private JobPosting jobPosting;

    @Column(name = "reporter_alias", nullable = false, length = 128)
    private String reporterAlias;

    @Column(name = "reason_category", nullable = false, length = 64)
    private String reasonCategory;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String details;

    @Column(name = "evidence_url", length = 1024)
    private String evidenceUrl;

    @Column(nullable = false, length = 32)
    private String status = "OPEN";

    @Column(nullable = false)
    private int upvotes = 1;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public JobPosting getJobPosting() { return jobPosting; }
    public void setJobPosting(JobPosting jobPosting) { this.jobPosting = jobPosting; }

    public String getReporterAlias() { return reporterAlias; }
    public void setReporterAlias(String reporterAlias) { this.reporterAlias = reporterAlias; }

    public String getReasonCategory() { return reasonCategory; }
    public void setReasonCategory(String reasonCategory) { this.reasonCategory = reasonCategory; }

    public String getDetails() { return details; }
    public void setDetails(String details) { this.details = details; }

    public String getEvidenceUrl() { return evidenceUrl; }
    public void setEvidenceUrl(String evidenceUrl) { this.evidenceUrl = evidenceUrl; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public int getUpvotes() { return upvotes; }
    public void setUpvotes(int upvotes) { this.upvotes = upvotes; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}
