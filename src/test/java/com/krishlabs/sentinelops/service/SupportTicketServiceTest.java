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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.TransactionStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SupportTicketServiceTest {

    @Mock
    private OrderRepository orderRepository;

    @Mock
    private SupportTicketRepository supportTicketRepository;

    @Mock
    private PlatformTransactionManager transactionManager;

    private SupportTicketService supportTicketService;

    @BeforeEach
    void setUp() {
        lenient().when(transactionManager.getTransaction(any()))
                .thenAnswer(invocation -> mock(TransactionStatus.class));
        supportTicketService = new SupportTicketService(
                orderRepository,
                supportTicketRepository,
                transactionManager
        );
    }

    @Test
    void createOrGet_autoApprovesAtThresholdWhenNotCritical() {
        Order order = createOrder("ORD-1001", new BigDecimal("100.00"));
        when(orderRepository.findByOrderNumber("ORD-1001")).thenReturn(Optional.of(order));
        when(supportTicketRepository.findExistingFinancialClaim(eq("ORD-1001"), eq("ORDER_LEVEL"), anyCollection(), eq(SupportTicket.ApprovalStatus.REJECTED)))
                .thenReturn(Optional.empty());
        when(supportTicketRepository.saveAndFlush(any(SupportTicket.class)))
                .thenAnswer(invocation -> withId(invocation.getArgument(0), 10L));

        TriageAnalysis analysis = new TriageAnalysis(
                "ord-1001", null,
                TriageAnalysis.Category.REFUND_REQUEST,
                TriageAnalysis.Severity.HIGH,
                new BigDecimal("100.00"),
                "Refund up to auto-approval limit",
                List.of("Issue refund")
        );

        Optional<SupportTicket> result = supportTicketService.createOrGet("Please refund 100 EUR", analysis);

        assertThat(result).isPresent();
        SupportTicket ticket = result.get();
        assertThat(ticket.getApprovalStatus()).isEqualTo(SupportTicket.ApprovalStatus.AUTO_APPROVED);
        assertThat(ticket.getProposedRefundAmount()).isEqualByComparingTo("100.00");
        assertThat(ticket.getOrderNumber()).isEqualTo("ORD-1001");
    }

    @Test
    void createOrGet_routesToHumanApprovalWhenAmountExceedsLimit() {
        Order order = createOrder("ORD-1002", new BigDecimal("240.00"));
        when(orderRepository.findByOrderNumber("ORD-1002")).thenReturn(Optional.of(order));
        when(supportTicketRepository.findExistingFinancialClaim(eq("ORD-1002"), eq("ORDER_LEVEL"), anyCollection(), eq(SupportTicket.ApprovalStatus.REJECTED)))
                .thenReturn(Optional.empty());
        when(supportTicketRepository.saveAndFlush(any(SupportTicket.class)))
                .thenAnswer(invocation -> withId(invocation.getArgument(0), 11L));

        TriageAnalysis analysis = new TriageAnalysis(
                "ORD-1002", null,
                TriageAnalysis.Category.DUPLICATE_CHARGE,
                TriageAnalysis.Severity.MEDIUM,
                new BigDecimal("100.01"),
                "Claim exceeds 100 EUR threshold",
                List.of()
        );

        Optional<SupportTicket> result = supportTicketService.createOrGet("Charged 100.01 extra", analysis);

        assertThat(result).isPresent();
        assertThat(result.get().getApprovalStatus()).isEqualTo(SupportTicket.ApprovalStatus.PENDING_HUMAN_APPROVAL);
        assertThat(result.get().getProposedRefundAmount()).isEqualByComparingTo("100.01");
    }

    @Test
    void createOrGet_routesToHumanApprovalWhenSeverityIsCriticalEvenForLowAmount() {
        Order order = createOrder("ORD-1001", new BigDecimal("49.99"));
        when(orderRepository.findByOrderNumber("ORD-1001")).thenReturn(Optional.of(order));
        when(supportTicketRepository.findExistingFinancialClaim(eq("ORD-1001"), eq("ORDER_LEVEL"), anyCollection(), eq(SupportTicket.ApprovalStatus.REJECTED)))
                .thenReturn(Optional.empty());
        when(supportTicketRepository.saveAndFlush(any(SupportTicket.class)))
                .thenAnswer(invocation -> withId(invocation.getArgument(0), 12L));

        TriageAnalysis analysis = new TriageAnalysis(
                "ORD-1001", null,
                TriageAnalysis.Category.REFUND_REQUEST,
                TriageAnalysis.Severity.CRITICAL,
                new BigDecimal("20.00"),
                "Critical escalation",
                List.of()
        );

        Optional<SupportTicket> result = supportTicketService.createOrGet("Urgent fraud issue", analysis);

        assertThat(result).isPresent();
        assertThat(result.get().getApprovalStatus()).isEqualTo(SupportTicket.ApprovalStatus.PENDING_HUMAN_APPROVAL);
    }

    @Test
    void createOrGet_defaultsNullOrZeroAmountToOrderTotalForFinancialClaims() {
        Order order = createOrder("ORD-1004", new BigDecimal("150.00"));
        when(orderRepository.findByOrderNumber("ORD-1004")).thenReturn(Optional.of(order));
        when(supportTicketRepository.findExistingFinancialClaim(eq("ORD-1004"), eq("ORDER_LEVEL"), anyCollection(), eq(SupportTicket.ApprovalStatus.REJECTED)))
                .thenReturn(Optional.empty());
        when(supportTicketRepository.saveAndFlush(any(SupportTicket.class)))
                .thenAnswer(invocation -> withId(invocation.getArgument(0), 13L));

        TriageAnalysis analysis = new TriageAnalysis(
                "ORD-1004", null,
                TriageAnalysis.Category.REFUND_REQUEST,
                TriageAnalysis.Severity.MEDIUM,
                null,
                "Full refund requested without explicit amount",
                null
        );

        Optional<SupportTicket> result = supportTicketService.createOrGet("Refund my order", analysis);

        assertThat(result).isPresent();
        assertThat(result.get().getProposedRefundAmount()).isEqualByComparingTo("150.00");
        assertThat(result.get().getApprovalStatus()).isEqualTo(SupportTicket.ApprovalStatus.PENDING_HUMAN_APPROVAL);
    }

    @Test
    void createOrGet_setsZeroAmountForNonFinancialClaim() {
        Order order = createOrder("ORD-1003", new BigDecimal("89.00"));
        when(orderRepository.findByOrderNumber("ORD-1003")).thenReturn(Optional.of(order));
        when(supportTicketRepository.saveAndFlush(any(SupportTicket.class)))
                .thenAnswer(invocation -> withId(invocation.getArgument(0), 14L));

        TriageAnalysis analysis = new TriageAnalysis(
                "ORD-1003", "SHP-1",
                TriageAnalysis.Category.SHIPPING_DELAY,
                TriageAnalysis.Severity.LOW,
                BigDecimal.ZERO,
                "Shipment delayed",
                List.of("Check carrier")
        );

        Optional<SupportTicket> result = supportTicketService.createOrGet("Where is my package?", analysis);

        assertThat(result).isPresent();
        assertThat(result.get().getProposedRefundAmount()).isEqualByComparingTo("0.00");
        assertThat(result.get().getApprovalStatus()).isEqualTo(SupportTicket.ApprovalStatus.AUTO_APPROVED);
        assertThat(result.get().getShipmentNumber()).isEqualTo("SHP-1");
    }

    @Test
    void createOrGet_rejectsNegativeRequestedAmount() {
        TriageAnalysis analysis = new TriageAnalysis(
                "ORD-1001", null,
                TriageAnalysis.Category.REFUND_REQUEST,
                TriageAnalysis.Severity.LOW,
                new BigDecimal("-5.00"),
                "Negative amount",
                List.of()
        );

        assertThatThrownBy(() -> supportTicketService.createOrGet("Refund -5", analysis))
                .isInstanceOf(InvalidRefundAmountException.class);
        verifyNoInteractions(supportTicketRepository);
    }

    @Test
    void createOrGet_rejectsRequestedAmountExceedingOrderTotal() {
        Order order = createOrder("ORD-1001", new BigDecimal("49.99"));
        when(orderRepository.findByOrderNumber("ORD-1001")).thenReturn(Optional.of(order));

        TriageAnalysis analysis = new TriageAnalysis(
                "ORD-1001", null,
                TriageAnalysis.Category.REFUND_REQUEST,
                TriageAnalysis.Severity.HIGH,
                new BigDecimal("50.00"),
                "Over-order refund claim",
                List.of()
        );

        assertThatThrownBy(() -> supportTicketService.createOrGet("Refund 50 EUR", analysis))
                .isInstanceOf(InvalidRefundAmountException.class);
        verify(supportTicketRepository, never()).saveAndFlush(any());
    }

    @Test
    void createOrGet_returnsEmptyForNullOrUnknownOrder() {
        TriageAnalysis nullOrder = new TriageAnalysis(
                null, null,
                TriageAnalysis.Category.GENERAL_INQUIRY,
                TriageAnalysis.Severity.LOW,
                BigDecimal.ZERO,
                "General question",
                List.of()
        );
        assertThat(supportTicketService.createOrGet("Hello", nullOrder)).isEmpty();

        when(orderRepository.findByOrderNumber("ORD-9999")).thenReturn(Optional.empty());
        TriageAnalysis unknownOrder = new TriageAnalysis(
                "ORD-9999", null,
                TriageAnalysis.Category.REFUND_REQUEST,
                TriageAnalysis.Severity.LOW,
                new BigDecimal("10.00"),
                "Unknown order",
                List.of()
        );
        assertThat(supportTicketService.createOrGet("Refund ORD-9999", unknownOrder)).isEmpty();
    }

    @Test
    void createOrGet_returnsExistingActiveFinancialClaim() {
        Order order = createOrder("ORD-1002", new BigDecimal("240.00"));
        SupportTicket existing = createTicket(99L, "ORD-1002", SupportTicket.ApprovalStatus.PENDING_HUMAN_APPROVAL);

        when(orderRepository.findByOrderNumber("ORD-1002")).thenReturn(Optional.of(order));
        when(supportTicketRepository.findExistingFinancialClaim(eq("ORD-1002"), eq("ORDER_LEVEL"), anyCollection(), eq(SupportTicket.ApprovalStatus.REJECTED)))
                .thenReturn(Optional.of(existing));

        TriageAnalysis analysis = new TriageAnalysis(
                "ORD-1002", null,
                TriageAnalysis.Category.DUPLICATE_CHARGE,
                TriageAnalysis.Severity.HIGH,
                new BigDecimal("240.00"),
                "Duplicate charge",
                List.of()
        );

        Optional<SupportTicket> result = supportTicketService.createOrGet("Charged twice", analysis);

        assertThat(result).contains(existing);
        verify(supportTicketRepository, never()).saveAndFlush(any());
    }

    @Test
    void createOrGet_recoversFromDataIntegrityViolationUsingFreshReadTransaction() {
        Order order = createOrder("ORD-1002", new BigDecimal("240.00"));
        SupportTicket winner = createTicket(77L, "ORD-1002", SupportTicket.ApprovalStatus.PENDING_HUMAN_APPROVAL);

        TransactionStatus orderReadStatus = mock(TransactionStatus.class);
        TransactionStatus preCheckReadStatus = mock(TransactionStatus.class);
        TransactionStatus writeStatus = mock(TransactionStatus.class);
        TransactionStatus fallbackReadStatus = mock(TransactionStatus.class);

        when(transactionManager.getTransaction(any()))
                .thenReturn(orderReadStatus, preCheckReadStatus, writeStatus, fallbackReadStatus);

        when(orderRepository.findByOrderNumber("ORD-1002")).thenReturn(Optional.of(order));
        when(supportTicketRepository.findExistingFinancialClaim(eq("ORD-1002"), eq("ORDER_LEVEL"), anyCollection(), eq(SupportTicket.ApprovalStatus.REJECTED)))
                .thenReturn(Optional.empty())
                .thenReturn(Optional.of(winner));
        when(supportTicketRepository.saveAndFlush(any(SupportTicket.class)))
                .thenThrow(new DataIntegrityViolationException("uq_support_tickets_refund_claim"));

        TriageAnalysis analysis = new TriageAnalysis(
                "ORD-1002", null,
                TriageAnalysis.Category.DUPLICATE_CHARGE,
                TriageAnalysis.Severity.HIGH,
                new BigDecimal("240.00"),
                "Concurrent duplicate charge",
                List.of()
        );

        Optional<SupportTicket> result = supportTicketService.createOrGet("Charged twice", analysis);

        assertThat(result).contains(winner);

        InOrder inOrder = inOrder(transactionManager, supportTicketRepository);
        inOrder.verify(supportTicketRepository).saveAndFlush(any(SupportTicket.class));
        inOrder.verify(transactionManager).rollback(writeStatus);
        inOrder.verify(transactionManager).getTransaction(argThat(TransactionDefinition::isReadOnly));
        inOrder.verify(supportTicketRepository).findExistingFinancialClaim(
                eq("ORD-1002"), eq("ORDER_LEVEL"), anyCollection(), eq(SupportTicket.ApprovalStatus.REJECTED));
        inOrder.verify(transactionManager).commit(fallbackReadStatus);
    }

    @Test
    void decide_approvesPendingTicketAndRecordsAuditFields() {
        SupportTicket ticket = createTicket(1L, "ORD-1002", SupportTicket.ApprovalStatus.PENDING_HUMAN_APPROVAL);
        when(supportTicketRepository.findById(1L)).thenReturn(Optional.of(ticket));
        when(supportTicketRepository.saveAndFlush(any(SupportTicket.class))).thenAnswer(inv -> inv.getArgument(0));

        SupportTicketResponse response = supportTicketService.decide(
                1L, TicketDecisionRequest.TicketDecision.APPROVE, "admin");

        assertThat(response.approvalStatus()).isEqualTo(SupportTicket.ApprovalStatus.APPROVED);
        assertThat(response.reviewedBy()).isEqualTo("admin");
        assertThat(response.reviewedAt()).isNotNull();
    }

    @Test
    void decide_rejectsPendingTicketAndRecordsAuditFields() {
        SupportTicket ticket = createTicket(2L, "ORD-1002", SupportTicket.ApprovalStatus.PENDING_HUMAN_APPROVAL);
        when(supportTicketRepository.findById(2L)).thenReturn(Optional.of(ticket));
        when(supportTicketRepository.saveAndFlush(any(SupportTicket.class))).thenAnswer(inv -> inv.getArgument(0));

        SupportTicketResponse response = supportTicketService.decide(
                2L, TicketDecisionRequest.TicketDecision.REJECT, "admin");

        assertThat(response.approvalStatus()).isEqualTo(SupportTicket.ApprovalStatus.REJECTED);
        assertThat(response.reviewedBy()).isEqualTo("admin");
        assertThat(response.reviewedAt()).isNotNull();
    }

    @Test
    void decide_throwsNotFoundWhenTicketDoesNotExist() {
        when(supportTicketRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> supportTicketService.decide(
                999L, TicketDecisionRequest.TicketDecision.APPROVE, "admin"))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @ParameterizedTest
    @EnumSource(value = SupportTicket.ApprovalStatus.class, names = {"AUTO_APPROVED", "APPROVED", "REJECTED", "CLOSED"})
    void decide_throwsInvalidTicketStateForNonPendingStatuses(SupportTicket.ApprovalStatus status) {
        SupportTicket ticket = createTicket(5L, "ORD-1001", status);
        when(supportTicketRepository.findById(5L)).thenReturn(Optional.of(ticket));

        assertThatThrownBy(() -> supportTicketService.decide(
                5L, TicketDecisionRequest.TicketDecision.APPROVE, "admin"))
                .isInstanceOf(InvalidTicketStateException.class);
        verify(supportTicketRepository, never()).saveAndFlush(any());
    }

    private static Order createOrder(String orderNumber, BigDecimal totalAmount) {
        Order order = new Order();
        order.setOrderNumber(orderNumber);
        order.setCustomerEmail("customer@example.de");
        order.setTotalAmount(totalAmount);
        order.setCurrency("EUR");
        order.setPaymentStatus(Order.PaymentStatus.PAID);
        order.setShippingStatus(Order.ShippingStatus.DELIVERED);
        order.setOrderedAt(Instant.now());
        return order;
    }

    private static SupportTicket createTicket(Long id, String orderNumber, SupportTicket.ApprovalStatus status) {
        SupportTicket ticket = new SupportTicket();
        ticket.setOrderNumber(orderNumber);
        ticket.setCustomerMessage("Help");
        ticket.setCategory("REFUND_REQUEST");
        ticket.setSeverity("HIGH");
        ticket.setProposedRefundAmount(new BigDecimal("150.00"));
        ticket.setApprovalStatus(status);
        ticket.setAiSummary("Summary");
        return withId(ticket, id);
    }

    private static SupportTicket withId(SupportTicket ticket, Long id) {
        ReflectionTestUtils.setField(ticket, "id", id);
        ReflectionTestUtils.setField(ticket, "version", 0L);
        return ticket;
    }
}
