package com.krishlabs.sentinelops.dto.company;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CompanyPatchRequest(
        @Pattern(regexp = ".*\\S.*", message = "Name must not be blank")
        @Size(min = 2, max = 255)
        String name,

        @Pattern(regexp = ".*\\S.*", message = "Industry must not be blank")
        @Size(min = 2, max = 255)
        String industry,

        @Pattern(regexp = ".*\\S.*", message = "Headquarters must not be blank")
        @Size(min = 2, max = 255)
        String headquarters,

        @Min(1600)
        @Max(2100)
        Integer foundedYear,

        @Pattern(regexp = ".*\\S.*", message = "CEO must not be blank")
        @Size(min = 2, max = 255)
        String ceo
) {

        public CompanyPatchRequest {
                name = name != null ? name.strip() : null;
                industry = industry != null ? industry.strip() : null;
                headquarters = headquarters != null ? headquarters.strip() : null;
                ceo = ceo != null ? ceo.strip() : null;
        }
}
