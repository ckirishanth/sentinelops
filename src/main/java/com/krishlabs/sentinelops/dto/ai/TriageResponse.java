package com.krishlabs.sentinelops.dto.ai;

import com.krishlabs.sentinelops.domain.SupportTicket;

public record TriageResponse(
        Long ticketId,
        SupportTicket.ApprovalStatus approvalStatus,
        boolean requiresHumanApproval,
        TriageAnalysis analysis
) {
    public static TriageResponse of(SupportTicket ticket, TriageAnalysis analysis) {
        if (ticket == null) {
            return new TriageResponse(null, null, false, analysis);
        }
        return new TriageResponse(
                ticket.getId(),
                ticket.getApprovalStatus(),
                ticket.getApprovalStatus() == SupportTicket.ApprovalStatus.PENDING_HUMAN_APPROVAL,
                analysis
        );
    }
}