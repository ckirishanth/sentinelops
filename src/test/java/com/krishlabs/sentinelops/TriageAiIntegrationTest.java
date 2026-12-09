package com.krishlabs.sentinelops;

import com.krishlabs.sentinelops.domain.SupportTicket;
import com.krishlabs.sentinelops.dto.error.ErrorResponse;
import com.krishlabs.sentinelops.dto.ai.TriageAnalysis;
import com.krishlabs.sentinelops.dto.ai.TriageRequest;
import com.krishlabs.sentinelops.dto.ai.TriageResponse;
import com.krishlabs.sentinelops.dto.ticket.SupportTicketResponse;
import com.krishlabs.sentinelops.dto.ticket.TicketDecisionRequest;
import com.krishlabs.sentinelops.repository.SupportTicketRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.model.tool.ToolCallingChatOptions;
import org.springframework.ai.retry.TransientAiException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.client.RestTestClient;

import java.util.List;
import java.util.concurrent.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

class TriageAiIntegrationTest extends BaseIntegrationTest {

    @Autowired
    private SupportTicketRepository supportTicketRepository;

    @BeforeEach
    void setUp() {
        supportTicketRepository.deleteAll();
        lenient().when(chatModel.getOptions()).thenReturn(ToolCallingChatOptions.builder().build());
    }

    @Test
    void shouldReturn401WhenUnauthenticated() {
        ErrorResponse body = restTestClient.post()
                .uri("/api/v1/ai/triage")
                .contentType(MediaType.APPLICATION_JSON)
                .body(new TriageRequest("Please refund ORD-1001"))
                .exchange()
                .expectStatus().isUnauthorized()
                .expectBody(ErrorResponse.class)
                .returnResult()
                .getResponseBody();

        assertThat(body).isNotNull();
        assertThat(body.error()).isEqualTo("UNAUTHORIZED");
    }

    @Test
    void shouldReturn400WhenRequestMessageIsInvalid() {
        RestTestClient userClient = withBasicAuth("krish", "krish123");

        ErrorResponse blankBody = userClient.post()
                .uri("/api/v1/ai/triage")
                .contentType(MediaType.APPLICATION_JSON)
                .body(new TriageRequest("   "))
                .exchange()
                .expectStatus().isBadRequest()
                .expectBody(ErrorResponse.class)
                .returnResult()
                .getResponseBody();
        assertThat(blankBody).isNotNull();
        assertThat(blankBody.error()).isEqualTo("VALIDATION_ERROR");

        userClient.post()
                .uri("/api/v1/ai/triage")
                .contentType(MediaType.APPLICATION_JSON)
                .body(new TriageRequest("a".repeat(2001)))
                .exchange()
                .expectStatus().isBadRequest();
    }

    @Test
    void shouldAutoApproveWhenAmountAtOrBelowThresholdAndNotCritical() {
        when(chatModel.call(any(Prompt.class))).thenReturn(chatResponse("""
                {
                  "orderNumber": "ORD-1001",
                  "shipmentNumber": null,
                  "category": "REFUND_REQUEST",
                  "severity": "MEDIUM",
                  "requestedAmountEur": 49.99,
                  "summary": "Refund requested for order ORD-1001",
                  "recommendedActions": ["Process automatic refund"]
                }
                """));

        TriageResponse body = withBasicAuth("krish", "krish123").post()
                .uri("/api/v1/ai/triage")
                .contentType(MediaType.APPLICATION_JSON)
                .body(new TriageRequest("Refund ORD-1001"))
                .exchange()
                .expectStatus().isOk()
                .expectBody(TriageResponse.class)
                .returnResult()
                .getResponseBody();

        assertThat(body).isNotNull();
        assertThat(body.ticketId()).isNotNull();
        assertThat(body.approvalStatus()).isEqualTo(SupportTicket.ApprovalStatus.AUTO_APPROVED);
        assertThat(body.requiresHumanApproval()).isFalse();
        assertThat(body.analysis().category()).isEqualTo(TriageAnalysis.Category.REFUND_REQUEST);

        SupportTicket persisted = supportTicketRepository.findById(body.ticketId()).orElseThrow();
        assertThat(persisted.getProposedRefundAmount()).isEqualByComparingTo("49.99");
        assertThat(persisted.getApprovalStatus()).isEqualTo(SupportTicket.ApprovalStatus.AUTO_APPROVED);
    }

