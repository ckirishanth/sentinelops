package com.krishlabs.sentinelops.controller;

import com.krishlabs.sentinelops.dto.ticket.SupportTicketResponse;
import com.krishlabs.sentinelops.dto.ticket.TicketDecisionRequest;
import com.krishlabs.sentinelops.service.SupportTicketService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

@Validated
@RestController
@RequestMapping(path = "/api/{version}/tickets", version = "1.0")
@RequiredArgsConstructor
public class SupportTicketController {

    private final SupportTicketService supportTicketService;

    @PreAuthorize("hasAuthority('ai:admin')")
    @PostMapping("/{id}/decision")
    public SupportTicketResponse decide(
            @PathVariable @Positive Long id,
            @Valid @RequestBody TicketDecisionRequest request,
            Authentication authentication) {
        return supportTicketService.decide(id, request.decision(), authentication.getName());
    }
}
