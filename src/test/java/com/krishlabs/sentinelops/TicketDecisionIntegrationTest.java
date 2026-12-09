package com.krishlabs.sentinelops;

import com.krishlabs.sentinelops.domain.Order;
import com.krishlabs.sentinelops.domain.SupportTicket;
import com.krishlabs.sentinelops.dto.error.ErrorResponse;
import com.krishlabs.sentinelops.dto.ticket.SupportTicketResponse;
import com.krishlabs.sentinelops.dto.ticket.TicketDecisionRequest;
import com.krishlabs.sentinelops.filter.IdempotencyFilter;
import com.krishlabs.sentinelops.repository.OrderRepository;
import com.krishlabs.sentinelops.repository.SupportTicketRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.client.RestTestClient;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.*;

import static org.assertj.core.api.Assertions.assertThat;

class TicketDecisionIntegrationTest extends BaseIntegrationTest {

    @Autowired
    private SupportTicketRepository supportTicketRepository;

    @Autowired
    private OrderRepository orderRepository;

    @Autowired
    private StringRedisTemplate redisTemplate;

    @BeforeEach
    void setUp() {
        supportTicketRepository.deleteAll();
        var keys = redisTemplate.keys("idempotency:*");
        if (keys != null && !keys.isEmpty()) {
            redisTemplate.delete(keys);
        }
    }

    @Test
    void shouldReturn401WhenUnauthenticated() {
        SupportTicket pending = saveTicket("ORD-1002", SupportTicket.ApprovalStatus.PENDING_HUMAN_APPROVAL);

        ErrorResponse body = restTestClient.post()
                .uri("/api/v1/tickets/{id}/decision", pending.getId())
                .contentType(MediaType.APPLICATION_JSON)
                .body(new TicketDecisionRequest(TicketDecisionRequest.TicketDecision.APPROVE))
                .exchange()
                .expectStatus().isUnauthorized()
                .expectBody(ErrorResponse.class)
                .returnResult()
                .getResponseBody();

        assertThat(body).isNotNull();
        assertThat(body.error()).isEqualTo("UNAUTHORIZED");
    }

    @Test
    void shouldReturn403WhenUserLacksAiAdminAuthority() {
        SupportTicket pending = saveTicket("ORD-1002", SupportTicket.ApprovalStatus.PENDING_HUMAN_APPROVAL);

        ErrorResponse body = withBasicAuth("krish", "krish123").post()
                .uri("/api/v1/tickets/{id}/decision", pending.getId())
                .contentType(MediaType.APPLICATION_JSON)
                .body(new TicketDecisionRequest(TicketDecisionRequest.TicketDecision.APPROVE))
                .exchange()
                .expectStatus().isForbidden()
                .expectBody(ErrorResponse.class)
                .returnResult()
                .getResponseBody();

        assertThat(body).isNotNull();
        assertThat(body.error()).isEqualTo("FORBIDDEN");

        SupportTicket unchanged = supportTicketRepository.findById(pending.getId()).orElseThrow();
        assertThat(unchanged.getApprovalStatus()).isEqualTo(SupportTicket.ApprovalStatus.PENDING_HUMAN_APPROVAL);
    }

    @Test
    void shouldApprovePendingTicketAndRecordAuditFieldsWithoutMutatingOrder() {
        SupportTicket pending = saveTicket("ORD-1002", SupportTicket.ApprovalStatus.PENDING_HUMAN_APPROVAL);

        SupportTicketResponse body = withBasicAuth("admin", "admin123").post()
                .uri("/api/v1/tickets/{id}/decision", pending.getId())
                .contentType(MediaType.APPLICATION_JSON)
                .body(new TicketDecisionRequest(TicketDecisionRequest.TicketDecision.APPROVE))
                .exchange()
                .expectStatus().isOk()
                .expectBody(SupportTicketResponse.class)
                .returnResult()
                .getResponseBody();

        assertThat(body).isNotNull();
        assertThat(body.id()).isEqualTo(pending.getId());
        assertThat(body.approvalStatus()).isEqualTo(SupportTicket.ApprovalStatus.APPROVED);
        assertThat(body.reviewedBy()).isEqualTo("admin");
        assertThat(body.reviewedAt()).isNotNull();
        assertThat(body.version()).isGreaterThan(pending.getVersion());

        SupportTicket updated = supportTicketRepository.findById(pending.getId()).orElseThrow();
        assertThat(updated.getApprovalStatus()).isEqualTo(SupportTicket.ApprovalStatus.APPROVED);
        assertThat(updated.getReviewedBy()).isEqualTo("admin");
        assertThat(updated.getReviewedAt()).isNotNull();

        Order order = orderRepository.findByOrderNumber("ORD-1002").orElseThrow();
        assertThat(order.getPaymentStatus()).isEqualTo(Order.PaymentStatus.DUPLICATE_CHARGE);
    }

