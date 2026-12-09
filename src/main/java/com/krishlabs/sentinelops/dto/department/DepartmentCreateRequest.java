package com.krishlabs.sentinelops.dto.department;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record DepartmentCreateRequest (

        @NotBlank(message = "Name is required")
        @Size(max = 255, message = "Name must not exceed 255 characters")
        String name,

        @Positive(message = "Manager ID must be a positive number")
        Long managerId
) {
}
