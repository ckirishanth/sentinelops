package com.krishlabs.sentinelops.dto.ai;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record TriageRequest(
        @NotBlank(message = "Message must not be blank")
        @Size(max = 2000, message = "Question must not exceed 2000 character")
        String message) {
}