    @Test
    void shouldRejectPendingTicketAndRecordAuditFields() {
        SupportTicket pending = saveTicket("ORD-1002", SupportTicket.ApprovalStatus.PENDING_HUMAN_APPROVAL);

        SupportTicketResponse body = withBasicAuth("admin", "admin123").post()
                .uri("/api/v1/tickets/{id}/decision", pending.getId())
                .contentType(MediaType.APPLICATION_JSON)
                .body(new TicketDecisionRequest(TicketDecisionRequest.TicketDecision.REJECT))
                .exchange()
                .expectStatus().isOk()
                .expectBody(SupportTicketResponse.class)
                .returnResult()
                .getResponseBody();

        assertThat(body).isNotNull();
        assertThat(body.approvalStatus()).isEqualTo(SupportTicket.ApprovalStatus.REJECTED);
        assertThat(body.reviewedBy()).isEqualTo("admin");
        assertThat(body.reviewedAt()).isNotNull();
    }

    @Test
    void shouldReturn400WhenPayloadOrPathIdIsInvalid() {
        RestTestClient adminClient = withBasicAuth("admin", "admin123");
        SupportTicket pending = saveTicket("ORD-1002", SupportTicket.ApprovalStatus.PENDING_HUMAN_APPROVAL);

        ErrorResponse nullDecision = adminClient.post()
                .uri("/api/v1/tickets/{id}/decision", pending.getId())
                .contentType(MediaType.APPLICATION_JSON)
                .body(new TicketDecisionRequest(null))
                .exchange()
                .expectStatus().isBadRequest()
                .expectBody(ErrorResponse.class)
                .returnResult()
                .getResponseBody();
        assertThat(nullDecision).isNotNull();
        assertThat(nullDecision.error()).isEqualTo("VALIDATION_ERROR");

        adminClient.post()
                .uri("/api/v1/tickets/0/decision")
                .contentType(MediaType.APPLICATION_JSON)
                .body(new TicketDecisionRequest(TicketDecisionRequest.TicketDecision.APPROVE))
                .exchange()
                .expectStatus().isBadRequest();
    }

    @Test
    void shouldReturn404WhenTicketDoesNotExist() {
        ErrorResponse body = withBasicAuth("admin", "admin123").post()
                .uri("/api/v1/tickets/999999/decision")
                .contentType(MediaType.APPLICATION_JSON)
                .body(new TicketDecisionRequest(TicketDecisionRequest.TicketDecision.APPROVE))
                .exchange()
                .expectStatus().isNotFound()
                .expectBody(ErrorResponse.class)
                .returnResult()
                .getResponseBody();

        assertThat(body).isNotNull();
        assertThat(body.error()).isEqualTo("NOT_FOUND");
    }

    @ParameterizedTest
    @EnumSource(value = SupportTicket.ApprovalStatus.class, names = {"AUTO_APPROVED", "APPROVED", "REJECTED", "CLOSED"})
    void shouldReturn409WhenTicketIsNotPendingHumanApproval(SupportTicket.ApprovalStatus status) {
        SupportTicket ticket = saveTicket("ORD-1001", status);

        ErrorResponse body = withBasicAuth("admin", "admin123").post()
                .uri("/api/v1/tickets/{id}/decision", ticket.getId())
                .contentType(MediaType.APPLICATION_JSON)
                .body(new TicketDecisionRequest(TicketDecisionRequest.TicketDecision.APPROVE))
                .exchange()
                .expectStatus().isEqualTo(HttpStatus.CONFLICT)
                .expectBody(ErrorResponse.class)
                .returnResult()
                .getResponseBody();

        assertThat(body).isNotNull();
        assertThat(body.error()).isEqualTo("INVALID_TICKET_STATE");
    }

