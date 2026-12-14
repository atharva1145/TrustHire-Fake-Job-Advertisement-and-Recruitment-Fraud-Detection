package com.trusthire.repository;

import com.trusthire.entity.Recruiter;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RecruiterRepository extends JpaRepository<Recruiter, Long> {
    Optional<Recruiter> findByEmailIgnoreCase(String email);
}
