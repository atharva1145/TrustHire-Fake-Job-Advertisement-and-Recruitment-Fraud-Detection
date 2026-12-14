package com.trusthire.repository;

import com.trusthire.entity.JobPosting;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface JobPostingRepository extends JpaRepository<JobPosting, Long> {
    List<JobPosting> findAllByOrderByCreatedAtDesc();
    List<JobPosting> findByRiskLevelOrderByCreatedAtDesc(String riskLevel);
    List<JobPosting> findByModerationStatusOrderByCreatedAtDesc(String moderationStatus);
    long countByRiskLevel(String riskLevel);
    long countByModerationStatus(String moderationStatus);
}
