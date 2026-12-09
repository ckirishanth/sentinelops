package com.krishlabs.sentinelops.dto.ticket;

import jakarta.validation.constraints.NotNull;

public record TicketDecisionRequest(
        @NotNull(message = "Decision must not be null")
        TicketDecision decision
) {
    public enum TicketDecision {
        APPROVE,
        REJECT
    }
}
