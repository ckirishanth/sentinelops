package com.krishlabs.sentinelops.dto.company;

import java.time.Instant;

public record CompanyResponse(
        Long id,
        String name,
        String industry,
        String headquarters,
        Integer foundedYear,
        String ceo,
        Long version,
        Instant createdAt,
        Instant updatedAt
) {

}