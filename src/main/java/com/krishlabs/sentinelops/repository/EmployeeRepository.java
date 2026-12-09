package com.krishlabs.sentinelops.repository;

import com.krishlabs.sentinelops.domain.Employee;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface EmployeeRepository extends JpaRepository<Employee, Long> {

    @Query("""
        SELECT e FROM Employee e
        JOIN FETCH e.department d
        JOIN FETCH d.company c
        WHERE e.id = :employeeId AND d.id = :departmentId AND c.id = :companyId
        """)
    Optional<Employee> findByIdAndDepartmentIdAndCompanyId(
            @Param("employeeId") Long employeeId,
            @Param("departmentId") Long departmentId,
            @Param("companyId") Long companyId
    );

    @EntityGraph(attributePaths = {"department"})
    Page<Employee> findByDepartmentId(Long departmentId, Pageable pageable);

    boolean existsByIdAndDepartmentId(Long employeeId, Long departmentId);
}