    @Test
    void shouldRouteToHumanApprovalWhenAmountExceeds100EurOrSeverityIsCritical() {
        when(chatModel.call(any(Prompt.class))).thenReturn(chatResponse("""
                {
                  "orderNumber": "ORD-1002",
                  "shipmentNumber": null,
                  "category": "DUPLICATE_CHARGE",
                  "severity": "HIGH",
                  "requestedAmountEur": 240.00,
                  "summary": "Duplicate charge on ORD-1002",
                  "recommendedActions": ["Escalate for manual review"]
                }
                """));

        RestTestClient userClient = withBasicAuth("krish", "krish123");

        TriageResponse highAmountBody = userClient.post()
                .uri("/api/v1/ai/triage")
                .contentType(MediaType.APPLICATION_JSON)
                .body(new TriageRequest("Charged twice on ORD-1002"))
                .exchange()
                .expectStatus().isOk()
                .expectBody(TriageResponse.class)
                .returnResult()
                .getResponseBody();

        assertThat(highAmountBody).isNotNull();
        assertThat(highAmountBody.approvalStatus()).isEqualTo(SupportTicket.ApprovalStatus.PENDING_HUMAN_APPROVAL);
        assertThat(highAmountBody.requiresHumanApproval()).isTrue();

        when(chatModel.call(any(Prompt.class))).thenReturn(chatResponse("""
                {
                  "orderNumber": "ORD-1001",
                  "shipmentNumber": null,
                  "category": "REFUND_REQUEST",
                  "severity": "CRITICAL",
                  "requestedAmountEur": 20.00,
                  "summary": "Critical escalation on ORD-1001",
                  "recommendedActions": ["Escalate immediately"]
                }
                """));

        TriageResponse criticalBody = userClient.post()
                .uri("/api/v1/ai/triage")
                .contentType(MediaType.APPLICATION_JSON)
                .body(new TriageRequest("Urgent issue on ORD-1001"))
                .exchange()
                .expectStatus().isOk()
                .expectBody(TriageResponse.class)
                .returnResult()
                .getResponseBody();

        assertThat(criticalBody).isNotNull();
        assertThat(criticalBody.approvalStatus()).isEqualTo(SupportTicket.ApprovalStatus.PENDING_HUMAN_APPROVAL);
        assertThat(criticalBody.requiresHumanApproval()).isTrue();
    }

    @Test
    void shouldReturnNullTicketWhenOrderIsNotFound() {
        when(chatModel.call(any(Prompt.class))).thenReturn(chatResponse("""
                {
                  "orderNumber": "ORD-9999",
                  "shipmentNumber": null,
                  "category": "GENERAL_INQUIRY",
                  "severity": "LOW",
                  "requestedAmountEur": 0,
                  "summary": "Order ORD-9999 not found",
                  "recommendedActions": ["Ask customer to verify order number"]
                }
                """));

        TriageResponse body = withBasicAuth("krish", "krish123").post()
                .uri("/api/v1/ai/triage")
                .contentType(MediaType.APPLICATION_JSON)
                .body(new TriageRequest("Check ORD-9999"))
                .exchange()
                .expectStatus().isOk()
                .expectBody(TriageResponse.class)
                .returnResult()
                .getResponseBody();

        assertThat(body).isNotNull();
        assertThat(body.ticketId()).isNull();
        assertThat(body.approvalStatus()).isNull();
        assertThat(supportTicketRepository.count()).isZero();
    }

    @Test
    void shouldReturn422WhenRefundAmountIsNegativeOrExceedsOrderTotal() {
        RestTestClient userClient = withBasicAuth("krish", "krish123");

        when(chatModel.call(any(Prompt.class))).thenReturn(chatResponse("""
                {
                  "orderNumber": "ORD-1001",
                  "category": "REFUND_REQUEST",
                  "severity": "HIGH",
                  "requestedAmountEur": 50.00,
                  "summary": "Claim exceeds 49.99 order total",
                  "recommendedActions": []
                }
                """));

        ErrorResponse overLimit = userClient.post()
                .uri("/api/v1/ai/triage")
                .contentType(MediaType.APPLICATION_JSON)
                .body(new TriageRequest("Refund 50 EUR for ORD-1001"))
                .exchange()
                .expectStatus().isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT)
                .expectBody(ErrorResponse.class)
                .returnResult()
                .getResponseBody();
        assertThat(overLimit).isNotNull();
        assertThat(overLimit.error()).isEqualTo("INVALID_REFUND_AMOUNT");

