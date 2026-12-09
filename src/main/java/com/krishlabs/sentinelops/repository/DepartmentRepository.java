package com.krishlabs.sentinelops.repository;

import com.krishlabs.sentinelops.domain.Department;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface DepartmentRepository extends JpaRepository<Department, Long> {
    @EntityGraph(attributePaths = {"manager"})
    Page<Department> findByCompanyId(Long companyId, Pageable pageable);

    @Query("""
        SELECT d FROM Department d
        LEFT JOIN FETCH d.manager
        WHERE d.id = :departmentId AND d.company.id = :companyId
    """)
    Optional<Department> findByIdAndCompanyId(@Param("departmentId") Long departmentId,
                                              @Param("companyId") Long companyId);

    @Query("""
        SELECT d FROM Department d
        LEFT JOIN FETCH d.employees
        LEFT JOIN FETCH d.manager
        WHERE d.id = :departmentId AND d.company.id = :companyId
        """)
    Optional<Department> findDepartmentWithEmployees(
            @Param("companyId") Long companyId,
            @Param("departmentId") Long departmentId
    );

    boolean existsByIdAndCompanyId(Long departmentId, Long companyId);
}
