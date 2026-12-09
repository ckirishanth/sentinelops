package com.krishlabs.sentinelops.service;

import com.krishlabs.sentinelops.domain.Company;
import com.krishlabs.sentinelops.domain.Department;
import com.krishlabs.sentinelops.domain.Employee;
import com.krishlabs.sentinelops.dto.department.DepartmentCreateRequest;
import com.krishlabs.sentinelops.dto.department.DepartmentPatchRequest;
import com.krishlabs.sentinelops.dto.department.DepartmentResponse;
import com.krishlabs.sentinelops.dto.department.DepartmentUpdateRequest;
import com.krishlabs.sentinelops.dto.employee.EmployeeResponse;
import com.krishlabs.sentinelops.exception.ResourceNotFoundException;
import com.krishlabs.sentinelops.mapper.DepartmentMapper;
import com.krishlabs.sentinelops.mapper.EmployeeMapper;
import com.krishlabs.sentinelops.repository.CompanyRepository;
import com.krishlabs.sentinelops.repository.DepartmentRepository;
import com.krishlabs.sentinelops.repository.EmployeeRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;
import java.util.List;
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
class DepartmentServiceTest {

    @Mock
    private DepartmentRepository departmentRepository;

    @Mock
    private CompanyRepository companyRepository;

    @Mock
    private EmployeeRepository employeeRepository;

    @Mock
    private DepartmentMapper departmentMapper;

    @Mock
    private EmployeeMapper employeeMapper;

    @InjectMocks
    private DepartmentService departmentService;

    @Test
    void getDepartmentsByCompany_returnsMappedPageWhenCompanyExists() {
        Pageable pageable = PageRequest.of(0, 10);
        Department department = departmentWithId(10L, "Platform");
        DepartmentResponse expected = departmentResponse(10L, "Platform", 1L, null);

        when(companyRepository.existsById(1L)).thenReturn(true);
        when(departmentRepository.findByCompanyId(1L, pageable))
                .thenReturn(new PageImpl<>(List.of(department), pageable, 1));
        when(departmentMapper.toResponse(department)).thenReturn(expected);

        Page<DepartmentResponse> result = departmentService.getDepartmentsByCompany(1L, pageable);

        assertThat(result.getContent()).containsExactly(expected);
    }

    @Test
    void getDepartmentsByCompany_throwsResourceNotFoundWhenCompanyMissing() {
        Pageable pageable = PageRequest.of(0, 10);
        when(companyRepository.existsById(99L)).thenReturn(false);

        assertThatThrownBy(() -> departmentService.getDepartmentsByCompany(99L, pageable))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Company not found with id: 99");

        verifyNoInteractions(departmentRepository, departmentMapper);
    }

    @Test
    void getDepartment_returnsMappedResponseWhenFound() {
        Department department = departmentWithId(10L, "Platform");
        DepartmentResponse expected = departmentResponse(10L, "Platform", 1L, null);

        when(departmentRepository.findByIdAndCompanyId(10L, 1L)).thenReturn(Optional.of(department));
        when(departmentMapper.toResponse(department)).thenReturn(expected);

        DepartmentResponse result = departmentService.getDepartment(1L, 10L);

        assertThat(result).isEqualTo(expected);
    }

