package com.krishlabs.sentinelops.dto.department;

import java.time.Instant;

public record DepartmentResponse(
        Long id,
        String name,
        Long companyId,
        Long managerId,
        Long version,
        Instant createdAt,
        Instant updatedAt
) {
    
}