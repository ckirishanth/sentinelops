package com.krishlabs.sentinelops.dto.department;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record DepartmentPatchRequest(
        @Pattern(regexp = ".*\\S.*", message = "Name must not be blank")
        @Size(min = 2, max = 255)
        String name,

        @Positive(message = "Manager ID must be a positive number")
        Long managerId
) {
        public DepartmentPatchRequest {
                name = name != null ? name.strip() : null;
        }
}
