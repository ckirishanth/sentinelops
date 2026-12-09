package com.krishlabs.sentinelops.mapper;

import com.krishlabs.sentinelops.domain.Department;
import com.krishlabs.sentinelops.domain.Employee;
import com.krishlabs.sentinelops.dto.employee.EmployeeCreateRequest;
import com.krishlabs.sentinelops.dto.employee.EmployeePatchRequest;
import com.krishlabs.sentinelops.dto.employee.EmployeeResponse;
import com.krishlabs.sentinelops.dto.employee.EmployeeUpdateRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

class EmployeeMapperTest {

    private EmployeeMapper employeeMapper;

    @BeforeEach
    void setUp() {
        employeeMapper = new EmployeeMapper();
    }

    @Test
    void toEntity_stripsFieldsAndWiresBidirectionalDepartmentRelationship() {
        Department department = new Department();
        EmployeeCreateRequest request = new EmployeeCreateRequest(" \u2000Ada Wong\t ", "  Senior SRE\n ");

        Employee employee = employeeMapper.toEntity(request, department);

        assertThat(employee.getName()).isEqualTo("Ada Wong");
        assertThat(employee.getRole()).isEqualTo("Senior SRE");
        assertThat(employee.getDepartment()).isSameAs(department);
        assertThat(department.getEmployees()).containsExactly(employee);
    }

    @Test
    void updateEntity_stripsNameAndRole() {
        Employee employee = new Employee();
        employee.setName("Old Name");
        employee.setRole("Old Role");
        EmployeeUpdateRequest request = new EmployeeUpdateRequest(" \u2000Leon Kennedy\t ", "  Platform Lead\n ");

        employeeMapper.updateEntity(employee, request);

        assertThat(employee.getName()).isEqualTo("Leon Kennedy");
        assertThat(employee.getRole()).isEqualTo("Platform Lead");
    }

    @Test
    void patchEntity_updatesNameOnlyWhenRoleIsNull() {
        Employee employee = new Employee();
        employee.setName("Claire Redfield");
        employee.setRole("Staff Engineer");

        employeeMapper.patchEntity(employee, new EmployeePatchRequest("  Claire R.  ", null));

        assertThat(employee.getName()).isEqualTo("Claire R.");
        assertThat(employee.getRole()).isEqualTo("Staff Engineer");
    }

    @Test
    void patchEntity_updatesRoleOnlyWhenNameIsNull() {
        Employee employee = new Employee();
        employee.setName("Claire Redfield");
        employee.setRole("Staff Engineer");

        employeeMapper.patchEntity(employee, new EmployeePatchRequest(null, "\tPrincipal Engineer "));

        assertThat(employee.getName()).isEqualTo("Claire Redfield");
        assertThat(employee.getRole()).isEqualTo("Principal Engineer");
    }

    @Test
    void patchEntity_updatesBothWhenNameAndRoleAreProvided() {
        Employee employee = new Employee();
        employee.setName("Claire Redfield");
        employee.setRole("Staff Engineer");

        employeeMapper.patchEntity(employee, new EmployeePatchRequest("  Claire R.  ", "  Principal Engineer  "));

        assertThat(employee.getName()).isEqualTo("Claire R.");
        assertThat(employee.getRole()).isEqualTo("Principal Engineer");
    }

    @Test
    void patchEntity_leavesBothUnchangedWhenNameAndRoleAreNull() {
        Employee employee = new Employee();
        employee.setName("Jill Valentine");
        employee.setRole("Security Lead");

        employeeMapper.patchEntity(employee, new EmployeePatchRequest(null, null));

        assertThat(employee.getName()).isEqualTo("Jill Valentine");
        assertThat(employee.getRole()).isEqualTo("Security Lead");
    }

    @Test
    void toResponse_mapsAllEntityAndAuditFields() {
        Department department = new Department();
        ReflectionTestUtils.setField(department, "id", 15L);

        Employee employee = new Employee();
        employee.setName("Chris Redfield");
        employee.setRole("Incident Commander");
        department.addEmployee(employee);

        Instant createdAt = Instant.parse("2026-03-01T12:00:00Z");
        Instant updatedAt = Instant.parse("2026-03-02T14:30:00Z");
        ReflectionTestUtils.setField(employee, "id", 88L);
        ReflectionTestUtils.setField(employee, "version", 4L);
        ReflectionTestUtils.setField(employee, "createdAt", createdAt);
        ReflectionTestUtils.setField(employee, "updatedAt", updatedAt);

        EmployeeResponse response = employeeMapper.toResponse(employee);

        assertThat(response.id()).isEqualTo(88L);
        assertThat(response.name()).isEqualTo("Chris Redfield");
        assertThat(response.role()).isEqualTo("Incident Commander");
        assertThat(response.departmentId()).isEqualTo(15L);
        assertThat(response.version()).isEqualTo(4L);
        assertThat(response.createdAt()).isEqualTo(createdAt);
        assertThat(response.updatedAt()).isEqualTo(updatedAt);
    }
}
