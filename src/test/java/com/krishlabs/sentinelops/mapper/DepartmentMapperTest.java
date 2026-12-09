package com.krishlabs.sentinelops.mapper;

import com.krishlabs.sentinelops.domain.Company;
import com.krishlabs.sentinelops.domain.Department;
import com.krishlabs.sentinelops.domain.Employee;
import com.krishlabs.sentinelops.dto.department.DepartmentCreateRequest;
import com.krishlabs.sentinelops.dto.department.DepartmentPatchRequest;
import com.krishlabs.sentinelops.dto.department.DepartmentResponse;
import com.krishlabs.sentinelops.dto.department.DepartmentUpdateRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

class DepartmentMapperTest {

    private DepartmentMapper departmentMapper;

    @BeforeEach
    void setUp() {
        departmentMapper = new DepartmentMapper();
    }

    @Test
    void toEntity_stripsNameAndWiresBidirectionalCompanyRelationship() {
        Company company = new Company();
        DepartmentCreateRequest request = new DepartmentCreateRequest(" \u2000Platform Engineering\t ", 99L);

        Department department = departmentMapper.toEntity(request, company);

        assertThat(department.getName()).isEqualTo("Platform Engineering");
        assertThat(department.getCompany()).isSameAs(company);
        assertThat(company.getDepartments()).containsExactly(department);
        assertThat(department.getManager()).isNull();
    }

    @Test
    void updateEntity_stripsNameAndAssignsManager() {
        Department department = new Department();
        department.setName("Old Name");
        Employee manager = new Employee();
        department.addEmployee(manager);

        DepartmentUpdateRequest request = new DepartmentUpdateRequest("  Security Ops\n ", 10L);

        departmentMapper.updateEntity(department, request, manager);

        assertThat(department.getName()).isEqualTo("Security Ops");
        assertThat(department.getManager()).isSameAs(manager);
    }

    @Test
    void updateEntity_clearsManagerWhenNull() {
        Department department = new Department();
        department.setName("Old Name");
        Employee existingManager = new Employee();
        department.addEmployee(existingManager);
        department.assignManager(existingManager);

        DepartmentUpdateRequest request = new DepartmentUpdateRequest("  Platform Ops  ", null);

        departmentMapper.updateEntity(department, request, null);

        assertThat(department.getName()).isEqualTo("Platform Ops");
        assertThat(department.getManager()).isNull();
    }

    @Test
    void patchEntity_updatesNameOnlyWhenManagerIdIsNull() {
        Department department = new Department();
        department.setName("Core");
        Employee existingManager = new Employee();
        department.addEmployee(existingManager);
        department.assignManager(existingManager);

        DepartmentPatchRequest request = new DepartmentPatchRequest("  Core Platform  ", null);

        departmentMapper.patchEntity(department, request, null);

        assertThat(department.getName()).isEqualTo("Core Platform");
        assertThat(department.getManager()).isSameAs(existingManager);
    }

    @Test
    void patchEntity_updatesManagerOnlyWhenNameIsNull() {
        Department department = new Department();
        department.setName("Core");
        Employee newManager = new Employee();
        department.addEmployee(newManager);

        DepartmentPatchRequest request = new DepartmentPatchRequest(null, 5L);

        departmentMapper.patchEntity(department, request, newManager);

        assertThat(department.getName()).isEqualTo("Core");
        assertThat(department.getManager()).isSameAs(newManager);
    }

    @Test
    void patchEntity_updatesBothWhenNameAndManagerIdAreProvided() {
        Department department = new Department();
        department.setName("Core");
        Employee newManager = new Employee();
        department.addEmployee(newManager);

        DepartmentPatchRequest request = new DepartmentPatchRequest("\tReliability  ", 5L);

        departmentMapper.patchEntity(department, request, newManager);

        assertThat(department.getName()).isEqualTo("Reliability");
        assertThat(department.getManager()).isSameAs(newManager);
    }

    @Test
    void patchEntity_leavesBothUnchangedWhenNameAndManagerIdAreNull() {
        Department department = new Department();
        department.setName("Core");
        Employee existingManager = new Employee();
        department.addEmployee(existingManager);
        department.assignManager(existingManager);

        DepartmentPatchRequest request = new DepartmentPatchRequest(null, null);

        departmentMapper.patchEntity(department, request, null);

        assertThat(department.getName()).isEqualTo("Core");
        assertThat(department.getManager()).isSameAs(existingManager);
    }

    @Test
    void toResponse_mapsFieldsIncludingManagerIdWhenAssigned() {
        Company company = new Company();
        ReflectionTestUtils.setField(company, "id", 12L);

        Department department = new Department();
        department.setName("Data Platform");
        company.addDepartment(department);

        Employee manager = new Employee();
        ReflectionTestUtils.setField(manager, "id", 44L);
        department.addEmployee(manager);
        department.assignManager(manager);

        Instant createdAt = Instant.parse("2026-02-01T10:00:00Z");
        Instant updatedAt = Instant.parse("2026-02-02T11:00:00Z");
        ReflectionTestUtils.setField(department, "id", 25L);
        ReflectionTestUtils.setField(department, "version", 2L);
        ReflectionTestUtils.setField(department, "createdAt", createdAt);
        ReflectionTestUtils.setField(department, "updatedAt", updatedAt);

        DepartmentResponse response = departmentMapper.toResponse(department);

        assertThat(response.id()).isEqualTo(25L);
        assertThat(response.name()).isEqualTo("Data Platform");
        assertThat(response.companyId()).isEqualTo(12L);
        assertThat(response.managerId()).isEqualTo(44L);
        assertThat(response.version()).isEqualTo(2L);
        assertThat(response.createdAt()).isEqualTo(createdAt);
        assertThat(response.updatedAt()).isEqualTo(updatedAt);
    }

    @Test
    void toResponse_mapsNullManagerIdWhenNoManagerAssigned() {
        Company company = new Company();
        ReflectionTestUtils.setField(company, "id", 12L);

        Department department = new Department();
        department.setName("Data Platform");
        company.addDepartment(department);

        Instant createdAt = Instant.parse("2026-02-01T10:00:00Z");
        Instant updatedAt = Instant.parse("2026-02-02T11:00:00Z");
        ReflectionTestUtils.setField(department, "id", 26L);
        ReflectionTestUtils.setField(department, "version", 1L);
        ReflectionTestUtils.setField(department, "createdAt", createdAt);
        ReflectionTestUtils.setField(department, "updatedAt", updatedAt);

        DepartmentResponse response = departmentMapper.toResponse(department);

        assertThat(response.id()).isEqualTo(26L);
        assertThat(response.name()).isEqualTo("Data Platform");
        assertThat(response.companyId()).isEqualTo(12L);
        assertThat(response.managerId()).isNull();
        assertThat(response.version()).isEqualTo(1L);
        assertThat(response.createdAt()).isEqualTo(createdAt);
        assertThat(response.updatedAt()).isEqualTo(updatedAt);
    }
}
