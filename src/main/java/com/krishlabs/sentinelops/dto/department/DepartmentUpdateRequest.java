package com.krishlabs.sentinelops.dto.department;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record DepartmentUpdateRequest(

        @NotBlank(message = "Name is required")
        @Size(max = 255, message = "Name must not exceed 255 characters")
        String name,

        @Positive(message = "Manager ID must be a positive number")
        Long managerId
) {

        public DepartmentUpdateRequest {
                name = name != null ? name.strip() : null;
        }
}
