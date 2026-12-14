package com.trusthire.repository;

import com.trusthire.entity.Company;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CompanyRepository extends JpaRepository<Company, Long> {
    Optional<Company> findByOfficialDomainIgnoreCase(String officialDomain);
    Optional<Company> findFirstByNameIgnoreCase(String name);
}
