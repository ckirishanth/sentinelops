package com.krishlabs.sentinelops.dto.ticket;

import com.krishlabs.sentinelops.domain.SupportTicket;

import java.math.BigDecimal;
import java.time.Instant;

public record SupportTicketResponse(
        Long id,
        Long version,
        String orderNumber,
        String shipmentNumber,
        String customerMessage,
        String category,
        String severity,
        SupportTicket.ApprovalStatus approvalStatus,
        BigDecimal proposedRefundAmount,
        String aiSummary,
        String policyCitation,
        String reviewedBy,
        Instant reviewedAt,
        Instant createdAt,
        Instant updatedAt
) {
    public static SupportTicketResponse from(SupportTicket ticket) {
        return new SupportTicketResponse(
                ticket.getId(),
                ticket.getVersion(),
                ticket.getOrderNumber(),
                ticket.getShipmentNumber(),
                ticket.getCustomerMessage(),
                ticket.getCategory(),
                ticket.getSeverity(),
                ticket.getApprovalStatus(),
                ticket.getProposedRefundAmount(),
                ticket.getAiSummary(),
                ticket.getPolicyCitation(),
                ticket.getReviewedBy(),
                ticket.getReviewedAt(),
                ticket.getCreatedAt(),
                ticket.getUpdatedAt()
        );
    }
}
