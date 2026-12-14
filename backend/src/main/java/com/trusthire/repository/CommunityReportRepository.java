package com.trusthire.repository;

import com.trusthire.entity.CommunityReport;
import java.time.Instant;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CommunityReportRepository extends JpaRepository<CommunityReport, Long> {
    List<CommunityReport> findByJobPostingIdOrderByCreatedAtDesc(Long jobId);
    List<CommunityReport> findAllByOrderByCreatedAtDesc();
    long countByJobPostingIdAndStatusNot(Long jobId, String status);
    boolean existsByJobPostingIdAndReporterAliasIgnoreCase(Long jobId, String reporterAlias);
    long countByReporterAliasIgnoreCaseAndCreatedAtAfter(String reporterAlias, Instant after);
}
