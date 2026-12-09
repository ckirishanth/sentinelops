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
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class EmployeeService {
    private final EmployeeRepository employeeRepository;
    private final DepartmentRepository departmentRepository;
    private final EmployeeMapper employeeMapper;

    public EmployeeResponse getEmployee(Long companyId, Long departmentId, Long employeeId) {

        return employeeRepository.findByIdAndDepartmentIdAndCompanyId(employeeId, departmentId, companyId)
                .map(employeeMapper::toResponse)
                .orElseThrow(() -> new ResourceNotFoundException("Employee", employeeId));
    }

    @Transactional
    public EmployeeResponse createEmployee(Long companyId, Long departmentId, EmployeeCreateRequest request) {
        Department department = departmentRepository.findByIdAndCompanyId(departmentId,companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Department", departmentId));

        Employee employee = employeeMapper.toEntity(request, department);
        Employee saved = employeeRepository.save(employee);
        return employeeMapper.toResponse(saved);
    }

    @Transactional
    public EmployeeResponse updateEmployee(
            Long companyId,
            Long departmentId,
            Long employeeId,
            EmployeeUpdateRequest request) {
        Employee employee = employeeRepository.findByIdAndDepartmentIdAndCompanyId(employeeId, departmentId, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Employee", employeeId));

        employeeMapper.updateEntity(employee, request);
        return employeeMapper.toResponse(employee);
    }

    @Transactional
    public void deleteEmployee(
            Long companyId,
            Long departmentId,
            Long employeeId) {
        Employee employee = employeeRepository.findByIdAndDepartmentIdAndCompanyId(employeeId, departmentId, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Employee", employeeId));

        // If this employee is currently set as department manager, detach first
        Department department = employee.getDepartment();
        if (department.getManager() != null && department.getManager().equals(employee)) {
            department.assignManager(null);
        }

        department.removeEmployee(employee);
        employeeRepository.delete(employee);
    }

    @Transactional
    public EmployeeResponse patchEmployee(
            Long companyId,
            Long departmentId,
            Long employeeId,
            EmployeePatchRequest request) {
        Employee employee = employeeRepository.findByIdAndDepartmentIdAndCompanyId(employeeId, departmentId, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Employee", employeeId));

        employeeMapper.patchEntity(employee, request);

        return employeeMapper.toResponse(employee);
    }
}
