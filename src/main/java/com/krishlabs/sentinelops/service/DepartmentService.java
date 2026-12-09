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
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class DepartmentService {
    private final DepartmentRepository departmentRepository;
    private final CompanyRepository companyRepository;
    private final EmployeeRepository employeeRepository;
    private final DepartmentMapper departmentMapper;
    private final EmployeeMapper employeeMapper;

    public Page<DepartmentResponse> getDepartmentsByCompany(Long companyId, Pageable pageable) {
        if (!companyRepository.existsById(companyId)) {
            throw new ResourceNotFoundException("Company", companyId);
        }
        return departmentRepository.findByCompanyId(companyId, pageable)
                .map(departmentMapper::toResponse);
    }

    public DepartmentResponse getDepartment(Long companyId, Long departmentId) {
        return departmentRepository
                .findByIdAndCompanyId(departmentId, companyId)
                .map(departmentMapper::toResponse)
                .orElseThrow(() -> new ResourceNotFoundException("Department", departmentId));
    }

    public Page<EmployeeResponse> getEmployees(Long companyId, Long departmentId, Pageable pageable) {
        if (!departmentRepository.existsByIdAndCompanyId(departmentId, companyId)) {
            throw new ResourceNotFoundException("Department", departmentId);
        }

        return employeeRepository.findByDepartmentId(departmentId, pageable)
                .map(employeeMapper::toResponse);

    }

    @Transactional
    public DepartmentResponse createDepartment(Long companyId, DepartmentCreateRequest request) {
        Company company = companyRepository.findById(companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Company", companyId));

        Department department = departmentMapper.toEntity(request, company);
        Department saved = departmentRepository.save(department);
        return departmentMapper.toResponse(saved);
    }

    @Transactional
    public DepartmentResponse updateDepartment(
            Long companyId,
            Long departmentId,
            DepartmentUpdateRequest request
    ) {
        Department department = departmentRepository
                .findByIdAndCompanyId(departmentId, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Department", departmentId));

        Employee manager = resolveManager(departmentId, request.managerId());
        departmentMapper.updateEntity(department, request, manager);

        return departmentMapper.toResponse(department);
    }

    @Transactional
    public DepartmentResponse patchDepartment(
            Long companyId,
            Long departmentId,
            DepartmentPatchRequest request
    ) {
        Department department = departmentRepository.findByIdAndCompanyId(departmentId, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Department", departmentId));

        Employee manager = request.managerId() != null
                ? resolveManager(departmentId, request.managerId())
                : department.getManager();

        departmentMapper.patchEntity(department, request, manager);

        return departmentMapper.toResponse(department);
    }

    @Transactional
    public void deleteDepartment(
            Long companyId,
            Long departmentId
    ) {
        Department department = departmentRepository
                .findByIdAndCompanyId(departmentId, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Department", departmentId));

        department.assignManager(null);
        departmentRepository.delete(department);
    }

    private Employee resolveManager(Long departmentId, Long managerId) {
        if (managerId == null) {
            return null;
        }
        return employeeRepository.findById(managerId)
                .filter(emp -> emp.getDepartment().getId().equals(departmentId))
                .orElseThrow(() -> new IllegalArgumentException(
                        "Manager with ID " + managerId + " does not belong to department " + departmentId));
    }

}
