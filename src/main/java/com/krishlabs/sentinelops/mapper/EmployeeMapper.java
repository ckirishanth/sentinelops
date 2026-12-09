package com.krishlabs.sentinelops.mapper;

import com.krishlabs.sentinelops.domain.Department;
import com.krishlabs.sentinelops.domain.Employee;
import com.krishlabs.sentinelops.dto.employee.EmployeeCreateRequest;
import com.krishlabs.sentinelops.dto.employee.EmployeePatchRequest;
import com.krishlabs.sentinelops.dto.employee.EmployeeResponse;
import com.krishlabs.sentinelops.dto.employee.EmployeeUpdateRequest;
import org.springframework.stereotype.Component;

@Component
public class EmployeeMapper {

    public Employee toEntity(
            EmployeeCreateRequest request,
            Department department
    ) {
        Employee employee = new Employee();

        employee.setName(request.name().strip());
        employee.setRole(request.role().strip());
        department.addEmployee(employee);

        return employee;
    }

    public void updateEntity(
            Employee employee,
            EmployeeUpdateRequest request
    ) {
        employee.setName(request.name().strip());
        employee.setRole(request.role().strip());
    }

    public void patchEntity(
            Employee employee,
            EmployeePatchRequest request
    ) {
        if (request.name() != null) {
            employee.setName(request.name().strip());
        }

        if (request.role() != null) {
            employee.setRole(request.role().strip());
        }
    }

    public EmployeeResponse toResponse(
            Employee employee
    ) {
        return new EmployeeResponse(
                employee.getId(),
                employee.getName(),
                employee.getRole(),
                employee.getDepartment().getId(),
                employee.getVersion(),
                employee.getCreatedAt(),
                employee.getUpdatedAt()
        );
    }
}
