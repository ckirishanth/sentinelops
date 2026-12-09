package com.krishlabs.sentinelops.dto.company;

import jakarta.validation.constraints.*;

public record CompanyCreateRequest(
        @NotBlank(message = "Name is required")
        @Size(max = 255, message = "Name must not exceed 255 characters")
        String name,

        @NotBlank(message = "Industry is required")
        @Size(max = 255, message = "Industry must not exceed 255 characters")
        String industry,

        @NotBlank(message = "Headquarters is required")
        @Size(max = 255, message = "Headquarters must not exceed 255 characters")
        String headquarters,

        @NotNull(message = "Founded year is required")
        @Min(value = 1600, message = "Founded year must be reasonable")
        @Max(value = 2100, message = "Founded year cannot be in the distant future")
        Integer foundedYear,

        @NotBlank(message = "CEO is required")
        @Size(max = 255, message = "CEO must not exceed 255 characters")
        String ceo
) {

        public CompanyCreateRequest {
                name = name != null ? name.strip() : null;
                industry = industry != null ? industry.strip() : null;
                headquarters = headquarters != null ? headquarters.strip() : null;
                ceo = ceo != null ? ceo.strip() : null;
        }

}
