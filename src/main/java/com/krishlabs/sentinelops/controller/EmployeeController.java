package com.krishlabs.sentinelops.controller;

import com.krishlabs.sentinelops.dto.employee.EmployeeCreateRequest;
import com.krishlabs.sentinelops.dto.employee.EmployeePatchRequest;
import com.krishlabs.sentinelops.dto.employee.EmployeeResponse;
import com.krishlabs.sentinelops.dto.employee.EmployeeUpdateRequest;
import com.krishlabs.sentinelops.service.EmployeeService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;

@Validated
@RestController
@RequestMapping(path = "/api/{version}/companies/{companyId}/departments/{departmentId}/employees", version = "1.0")
@RequiredArgsConstructor
public class EmployeeController {

    private final EmployeeService employeeService;

    @GetMapping("/{employeeId}")
    public EmployeeResponse getEmployee(@PathVariable @Positive Long companyId,
                                        @PathVariable @Positive Long departmentId,
                                        @PathVariable @Positive Long employeeId) {
        return employeeService.getEmployee(companyId, departmentId, employeeId);
    }

    @PostMapping
    public ResponseEntity<EmployeeResponse> createEmployee(
            @PathVariable @Positive Long companyId,
            @PathVariable @Positive Long departmentId,
            @Valid @RequestBody EmployeeCreateRequest request) {
        EmployeeResponse employee = employeeService.createEmployee(companyId, departmentId, request);
        URI location = ServletUriComponentsBuilder
                .fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(employee.id())
                .toUri();
        return ResponseEntity.created(location).body(employee);
    }

    @PutMapping("/{employeeId}")
    public EmployeeResponse updateEmployee(@PathVariable @Positive Long companyId,
                                           @PathVariable @Positive Long departmentId,
                                           @PathVariable @Positive Long employeeId,
                                           @Valid @RequestBody EmployeeUpdateRequest request) {
        return employeeService.updateEmployee(companyId, departmentId, employeeId, request);
    }


    @PatchMapping("/{employeeId}")
    public EmployeeResponse patchEmployee(
            @PathVariable @Positive Long companyId,
            @PathVariable @Positive Long departmentId,
            @PathVariable @Positive Long employeeId,
            @Valid @RequestBody EmployeePatchRequest request) {
        return employeeService.patchEmployee(companyId, departmentId, employeeId, request);
    }

    @DeleteMapping("/{employeeId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteEmployee(@PathVariable @Positive Long companyId,
                               @PathVariable @Positive Long departmentId,
                               @PathVariable @Positive Long employeeId) {
        employeeService.deleteEmployee(companyId, departmentId, employeeId);
    }

}
