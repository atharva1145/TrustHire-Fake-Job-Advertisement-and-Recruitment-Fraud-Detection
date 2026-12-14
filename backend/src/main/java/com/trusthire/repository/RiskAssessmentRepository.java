package com.trusthire.repository;

import com.trusthire.entity.RiskAssessment;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RiskAssessmentRepository extends JpaRepository<RiskAssessment, Long> {
    Optional<RiskAssessment> findTopByJobPostingIdOrderByAssessedAtDesc(Long jobId);
}
