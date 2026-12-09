package com.krishlabs.sentinelops.dto.company;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

public record CompanySearchCriteria(
        @Size(max = 100, message = "Company name filter cannot exceed 100 characters")
        String name,

        @Size(max = 100, message = "Industry filter cannot exceed 100 characters")
        String industry,

        @Size(max = 100, message = "Headquarters filter cannot exceed 100 characters")
        String headquarters,

        @Min(value = 1600, message = "Founded year must be greater than or equal to 1600")
        @Max(value = 2100, message = "Founded year cannot be in the distant future")
        Integer foundedAfter,

        @Min(value = 1600, message = "Founded year must be greater than or equal to 1600")
        @Max(value = 2100, message = "Founded year cannot be in the distant future")
        Integer foundedBefore
) {

    public CompanySearchCriteria {
        name = name != null ? name.strip() : null;
        industry = industry != null ? industry.strip() : null;
        headquarters = headquarters != null ? headquarters.strip() : null;
    }

    @AssertTrue(message = "'foundedAfter' must be less than or equal to 'foundedBefore'")
    public boolean isFoundedYearRangeValid() {
        if (foundedAfter == null || foundedBefore == null) {
            return true;
        }
        return foundedAfter <= foundedBefore;
    }

}