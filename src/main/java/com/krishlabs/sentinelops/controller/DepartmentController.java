package com.krishlabs.sentinelops.controller;

import com.krishlabs.sentinelops.dto.department.DepartmentCreateRequest;
import com.krishlabs.sentinelops.dto.department.DepartmentPatchRequest;
import com.krishlabs.sentinelops.dto.department.DepartmentResponse;
import com.krishlabs.sentinelops.dto.department.DepartmentUpdateRequest;
import com.krishlabs.sentinelops.dto.employee.EmployeeResponse;
import com.krishlabs.sentinelops.service.DepartmentService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;

@Validated
@RestController
@RequestMapping(path = "/api/{version}/companies/{companyId}/departments", version = "1.0")
@RequiredArgsConstructor
public class DepartmentController {

    private final DepartmentService departmentService;

    @GetMapping("/{departmentId}")
    public DepartmentResponse getDepartment(@PathVariable @Positive Long companyId,
                                            @PathVariable @Positive Long departmentId) {
        return departmentService.getDepartment(companyId, departmentId);
    }

    @PostMapping
    public ResponseEntity<DepartmentResponse> createDepartment(@PathVariable @Positive Long companyId,
                                                              @Valid @RequestBody DepartmentCreateRequest request) {
        DepartmentResponse department = departmentService.createDepartment(companyId, request);
        URI location = ServletUriComponentsBuilder
                .fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(department.id())
                .toUri();
        return ResponseEntity.created(location).body(department);
    }

    @PutMapping("/{departmentId}")
    public DepartmentResponse updateDepartment(
            @PathVariable @Positive Long companyId,
            @PathVariable @Positive Long departmentId,
            @Valid @RequestBody DepartmentUpdateRequest request) {
        return departmentService.updateDepartment(
                companyId,
                departmentId,
                request);
    }

    @PatchMapping("/{departmentId}")
    public DepartmentResponse patchDepartment(
            @PathVariable @Positive Long companyId,
            @PathVariable @Positive Long departmentId,
            @Valid @RequestBody DepartmentPatchRequest request) {
        return departmentService.patchDepartment(
                companyId,
                departmentId,
                request);
    }

    @DeleteMapping("/{departmentId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteDepartment(@PathVariable @Positive Long companyId,
                                 @PathVariable @Positive Long departmentId) {
        departmentService.deleteDepartment(companyId, departmentId);
    }


    @GetMapping("/{departmentId}/employees")
    public Page<EmployeeResponse> getEmployees(@PathVariable @Positive Long companyId,
                                               @PathVariable @Positive Long departmentId,
                                               @PageableDefault(size = 20, sort = "name") Pageable pageable) {
        return departmentService.getEmployees(companyId, departmentId, pageable);
    }
}