        when(chatModel.call(any(Prompt.class))).thenReturn(chatResponse("""
                {
                  "orderNumber": "ORD-1001",
                  "category": "REFUND_REQUEST",
                  "severity": "LOW",
                  "requestedAmountEur": -5.00,
                  "summary": "Negative amount extracted",
                  "recommendedActions": []
                }
                """));

        ErrorResponse negative = userClient.post()
                .uri("/api/v1/ai/triage")
                .contentType(MediaType.APPLICATION_JSON)
                .body(new TriageRequest("Refund -5 EUR for ORD-1001"))
                .exchange()
                .expectStatus().isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT)
                .expectBody(ErrorResponse.class)
                .returnResult()
                .getResponseBody();
        assertThat(negative).isNotNull();
        assertThat(negative.error()).isEqualTo("INVALID_REFUND_AMOUNT");
        assertThat(supportTicketRepository.count()).isZero();
    }

    @Test
    void shouldEnforceDuplicateClaimConstraintAndAllowReclaimAfterRejectionAndSplitParcels() {
        RestTestClient userClient = withBasicAuth("krish", "krish123");
        RestTestClient adminClient = withBasicAuth("admin", "admin123");

        when(chatModel.call(any(Prompt.class))).thenReturn(chatResponse("""
                {
                  "orderNumber": "ORD-1002",
                  "shipmentNumber": null,
                  "category": "DUPLICATE_CHARGE",
                  "severity": "HIGH",
                  "requestedAmountEur": 240.00,
                  "summary": "Duplicate charge on ORD-1002",
                  "recommendedActions": []
                }
                """));

        TriageResponse first = postTriage(userClient, "Charged twice on ORD-1002");
        TriageResponse duplicate = postTriage(userClient, "Still charged twice on ORD-1002");

        assertThat(first).isNotNull();
        assertThat(duplicate).isNotNull();
        assertThat(duplicate.ticketId()).isEqualTo(first.ticketId());
        assertThat(supportTicketRepository.count()).isEqualTo(1L);

        // Split-parcel claim creates a separate ticket for the same order
        when(chatModel.call(any(Prompt.class))).thenReturn(chatResponse("""
                {
                  "orderNumber": "ORD-1002",
                  "shipmentNumber": "SHP-200",
                  "category": "REFUND_REQUEST",
                  "severity": "MEDIUM",
                  "requestedAmountEur": 50.00,
                  "summary": "Damaged parcel SHP-200",
                  "recommendedActions": []
                }
                """));
        TriageResponse splitParcel = postTriage(userClient, "Refund SHP-200 on ORD-1002");
        assertThat(splitParcel).isNotNull();
        assertThat(splitParcel.ticketId()).isNotEqualTo(first.ticketId());
        assertThat(supportTicketRepository.count()).isEqualTo(2L);

        // Reject first order-level claim, then re-claim creates a fresh ticket
        SupportTicketResponse rejected = adminClient.post()
                .uri("/api/v1/tickets/{id}/decision", first.ticketId())
                .contentType(MediaType.APPLICATION_JSON)
                .body(new TicketDecisionRequest(TicketDecisionRequest.TicketDecision.REJECT))
                .exchange()
                .expectStatus().isOk()
                .expectBody(SupportTicketResponse.class)
                .returnResult()
                .getResponseBody();
        assertThat(rejected).isNotNull();
        assertThat(rejected.approvalStatus()).isEqualTo(SupportTicket.ApprovalStatus.REJECTED);

        when(chatModel.call(any(Prompt.class))).thenReturn(chatResponse("""
                {
                  "orderNumber": "ORD-1002",
                  "shipmentNumber": null,
                  "category": "DUPLICATE_CHARGE",
                  "severity": "HIGH",
                  "requestedAmountEur": 240.00,
                  "summary": "Re-submitted duplicate charge on ORD-1002",
                  "recommendedActions": []
                }
                """));
        TriageResponse reclaimed = postTriage(userClient, "New evidence for ORD-1002");
        assertThat(reclaimed).isNotNull();
        assertThat(reclaimed.ticketId()).isNotEqualTo(first.ticketId());
        assertThat(supportTicketRepository.count()).isEqualTo(3L);
    }

    @Test
    void shouldRecoverCleanlyFromConcurrentDuplicateFinancialClaims() throws Exception {
        when(chatModel.call(any(Prompt.class))).thenReturn(chatResponse("""
                {
                  "orderNumber": "ORD-1002",
                  "shipmentNumber": null,
                  "category": "DUPLICATE_CHARGE",
                  "severity": "HIGH",
                  "requestedAmountEur": 240.00,
                  "summary": "Duplicate charge on ORD-1002",
                  "recommendedActions": []
                }
                """));

        RestTestClient userClient = withBasicAuth("krish", "krish123");
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(2);

        try {
            Callable<TriageResponse> call = () -> {
                ready.countDown();
                start.await(5, TimeUnit.SECONDS);
                return postTriage(userClient, "Charged twice on ORD-1002");
            };

            Future<TriageResponse> f1 = executor.submit(call);
            Future<TriageResponse> f2 = executor.submit(call);

            assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
            start.countDown();

            TriageResponse r1 = f1.get(10, TimeUnit.SECONDS);
            TriageResponse r2 = f2.get(10, TimeUnit.SECONDS);

            assertThat(r1).isNotNull();
            assertThat(r2).isNotNull();
            assertThat(r1.ticketId()).isEqualTo(r2.ticketId());
            assertThat(supportTicketRepository.count()).isEqualTo(1L);
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void shouldReturn502OnMalformedOrIncompleteLlmOutputAnd503OnProviderOutage() {
        RestTestClient userClient = withBasicAuth("krish", "krish123");

        when(chatModel.call(any(Prompt.class))).thenReturn(chatResponse("not-valid-json"));
        ErrorResponse malformed = userClient.post()
                .uri("/api/v1/ai/triage")
                .contentType(MediaType.APPLICATION_JSON)
                .body(new TriageRequest("Refund ORD-1001"))
                .exchange()
                .expectStatus().isEqualTo(HttpStatus.BAD_GATEWAY)
                .expectBody(ErrorResponse.class)
                .returnResult()
                .getResponseBody();
        assertThat(malformed).isNotNull();
        assertThat(malformed.error()).isEqualTo("AI_INVALID_RESPONSE");

        when(chatModel.call(any(Prompt.class))).thenReturn(chatResponse("""
                {
                  "orderNumber": "ORD-1001",
                  "category": "REFUND_REQUEST",
                  "severity": "LOW",
                  "requestedAmountEur": 10.00,
                  "summary": "   ",
                  "recommendedActions": []
                }
                """));
        ErrorResponse blankSummary = userClient.post()
                .uri("/api/v1/ai/triage")
                .contentType(MediaType.APPLICATION_JSON)
                .body(new TriageRequest("Refund ORD-1001"))
                .exchange()
                .expectStatus().isEqualTo(HttpStatus.BAD_GATEWAY)
                .expectBody(ErrorResponse.class)
                .returnResult()
                .getResponseBody();
        assertThat(blankSummary).isNotNull();
        assertThat(blankSummary.error()).isEqualTo("AI_INVALID_RESPONSE");

        when(chatModel.call(any(Prompt.class))).thenThrow(new TransientAiException("Provider timeout"));
        ErrorResponse unavailable = userClient.post()
                .uri("/api/v1/ai/triage")
                .contentType(MediaType.APPLICATION_JSON)
                .body(new TriageRequest("Refund ORD-1001"))
                .exchange()
                .expectStatus().isEqualTo(HttpStatus.SERVICE_UNAVAILABLE)
                .expectBody(ErrorResponse.class)
                .returnResult()
                .getResponseBody();
        assertThat(unavailable).isNotNull();
        assertThat(unavailable.error()).isEqualTo("AI_SERVICE_UNAVAILABLE");
    }

    private static TriageResponse postTriage(RestTestClient client, String message) {
        return client.post()
                .uri("/api/v1/ai/triage")
                .contentType(MediaType.APPLICATION_JSON)
                .body(new TriageRequest(message))
                .exchange()
                .expectStatus().isOk()
                .expectBody(TriageResponse.class)
                .returnResult()
                .getResponseBody();
    }

    private static ChatResponse chatResponse(String content) {
        return new ChatResponse(List.of(new Generation(new AssistantMessage(content))));
    }
}