    @Test
    void getDepartment_throwsResourceNotFoundWhenMissing() {
        when(departmentRepository.findByIdAndCompanyId(10L, 1L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> departmentService.getDepartment(1L, 10L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Department not found with id: 10");

        verifyNoInteractions(departmentMapper);
    }

    @Test
    void getEmployees_returnsMappedPageWhenDepartmentExists() {
        Pageable pageable = PageRequest.of(0, 5);
        Employee employee = new Employee();
        ReflectionTestUtils.setField(employee, "id", 20L);
        EmployeeResponse expected = new EmployeeResponse(
                20L, "Ada", "SRE", 10L, 0L,
                Instant.parse("2026-01-01T00:00:00Z"),
                Instant.parse("2026-01-01T00:00:00Z")
        );

        when(departmentRepository.existsByIdAndCompanyId(10L, 1L)).thenReturn(true);
        when(employeeRepository.findByDepartmentId(10L, pageable))
                .thenReturn(new PageImpl<>(List.of(employee), pageable, 1));
        when(employeeMapper.toResponse(employee)).thenReturn(expected);

        Page<EmployeeResponse> result = departmentService.getEmployees(1L, 10L, pageable);

        assertThat(result.getContent()).containsExactly(expected);
    }

    @Test
    void getEmployees_throwsResourceNotFoundWhenDepartmentMissing() {
        Pageable pageable = PageRequest.of(0, 5);
        when(departmentRepository.existsByIdAndCompanyId(10L, 1L)).thenReturn(false);

        assertThatThrownBy(() -> departmentService.getEmployees(1L, 10L, pageable))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Department not found with id: 10");

        verifyNoInteractions(employeeRepository, employeeMapper);
    }

    @Test
    void createDepartment_mapsSavesAndReturnsResponse() {
        Company company = new Company();
        ReflectionTestUtils.setField(company, "id", 1L);
        DepartmentCreateRequest request = new DepartmentCreateRequest("Security", null);
        Department mapped = new Department();
        Department saved = departmentWithId(11L, "Security");
        DepartmentResponse expected = departmentResponse(11L, "Security", 1L, null);

        when(companyRepository.findById(1L)).thenReturn(Optional.of(company));
        when(departmentMapper.toEntity(request, company)).thenReturn(mapped);
        when(departmentRepository.save(mapped)).thenReturn(saved);
        when(departmentMapper.toResponse(saved)).thenReturn(expected);

        DepartmentResponse result = departmentService.createDepartment(1L, request);

        assertThat(result).isEqualTo(expected);
        InOrder order = inOrder(departmentMapper, departmentRepository);
        order.verify(departmentMapper).toEntity(request, company);
        order.verify(departmentRepository).save(mapped);
        order.verify(departmentMapper).toResponse(saved);
    }

    @Test
    void createDepartment_throwsResourceNotFoundWhenCompanyMissing() {
        DepartmentCreateRequest request = new DepartmentCreateRequest("Security", null);
        when(companyRepository.findById(77L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> departmentService.createDepartment(77L, request))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Company not found with id: 77");

        verifyNoInteractions(departmentMapper, departmentRepository);
    }

    @Test
    void updateDepartment_resolvesManagerInDepartmentAndUpdates() {
        Department department = departmentWithId(10L, "Old");
        Employee manager = employeeInDepartment(50L, department);
        DepartmentUpdateRequest request = new DepartmentUpdateRequest("New", 50L);
        DepartmentResponse expected = departmentResponse(10L, "New", 1L, 50L);

        when(departmentRepository.findByIdAndCompanyId(10L, 1L)).thenReturn(Optional.of(department));
        when(employeeRepository.findById(50L)).thenReturn(Optional.of(manager));
        when(departmentMapper.toResponse(department)).thenReturn(expected);

        DepartmentResponse result = departmentService.updateDepartment(1L, 10L, request);

        assertThat(result).isEqualTo(expected);
        verify(departmentMapper).updateEntity(department, request, manager);
    }

    @Test
    void updateDepartment_passesNullManagerWhenManagerIdIsNull() {
        Department department = departmentWithId(10L, "Old");
        DepartmentUpdateRequest request = new DepartmentUpdateRequest("New", null);
        DepartmentResponse expected = departmentResponse(10L, "New", 1L, null);

        when(departmentRepository.findByIdAndCompanyId(10L, 1L)).thenReturn(Optional.of(department));
        when(departmentMapper.toResponse(department)).thenReturn(expected);

        DepartmentResponse result = departmentService.updateDepartment(1L, 10L, request);

        assertThat(result).isEqualTo(expected);
        verifyNoInteractions(employeeRepository);
        verify(departmentMapper).updateEntity(department, request, null);
    }

    @Test
    void updateDepartment_throwsResourceNotFoundWhenDepartmentMissing() {
        DepartmentUpdateRequest request = new DepartmentUpdateRequest("New", 50L);
        when(departmentRepository.findByIdAndCompanyId(10L, 1L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> departmentService.updateDepartment(1L, 10L, request))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Department not found with id: 10");

        verifyNoInteractions(employeeRepository, departmentMapper);
    }

    @Test
    void updateDepartment_throwsIllegalArgumentWhenManagerNotFound() {
        Department department = departmentWithId(10L, "Old");
        DepartmentUpdateRequest request = new DepartmentUpdateRequest("New", 99L);

        when(departmentRepository.findByIdAndCompanyId(10L, 1L)).thenReturn(Optional.of(department));
        when(employeeRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> departmentService.updateDepartment(1L, 10L, request))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Manager with ID 99 does not belong to department 10");

        verifyNoInteractions(departmentMapper);
    }

    @Test
    void updateDepartment_throwsIllegalArgumentWhenManagerBelongsToDifferentDepartment() {
        Department department = departmentWithId(10L, "Old");
        Department otherDepartment = departmentWithId(20L, "Other");
        Employee foreignEmployee = employeeInDepartment(51L, otherDepartment);
        DepartmentUpdateRequest request = new DepartmentUpdateRequest("New", 51L);

        when(departmentRepository.findByIdAndCompanyId(10L, 1L)).thenReturn(Optional.of(department));
        when(employeeRepository.findById(51L)).thenReturn(Optional.of(foreignEmployee));

        assertThatThrownBy(() -> departmentService.updateDepartment(1L, 10L, request))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Manager with ID 51 does not belong to department 10");

        verifyNoInteractions(departmentMapper);
    }

    @Test
    void patchDepartment_resolvesNewManagerWhenManagerIdProvided() {
        Department department = departmentWithId(10L, "Core");
        Employee newManager = employeeInDepartment(52L, department);
        DepartmentPatchRequest request = new DepartmentPatchRequest("Core Platform", 52L);
        DepartmentResponse expected = departmentResponse(10L, "Core Platform", 1L, 52L);

        when(departmentRepository.findByIdAndCompanyId(10L, 1L)).thenReturn(Optional.of(department));
        when(employeeRepository.findById(52L)).thenReturn(Optional.of(newManager));
        when(departmentMapper.toResponse(department)).thenReturn(expected);

        DepartmentResponse result = departmentService.patchDepartment(1L, 10L, request);

        assertThat(result).isEqualTo(expected);
        verify(departmentMapper).patchEntity(department, request, newManager);
    }

    @Test
    void patchDepartment_keepsExistingManagerWhenManagerIdIsNull() {
        Department department = departmentWithId(10L, "Core");
        Employee existingManager = employeeInDepartment(50L, department);
        department.assignManager(existingManager);
        DepartmentPatchRequest request = new DepartmentPatchRequest("Core Platform", null);
        DepartmentResponse expected = departmentResponse(10L, "Core Platform", 1L, 50L);

        when(departmentRepository.findByIdAndCompanyId(10L, 1L)).thenReturn(Optional.of(department));
        when(departmentMapper.toResponse(department)).thenReturn(expected);

        DepartmentResponse result = departmentService.patchDepartment(1L, 10L, request);

        assertThat(result).isEqualTo(expected);
        verifyNoInteractions(employeeRepository);
        verify(departmentMapper).patchEntity(department, request, existingManager);
    }

    @Test
    void patchDepartment_throwsResourceNotFoundWhenDepartmentMissing() {
        DepartmentPatchRequest request = new DepartmentPatchRequest("Core", null);
        when(departmentRepository.findByIdAndCompanyId(10L, 1L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> departmentService.patchDepartment(1L, 10L, request))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Department not found with id: 10");

        verifyNoInteractions(employeeRepository, departmentMapper);
    }

    @Test
    void deleteDepartment_unassignsManagerAndDeletesDepartment() {
        Department department = departmentWithId(10L, "Platform");
        Employee manager = employeeInDepartment(50L, department);
        department.assignManager(manager);

        when(departmentRepository.findByIdAndCompanyId(10L, 1L)).thenReturn(Optional.of(department));

        departmentService.deleteDepartment(1L, 10L);

        assertThat(department.getManager()).isNull();
        verify(departmentRepository).delete(department);
    }

    @Test
    void deleteDepartment_throwsResourceNotFoundWhenMissing() {
        when(departmentRepository.findByIdAndCompanyId(10L, 1L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> departmentService.deleteDepartment(1L, 10L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Department not found with id: 10");

        verify(departmentRepository, never()).delete(any());
    }

    private static Department departmentWithId(Long id, String name) {
        Department department = new Department();
        ReflectionTestUtils.setField(department, "id", id);
        department.setName(name);
        return department;
    }

    private static Employee employeeInDepartment(Long id, Department department) {
        Employee employee = new Employee();
        ReflectionTestUtils.setField(employee, "id", id);
        department.addEmployee(employee);
        return employee;
    }

    private static DepartmentResponse departmentResponse(Long id, String name, Long companyId, Long managerId) {
        Instant now = Instant.parse("2026-01-01T00:00:00Z");
        return new DepartmentResponse(id, name, companyId, managerId, 0L, now, now);
    }
}
