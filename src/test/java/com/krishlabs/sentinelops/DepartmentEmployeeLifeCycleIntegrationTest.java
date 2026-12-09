package com.krishlabs.sentinelops;

import com.krishlabs.sentinelops.domain.Company;
import com.krishlabs.sentinelops.domain.Department;
import com.krishlabs.sentinelops.domain.Employee;
import com.krishlabs.sentinelops.repository.CompanyRepository;
import com.krishlabs.sentinelops.repository.DepartmentRepository;
import com.krishlabs.sentinelops.repository.EmployeeRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Pageable;

import static org.assertj.core.api.Assertions.assertThat;

public class DepartmentEmployeeLifeCycleIntegrationTest extends BaseIntegrationTest {

    @Autowired
    private CompanyRepository companyRepository;

    @Autowired
    private DepartmentRepository departmentRepository;

    @Autowired
    private EmployeeRepository employeeRepository;

    private Long companyId;
    private Long departmentId;
    private Long managerEmployeeId;

    @BeforeEach
    void setUp() {
        employeeRepository.deleteAll();
        departmentRepository.deleteAll();
        companyRepository.deleteAll();

        // 1. Create Company
        Company company = new Company();
        company.setName("Nexus Corp");
        company.setCeo("Claire Redfield");
        company.setHeadquarters("Hamburg");
        company.setIndustry("Technology");
        company.setFoundedYear(2020);
        company = companyRepository.saveAndFlush(company);
        this.companyId = company.getId();

        // 2. Create Department
        Department dept = new Department();
        dept.setName("Core Platform");
        dept.setCompany(company);
        dept = departmentRepository.saveAndFlush(dept);
        this.departmentId = dept.getId();

        // 3. Create Manager Employee
        Employee manager = new Employee();
        manager.setName("Leon Kennedy");
        manager.setRole("Platform Lead");
        dept.addEmployee(manager);
        dept.assignManager(manager);
        dept = departmentRepository.saveAndFlush(dept);
        this.managerEmployeeId = dept.getManager().getId();

        // 4. Create Staff Employee in the same department
        Employee staff = new Employee();
        staff.setName("Ada Wong");
        staff.setRole("Site Reliability Engineer");
        dept.addEmployee(staff);
        departmentRepository.saveAndFlush(dept);
    }

    @Test
    @DisplayName("Deleting manager employee safely nullifies manager_id without deleting department")
    void shouldNullifyManagerWhenManagerEmployeeIsDeleted() {
        restTestClient.delete()
                .uri("/api/v1/companies/{companyId}/departments/{deptId}/employees/{empId}",
                        companyId, departmentId, managerEmployeeId)
                .exchange()
                .expectStatus().isNoContent();

        // 1. Manager employee record should be gone
        assertThat(employeeRepository.findById(managerEmployeeId)).isEmpty();

        // 2. Department should still exist
        Department updatedDept = departmentRepository.findById(departmentId).orElseThrow();
        assertThat(updatedDept).isNotNull();

        // 3. Department manager reference should now be null
        assertThat(updatedDept.getManager()).isNull();

        // 4. Other employees in that department must remain intact
        assertThat(employeeRepository.findByDepartmentId(departmentId, Pageable.unpaged())).size().isEqualTo(1);
    }

    @Test
    @DisplayName("Deleting department cascades and deletes all associated employees")
    void shouldCascadeDeleteEmployeesWhenDepartmentDeleted() {
        restTestClient.delete()
                .uri("/api/v1/companies/{companyId}/departments/{deptId}", companyId, departmentId)
                .exchange()
                .expectStatus().isNoContent();

        assertThat(departmentRepository.findById(departmentId)).isEmpty();
        assertThat(employeeRepository.findByDepartmentId(departmentId, Pageable.unpaged())).isEmpty();
    }
}
