package com.krishlabs.sentinelops.service;

import com.krishlabs.sentinelops.domain.Order;
import com.krishlabs.sentinelops.domain.SupportTicket;
import com.krishlabs.sentinelops.dto.ai.TriageAnalysis;
import com.krishlabs.sentinelops.dto.ticket.SupportTicketResponse;
import com.krishlabs.sentinelops.dto.ticket.TicketDecisionRequest;
import com.krishlabs.sentinelops.exception.InvalidRefundAmountException;
import com.krishlabs.sentinelops.exception.InvalidTicketStateException;
import com.krishlabs.sentinelops.exception.ResourceNotFoundException;
import com.krishlabs.sentinelops.repository.OrderRepository;
import com.krishlabs.sentinelops.repository.SupportTicketRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

@Slf4j
@Service
public class SupportTicketService {
    public static final BigDecimal AUTO_APPROVAL_LIMIT = new BigDecimal("100.00");
    private static final Set<String> FINANCIAL_CATEGORIES = Set.of("REFUND_REQUEST", "DUPLICATE_CHARGE");

    private final OrderRepository orderRepository;
    private final SupportTicketRepository supportTicketRepository;
    private final TransactionTemplate requiresNewWriteTx;
    private final TransactionTemplate requiresNewReadTx;

    public SupportTicketService(
            OrderRepository orderRepository,
            SupportTicketRepository supportTicketRepository,
            PlatformTransactionManager transactionManager) {
        this.orderRepository = orderRepository;
        this.supportTicketRepository = supportTicketRepository;

        this.requiresNewWriteTx = new TransactionTemplate(transactionManager);
        this.requiresNewWriteTx.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);

        this.requiresNewReadTx = new TransactionTemplate(transactionManager);
        this.requiresNewReadTx.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        this.requiresNewReadTx.setReadOnly(true);
    }

    public Optional<SupportTicket> createOrGet(String customerMessage, TriageAnalysis analysis) {
        Objects.requireNonNull(analysis, "TriageAnalysis must not be null");

        BigDecimal requestedAmount = analysis.requestedAmountEur() != null
                ? analysis.requestedAmountEur()
                : BigDecimal.ZERO;

        if (requestedAmount.compareTo(BigDecimal.ZERO) < 0) {
            throw new InvalidRefundAmountException("Requested refund amount must not be negative");
        }

        if (analysis.orderNumber() == null) {
            return Optional.empty();
        }

        String orderNumber = analysis.orderNumber().toUpperCase();
        String shipment = analysis.shipmentNumber() != null ? analysis.shipmentNumber().toUpperCase() : null;
        String scope = shipment != null ? shipment : "ORDER_LEVEL";

        Optional<Order> orderOpt = requiresNewReadTx.execute(_ -> orderRepository.findByOrderNumber(orderNumber));
        if (orderOpt.isEmpty()) {
            return Optional.empty();
        }

        Order order = orderOpt.get();
        if (requestedAmount.compareTo(order.getTotalAmount()) > 0) {
            throw new InvalidRefundAmountException(
                    "Requested refund amount " + requestedAmount + " exceeds order total " + order.getTotalAmount());
        }

        if (analysis.isFinancialClaim()) {
            Optional<SupportTicket> existing = findActiveFinancialClaimInFreshTx(orderNumber, scope);
            if (existing.isPresent()) {
                return existing;
            }
        }

        SupportTicket ticket = buildTicket(order, shipment, customerMessage, analysis, requestedAmount);

        try {
            return Optional.ofNullable(requiresNewWriteTx.execute(_ -> supportTicketRepository.saveAndFlush(ticket)));
        } catch (DataIntegrityViolationException ex) {
            if (!analysis.isFinancialClaim()) {
                throw ex;
            }
            log.warn("Duplicate financial claim constraint hit for orderNumber={}, scope={}; resolving active ticket",
                    orderNumber, scope);
            return findActiveFinancialClaimInFreshTx(orderNumber, scope)
                    .or(() -> {throw ex;});
        }
    }

    @PreAuthorize("hasAuthority('ai:admin')")
    @Transactional
    public SupportTicketResponse decide(
            Long ticketId,
            TicketDecisionRequest.TicketDecision decision,
            String reviewer) {
        Objects.requireNonNull(decision, "Decision must not be null");
        if (reviewer == null || reviewer.isBlank()) {
            throw new IllegalArgumentException("Reviewer must not be blank");
        }

        SupportTicket ticket = supportTicketRepository.findById(ticketId)
                .orElseThrow(() -> new ResourceNotFoundException("SupportTicket", ticketId));

        if (ticket.getApprovalStatus() != SupportTicket.ApprovalStatus.PENDING_HUMAN_APPROVAL) {
            throw new InvalidTicketStateException(
                    "SupportTicket " + ticketId + " cannot be decided in status " + ticket.getApprovalStatus());
        }

        SupportTicket.ApprovalStatus targetStatus = switch (decision) {
            case APPROVE -> SupportTicket.ApprovalStatus.APPROVED;
            case REJECT -> SupportTicket.ApprovalStatus.REJECTED;
        };

        ticket.setApprovalStatus(targetStatus);
        ticket.setReviewedBy(reviewer.trim());
        ticket.setReviewedAt(Instant.now());

        SupportTicket saved = supportTicketRepository.saveAndFlush(ticket);
        log.info("SupportTicket decided: ticketId={}, orderNumber={}, status={}, reviewedBy={}",
                saved.getId(), saved.getOrderNumber(), saved.getApprovalStatus(), saved.getReviewedBy());
        return SupportTicketResponse.from(saved);
    }

    private SupportTicket buildTicket(
            Order order,
            String shipment,
            String customerMessage,
            TriageAnalysis analysis,
            BigDecimal requestedAmount) {
        BigDecimal resolvedAmount = requestedAmount.compareTo(BigDecimal.ZERO) > 0
                ? requestedAmount
                : (analysis.isFinancialClaim() ? order.getTotalAmount() : BigDecimal.ZERO);

        boolean requiresHuman = resolvedAmount.compareTo(AUTO_APPROVAL_LIMIT) > 0
                || analysis.severity() == TriageAnalysis.Severity.CRITICAL;

        SupportTicket ticket = new SupportTicket();
        ticket.setOrderNumber(order.getOrderNumber());
        ticket.setShipmentNumber(shipment);
        ticket.setCustomerMessage(customerMessage);
        ticket.setCategory(analysis.category().name());
        ticket.setSeverity(analysis.severity().name());
        ticket.setProposedRefundAmount(resolvedAmount);
        ticket.setApprovalStatus(requiresHuman
                ? SupportTicket.ApprovalStatus.PENDING_HUMAN_APPROVAL
                : SupportTicket.ApprovalStatus.AUTO_APPROVED);
        ticket.setAiSummary(analysis.summary());
        return ticket;
    }

    private Optional<SupportTicket> findActiveFinancialClaimInFreshTx(String orderNumber, String scope) {
        return requiresNewReadTx.execute(_ ->
                supportTicketRepository.findExistingFinancialClaim(
                        orderNumber, scope, FINANCIAL_CATEGORIES, SupportTicket.ApprovalStatus.REJECTED));
    }
}