    @Test
    void shouldAllowOnlyOneDecisionUnderConcurrentRequests() throws Exception {
        SupportTicket pending = saveTicket("ORD-1002", SupportTicket.ApprovalStatus.PENDING_HUMAN_APPROVAL);
        RestTestClient adminClient = withBasicAuth("admin", "admin123");

        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(2);

        try {
            Callable<HttpStatusCode> approveCall = () -> {
                ready.countDown();
                start.await(5, TimeUnit.SECONDS);
                return adminClient.post()
                        .uri("/api/v1/tickets/{id}/decision", pending.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(new TicketDecisionRequest(TicketDecisionRequest.TicketDecision.APPROVE))
                        .exchange()
                        .returnResult(String.class)
                        .getStatus();
            };
            Callable<HttpStatusCode> rejectCall = () -> {
                ready.countDown();
                start.await(5, TimeUnit.SECONDS);
                return adminClient.post()
                        .uri("/api/v1/tickets/{id}/decision", pending.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(new TicketDecisionRequest(TicketDecisionRequest.TicketDecision.REJECT))
                        .exchange()
                        .returnResult(String.class)
                        .getStatus();
            };

            Future<HttpStatusCode> f1 = executor.submit(approveCall);
            Future<HttpStatusCode> f2 = executor.submit(rejectCall);

            assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
            start.countDown();

            assertThat(List.of(f1.get(10, TimeUnit.SECONDS), f2.get(10, TimeUnit.SECONDS)))
                    .containsExactlyInAnyOrder(HttpStatus.OK, HttpStatus.CONFLICT);
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void shouldReplayDecisionResponseWhenIdempotencyKeyIsReused() {
        SupportTicket pending = saveTicket("ORD-1002", SupportTicket.ApprovalStatus.PENDING_HUMAN_APPROVAL);
        RestTestClient adminClient = withBasicAuth("admin", "admin123");
        String idempotencyKey = UUID.randomUUID().toString();
        TicketDecisionRequest payload = new TicketDecisionRequest(TicketDecisionRequest.TicketDecision.APPROVE);

        SupportTicketResponse first = adminClient.post()
                .uri("/api/v1/tickets/{id}/decision", pending.getId())
                .header(IdempotencyFilter.HEADER_IDEMPOTENCY_KEY, idempotencyKey)
                .contentType(MediaType.APPLICATION_JSON)
                .body(payload)
                .exchange()
                .expectStatus().isOk()
                .expectBody(SupportTicketResponse.class)
                .returnResult()
                .getResponseBody();

        SupportTicketResponse replay = adminClient.post()
                .uri("/api/v1/tickets/{id}/decision", pending.getId())
                .header(IdempotencyFilter.HEADER_IDEMPOTENCY_KEY, idempotencyKey)
                .contentType(MediaType.APPLICATION_JSON)
                .body(payload)
                .exchange()
                .expectStatus().isOk()
                .expectBody(SupportTicketResponse.class)
                .returnResult()
                .getResponseBody();

        assertThat(first).isNotNull();
        assertThat(replay).isNotNull();
        assertThat(replay.approvalStatus()).isEqualTo(SupportTicket.ApprovalStatus.APPROVED);
        assertThat(replay.reviewedBy()).isEqualTo(first.reviewedBy());
        assertThat(replay.reviewedAt()).isEqualTo(first.reviewedAt());
    }

    private SupportTicket saveTicket(String orderNumber, SupportTicket.ApprovalStatus status) {
        SupportTicket ticket = new SupportTicket();
        ticket.setOrderNumber(orderNumber);
        ticket.setCustomerMessage("Need review for " + orderNumber);
        ticket.setCategory("DUPLICATE_CHARGE");
        ticket.setSeverity("HIGH");
        ticket.setApprovalStatus(status);
        ticket.setProposedRefundAmount(new BigDecimal("240.00"));
        ticket.setAiSummary("Customer reports duplicate charge");
        return supportTicketRepository.saveAndFlush(ticket);
    }
}
