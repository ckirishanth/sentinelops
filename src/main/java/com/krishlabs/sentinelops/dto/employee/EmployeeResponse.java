package com.krishlabs.sentinelops.dto.employee;

import java.time.Instant;

public record EmployeeResponse(
        Long id,
        String name,
        String role,
        Long departmentId,
        Long version,
        Instant createdAt,
        Instant updatedAt
) {

}
