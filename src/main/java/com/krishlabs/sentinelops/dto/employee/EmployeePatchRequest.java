package com.krishlabs.sentinelops.dto.employee;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record EmployeePatchRequest(
        @Pattern(regexp = ".*\\S.*", message = "Name must not be blank")
        @Size(min = 2, max = 255)
        String name,

        @Pattern(regexp = ".*\\S.*", message = "Role must not be blank")
        @Size(min = 2, max = 255)
        String role
) {
        public EmployeePatchRequest {
                name = name != null ? name.strip() : null;
                role = role != null ? role.strip() : null;
        }
}
