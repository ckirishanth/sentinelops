package com.krishlabs.sentinelops.service;

import com.krishlabs.sentinelops.domain.Department;
import com.krishlabs.sentinelops.domain.Employee;
import com.krishlabs.sentinelops.dto.employee.EmployeeCreateRequest;
import com.krishlabs.sentinelops.dto.employee.EmployeePatchRequest;
import com.krishlabs.sentinelops.dto.employee.EmployeeResponse;
import com.krishlabs.sentinelops.dto.employee.EmployeeUpdateRequest;
import com.krishlabs.sentinelops.exception.ResourceNotFoundException;
import com.krishlabs.sentinelops.mapper.EmployeeMapper;
import com.krishlabs.sentinelops.repository.DepartmentRepository;
import com.krishlabs.sentinelops.repository.EmployeeRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class EmployeeServiceTest {

    @Mock
    private EmployeeRepository employeeRepository;

    @Mock
    private DepartmentRepository departmentRepository;

    @Mock
    private EmployeeMapper employeeMapper;

    @InjectMocks
    private EmployeeService employeeService;

    @Test
    void getEmployee_returnsMappedResponseWhenFound() {
        Employee employee = employeeWithId(30L, "Ada Wong", "SRE");
        EmployeeResponse expected = employeeResponse(30L, "Ada Wong", "SRE", 10L);

        when(employeeRepository.findByIdAndDepartmentIdAndCompanyId(30L, 10L, 1L))
                .thenReturn(Optional.of(employee));
        when(employeeMapper.toResponse(employee)).thenReturn(expected);

        EmployeeResponse result = employeeService.getEmployee(1L, 10L, 30L);

        assertThat(result).isEqualTo(expected);
    }

    @Test
    void getEmployee_throwsResourceNotFoundWhenMissing() {
        when(employeeRepository.findByIdAndDepartmentIdAndCompanyId(30L, 10L, 1L))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> employeeService.getEmployee(1L, 10L, 30L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Employee not found with id: 30");

        verifyNoInteractions(employeeMapper);
    }

    @Test
    void createEmployee_mapsSavesAndReturnsResponse() {
        Department department = departmentWithId(10L);
        EmployeeCreateRequest request = new EmployeeCreateRequest("Ada Wong", "SRE");
        Employee mapped = new Employee();
        Employee saved = employeeWithId(30L, "Ada Wong", "SRE");
        EmployeeResponse expected = employeeResponse(30L, "Ada Wong", "SRE", 10L);

        when(departmentRepository.findByIdAndCompanyId(10L, 1L)).thenReturn(Optional.of(department));
        when(employeeMapper.toEntity(request, department)).thenReturn(mapped);
        when(employeeRepository.save(mapped)).thenReturn(saved);
        when(employeeMapper.toResponse(saved)).thenReturn(expected);

        EmployeeResponse result = employeeService.createEmployee(1L, 10L, request);

        assertThat(result).isEqualTo(expected);
        InOrder order = inOrder(employeeMapper, employeeRepository);
        order.verify(employeeMapper).toEntity(request, department);
        order.verify(employeeRepository).save(mapped);
        order.verify(employeeMapper).toResponse(saved);
    }

    @Test
    void createEmployee_throwsResourceNotFoundWhenDepartmentMissing() {
        EmployeeCreateRequest request = new EmployeeCreateRequest("Ada Wong", "SRE");
        when(departmentRepository.findByIdAndCompanyId(10L, 1L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> employeeService.createEmployee(1L, 10L, request))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Department not found with id: 10");

        verifyNoInteractions(employeeMapper, employeeRepository);
    }

    @Test
    void updateEmployee_updatesAndReturnsMappedResponse() {
        Employee employee = employeeWithId(30L, "Old", "Old Role");
        EmployeeUpdateRequest request = new EmployeeUpdateRequest("Leon Kennedy", "Platform Lead");
        EmployeeResponse expected = employeeResponse(30L, "Leon Kennedy", "Platform Lead", 10L);

        when(employeeRepository.findByIdAndDepartmentIdAndCompanyId(30L, 10L, 1L))
                .thenReturn(Optional.of(employee));
        when(employeeMapper.toResponse(employee)).thenReturn(expected);

        EmployeeResponse result = employeeService.updateEmployee(1L, 10L, 30L, request);

        assertThat(result).isEqualTo(expected);
        InOrder order = inOrder(employeeMapper);
        order.verify(employeeMapper).updateEntity(employee, request);
        order.verify(employeeMapper).toResponse(employee);
    }

    @Test
    void updateEmployee_throwsResourceNotFoundWhenMissing() {
        EmployeeUpdateRequest request = new EmployeeUpdateRequest("Leon Kennedy", "Platform Lead");
        when(employeeRepository.findByIdAndDepartmentIdAndCompanyId(30L, 10L, 1L))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> employeeService.updateEmployee(1L, 10L, 30L, request))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Employee not found with id: 30");

        verifyNoInteractions(employeeMapper);
    }

    @Test
    void patchEmployee_patchesAndReturnsMappedResponse() {
        Employee employee = employeeWithId(30L, "Claire", "Engineer");
        EmployeePatchRequest request = new EmployeePatchRequest("Claire Redfield", null);
        EmployeeResponse expected = employeeResponse(30L, "Claire Redfield", "Engineer", 10L);

        when(employeeRepository.findByIdAndDepartmentIdAndCompanyId(30L, 10L, 1L))
                .thenReturn(Optional.of(employee));
        when(employeeMapper.toResponse(employee)).thenReturn(expected);

        EmployeeResponse result = employeeService.patchEmployee(1L, 10L, 30L, request);

        assertThat(result).isEqualTo(expected);
        InOrder order = inOrder(employeeMapper);
        order.verify(employeeMapper).patchEntity(employee, request);
        order.verify(employeeMapper).toResponse(employee);
    }

    @Test
    void patchEmployee_throwsResourceNotFoundWhenMissing() {
        EmployeePatchRequest request = new EmployeePatchRequest("Claire Redfield", null);
        when(employeeRepository.findByIdAndDepartmentIdAndCompanyId(30L, 10L, 1L))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> employeeService.patchEmployee(1L, 10L, 30L, request))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Employee not found with id: 30");

        verifyNoInteractions(employeeMapper);
    }

    @Test
    void deleteEmployee_detachesManagerRemovesFromDepartmentAndDeletesWhenEmployeeIsManager() {
        Department department = departmentWithId(10L);
        Employee manager = employeeWithId(30L, "Leon", "Lead");
        department.addEmployee(manager);
        department.assignManager(manager);

        when(employeeRepository.findByIdAndDepartmentIdAndCompanyId(30L, 10L, 1L))
                .thenReturn(Optional.of(manager));

        employeeService.deleteEmployee(1L, 10L, 30L);

        assertThat(department.getManager()).isNull();
        assertThat(department.getEmployees()).doesNotContain(manager);
        assertThat(manager.getDepartment()).isNull();
        verify(employeeRepository).delete(manager);
    }

    @Test
    void deleteEmployee_preservesOtherManagerWhenEmployeeIsNotManager() {
        Department department = departmentWithId(10L);
        Employee manager = employeeWithId(29L, "Leon", "Lead");
        Employee staff = employeeWithId(30L, "Ada", "SRE");
        department.addEmployee(manager);
        department.addEmployee(staff);
        department.assignManager(manager);

        when(employeeRepository.findByIdAndDepartmentIdAndCompanyId(30L, 10L, 1L))
                .thenReturn(Optional.of(staff));

        employeeService.deleteEmployee(1L, 10L, 30L);

        assertThat(department.getManager()).isSameAs(manager);
        assertThat(department.getEmployees()).containsExactly(manager);
        assertThat(staff.getDepartment()).isNull();
        verify(employeeRepository).delete(staff);
    }

    @Test
    void deleteEmployee_removesAndDeletesWhenDepartmentHasNoManager() {
        Department department = departmentWithId(10L);
        Employee staff = employeeWithId(30L, "Ada", "SRE");
        department.addEmployee(staff);

        when(employeeRepository.findByIdAndDepartmentIdAndCompanyId(30L, 10L, 1L))
                .thenReturn(Optional.of(staff));

        employeeService.deleteEmployee(1L, 10L, 30L);

        assertThat(department.getManager()).isNull();
        assertThat(department.getEmployees()).isEmpty();
        assertThat(staff.getDepartment()).isNull();
        verify(employeeRepository).delete(staff);
    }

    @Test
    void deleteEmployee_throwsResourceNotFoundWhenMissing() {
        when(employeeRepository.findByIdAndDepartmentIdAndCompanyId(30L, 10L, 1L))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> employeeService.deleteEmployee(1L, 10L, 30L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Employee not found with id: 30");

        verify(employeeRepository, never()).delete(any());
    }

    private static Department departmentWithId(Long id) {
        Department department = new Department();
        ReflectionTestUtils.setField(department, "id", id);
        return department;
    }

    private static Employee employeeWithId(Long id, String name, String role) {
        Employee employee = new Employee();
        ReflectionTestUtils.setField(employee, "id", id);
        employee.setName(name);
        employee.setRole(role);
        return employee;
    }

    private static EmployeeResponse employeeResponse(Long id, String name, String role, Long departmentId) {
        Instant now = Instant.parse("2026-01-01T00:00:00Z");
        return new EmployeeResponse(id, name, role, departmentId, 0L, now, now);
    }
}
