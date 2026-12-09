package com.krishlabs.sentinelops.dto.employee;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record EmployeeUpdateRequest(

        @NotBlank(message = "Name is required")
        @Size(max = 255, message = "Name must not exceed 255 characters")
        String name,

        @NotBlank(message = "Role is required")
        @Size(max = 255, message = "Role must not exceed 255 characters")
        String role
) {
}
