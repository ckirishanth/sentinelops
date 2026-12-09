package com.krishlabs.sentinelops.repository;

import com.krishlabs.sentinelops.domain.Company;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface CompanyRepository extends JpaRepository<Company, Long>, JpaSpecificationExecutor<Company> {

    @Query("""
        SELECT c FROM Company c
        LEFT JOIN FETCH c.departments
        WHERE c.id = :companyId
        """)
    Optional<Company> findCompanyWithDepartments(Long companyId);

    boolean existsByName(String name);
}
