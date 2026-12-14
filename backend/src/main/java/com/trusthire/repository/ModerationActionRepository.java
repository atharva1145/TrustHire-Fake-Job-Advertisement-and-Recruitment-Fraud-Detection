package com.trusthire.repository;

import com.trusthire.entity.ModerationAction;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ModerationActionRepository extends JpaRepository<ModerationAction, Long> {
    List<ModerationAction> findByJobPostingIdOrderByCreatedAtDesc(Long jobId);
    List<ModerationAction> findAllByOrderByCreatedAtDesc();
}
