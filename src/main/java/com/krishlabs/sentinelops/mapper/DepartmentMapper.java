package com.krishlabs.sentinelops.mapper;

import com.krishlabs.sentinelops.domain.Company;
import com.krishlabs.sentinelops.domain.Department;
import com.krishlabs.sentinelops.domain.Employee;
import com.krishlabs.sentinelops.dto.department.DepartmentCreateRequest;
import com.krishlabs.sentinelops.dto.department.DepartmentPatchRequest;
import com.krishlabs.sentinelops.dto.department.DepartmentResponse;
import com.krishlabs.sentinelops.dto.department.DepartmentUpdateRequest;
import org.springframework.stereotype.Component;

@Component
public class DepartmentMapper {

    public Department toEntity(
            DepartmentCreateRequest request,
            Company company
    ) {
        Department department = new Department();
        department.setName(request.name().strip());
        company.addDepartment(department);
        return department;
    }

    public void updateEntity(
            Department department,
            DepartmentUpdateRequest request,
            Employee manager
    ) {
        department.setName(request.name().strip());
        department.assignManager(manager);
    }

    public void patchEntity(
            Department department,
            DepartmentPatchRequest request,
            Employee manager
    ) {
        if (request.name() != null) {
            department.setName(request.name().strip());
        }

        if (request.managerId() != null) {
            department.assignManager(manager);
        }
    }

    public DepartmentResponse toResponse(
            Department department
    ) {
        return new DepartmentResponse(
                department.getId(),
                department.getName(),
                department.getCompany().getId(),
                department.getManager() != null
                        ? department.getManager().getId()
                        : null,
                department.getVersion(),
                department.getCreatedAt(),
                department.getUpdatedAt());
    }

}