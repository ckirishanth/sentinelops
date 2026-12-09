package com.krishlabs.sentinelops.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "support_tickets", indexes = {
        @Index(name = "idx_support_tickets_order_number", columnList = "order_number"),
        @Index(name = "idx_support_tickets_approval_status", columnList = "approval_status")
})
@Getter
@Setter
@NoArgsConstructor
public class SupportTicket extends BaseEntity {

    @Column(name = "order_number", nullable = false, length = 32)
    private String orderNumber;

    @Column(name = "shipment_number", length = 32)
    private String shipmentNumber;

    @Column(name = "customer_message", nullable = false)
    private String customerMessage;

    @Column(nullable = false, length = 64)
    private String category;

    @Column(nullable = false, length = 16)
    private String severity;

    @Enumerated(EnumType.STRING)
    @Column(name = "approval_status", nullable = false, length = 32)
    private ApprovalStatus approvalStatus;

    @Column(name = "proposed_refund_amount", nullable = false, precision = 10, scale = 2)
    private BigDecimal proposedRefundAmount;

    @Column(name = "ai_summary", nullable = false)
    private String aiSummary;

    @Column(name = "policy_citation")
    private String policyCitation;

    @Column(name = "reviewed_by", length = 100)
    private String reviewedBy;

    @Column(name = "reviewed_at")
    private Instant reviewedAt;

    public enum ApprovalStatus {
        AUTO_APPROVED,
        PENDING_HUMAN_APPROVAL,
        APPROVED,
        REJECTED,
        CLOSED
    }

}
