# Bolt 1.1: Human Approval Workflow & Triage Verification Baseline

## 1. Goal

Add a Spring Security-protected human decision endpoint (`POST /api/v1/tickets/{id}/decision`) to approve or reject `PENDING_HUMAN_APPROVAL` support tickets, enforce explicit Java output validation, transaction-safe deduplication, and failure separation (`503` vs `502`/`422`) outside database transactions in `TriageAiService`, and establish unit and Testcontainers integration test coverage for triage, thresholds, deduplication, approval transitions, and RBAC (`401`/`403`).

---

## 2. API & Auth Contract

### Security Rules (`SecurityConfig` + `@PreAuthorize`)

- `/api/v1/tickets/**` requires `hasAuthority('ai:admin')` in `SecurityConfig` and `@PreAuthorize("hasAuthority('ai:admin')")` on the controller/service.
- `/api/v1/ai/**` retains `hasAuthority('ai:chat')`.
- Unauthenticated requests return `401 Unauthorized` (`ErrorResponse` with `error = "UNAUTHORIZED"`).
- Authenticated users lacking `ai:admin` (e.g., `krish` with `ROLE_USER`, `ai:chat`) receive `403 Forbidden` (`ErrorResponse` with `error = "FORBIDDEN"`).

### Human Decision Endpoint

- **Method & Path:** `POST /api/v1/tickets/{id}/decision` (`@Positive Long id`)
- **Required Authority:** `ai:admin`
- **Headers:** Optional `Idempotency-Key` (handled by `IdempotencyFilter`)
- **Request JSON (`TicketDecisionRequest`):**
  ```json
  {
    "decision": "APPROVE"
  }
  ```
  - `decision` (`@NotNull`): `TicketDecision` enum `{ APPROVE, REJECT }`
- **Success Response (`200 OK`, `SupportTicketResponse` — never exposes the JPA entity):**
  ```json
  {
    "id": 1,
    "version": 1,
    "orderNumber": "ORD-1002",
    "shipmentNumber": null,
    "customerMessage": "I was charged twice for order ORD-1002",
    "category": "DUPLICATE_CHARGE",
    "severity": "HIGH",
    "approvalStatus": "APPROVED",
    "proposedRefundAmount": 240.00,
    "aiSummary": "Customer reports duplicate charge on order ORD-1002.",
    "policyCitation": null,
    "reviewedBy": "admin",
    "reviewedAt": "2026-12-04T09:15:00Z",
    "createdAt": "2026-12-04T09:10:00Z",
    "updatedAt": "2026-12-04T09:15:00Z"
  }
  ```

### State Transition Rules (`SupportTicketService`)

- Only tickets in `PENDING_HUMAN_APPROVAL` may be decided:
  - `APPROVE` → `APPROVED`
  - `REJECT` → `REJECTED`
- Sets `reviewedBy` from `Authentication.getName()` and `reviewedAt` to `Instant.now()`.
- Any decision attempt on `AUTO_APPROVED`, `APPROVED`, `REJECTED`, or `CLOSED` throws `InvalidTicketStateException` (`409 Conflict`, `INVALID_TICKET_STATE`).
- Existing `V2__init_ecommerce_ops.sql` schema is reused as-is (no `V3` migration). `Order.paymentStatus` is **not** mutated during Bolt 1.1.

### Existing Triage Endpoint (`POST /api/v1/ai/triage`)

- Preserves `TriageRequest` (`@NotBlank`, `@Size(max = 2000)`) → `TriageResponse` contract under `hasAuthority('ai:chat')`.

---

## 3. Decision & Authority Matrix

| Capability / Rule                                                                                                                              | Owner                                                                              | Details                                                                                                                                                                                                                                                                                                                    |
|:-----------------------------------------------------------------------------------------------------------------------------------------------|:-----------------------------------------------------------------------------------|:---------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| Customer issue classification (`Category`), `Severity`, `orderNumber`, `shipmentNumber`, `requestedAmountEur`, `summary`, `recommendedActions` | **LLM (`TriageAiService` via `ChatClient`)**                                       | Treated as untrusted input; validated in Java before persistence.                                                                                                                                                                                                                                                          |
| Verified order lookup (`totalAmount`, `paymentStatus`, `shippingStatus`)                                                                       | **Java (`OrderTools` + `OrderRepository`)**                                        | Read-only `@Tool`; `SupportTicketService` independently queries `OrderRepository`.                                                                                                                                                                                                                                         |
| LLM output completeness & refund amount bounds validation                                                                                      | **Java (`TriageAiService` + `SupportTicketService`)**                              | Null `TriageAnalysis`, null `category`/`severity`, or null/blank `summary` → `502`; null `requestedAmountEur` → `0.00`; null `recommendedActions` → `List.of()`; `requestedAmountEur < 0` or `> order.totalAmount` → `422`.                                                                                                |
| Approval threshold (`> 100.00 EUR` or `CRITICAL` → `PENDING_HUMAN_APPROVAL`, else `AUTO_APPROVED`)                                             | **Java (`SupportTicketService`)**                                                  | Enforced deterministically in Java (`AUTO_APPROVAL_LIMIT = 100.00`).                                                                                                                                                                                                                                                       |
| Transaction-safe financial claim deduplication & re-claim after rejection                                                                      | **PostgreSQL + Java (`uq_support_tickets_refund_claim` + `SupportTicketService`)** | Enforces at most one non-`REJECTED` financial claim per `(order_number, COALESCE(shipment_number, 'ORDER_LEVEL'))`. Insert runs in an isolated write transaction (`TransactionTemplate`); `DataIntegrityViolationException` is caught outside that transaction, and fallback lookup runs in a fresh read-only transaction. |
| Human approval/rejection (`PENDING_HUMAN_APPROVAL` → `APPROVED` / `REJECTED`) & audit fields                                                   | **Java (`SupportTicketService`)**                                                  | Triggered only via authenticated `POST /api/v1/tickets/{id}/decision`; optimistic locking via `@Version`.                                                                                                                                                                                                                  |
| Authorization (`ai:chat`, `ai:admin`)                                                                                                          | **Spring Security (`SecurityConfig` + `@PreAuthorize`)**                           | Enforced at HTTP filter chain and method security layers.                                                                                                                                                                                                                                                                  |
| `POST` HTTP idempotency                                                                                                                        | **Redis + Java (`IdempotencyFilter`)**                                             | Replays cached `200`/`4xx` responses for matching `Idempotency-Key`.                                                                                                                                                                                                                                                       |
| Policy retrieval (RAG)                                                                                                                         | **Deferred (`KnowledgeServiceImpl` stub)**                                         | Not wired into `TriageAiService` in Bolt 1.1; `policyCitation` remains `null`.                                                                                                                                                                                                                                             |

---

## 4. Guardrails & Failure Modes

### Spring AI Boundary Hardening (`spring-ai-boundary`)

- **Prompt Delimiters:** `TriageAiService` escapes any literal `<customer_message>` / `</customer_message>` tags in user input and wraps the message in `<customer_message>...</customer_message>`, instructing the model to treat the wrapped text strictly as untrusted data.
- **PII-Safe Logging:**
  - Remove `SimpleLoggerAdvisor` from `TriageAiService` so full customer messages/prompts are not logged; log only non-PII operational fields (`orderNumber`, `category`, `severity`, `ticketId`, `approvalStatus`).
  - Remove `System.out.println` and `customerEmail` logging from `OrderTools.getOrderByNumber`.
  - Guard `OrderTools.getOrderByNumber(String orderId)` against `null` or blank input, returning `OrderSnapshot(found=false, ..., "NOT_FOUND", ...)`.
- **Null/Blank LLM Output Hardening:**
  - `TriageAnalysis`: `null` `requestedAmountEur` defaults to `BigDecimal.ZERO` (`0.00`), `null` `recommendedActions` defaults to `List.of()`.
  - `TriageAiService`: `null` `TriageAnalysis`, `null` `category`, `null` `severity`, or `null`/blank `summary` throws `AiInvalidResponseException` (`502 Bad Gateway`).

### Transaction Boundaries

- `TriageAiService.triage(String message)` has **no `@Transactional`**. The external `ChatClient` call completes before `SupportTicketService.createOrGet(...)` runs.
- `SupportTicketService.createOrGet(...)` is **not** annotated with a single outer `@Transactional` spanning the `DataIntegrityViolationException` catch:
  1. Initial lookup (`findActiveFinancialClaim` / `findByOrderNumber`) runs in a read-only transaction.
  2. Ticket insert (`saveAndFlush`) executes inside an isolated `PROPAGATION_REQUIRES_NEW` write `TransactionTemplate`.
  3. If `DataIntegrityViolationException` is thrown by PostgreSQL (`uq_support_tickets_refund_claim`), it is caught **outside** the aborted write transaction, and the fallback `findActiveFinancialClaim` lookup executes in a fresh `PROPAGATION_REQUIRES_NEW` read-only transaction (avoiding PostgreSQL `current transaction is aborted` / `UnexpectedRollbackException`).
- `SupportTicketService.decide(...)` runs in `@Transactional` and relies on JPA `@Version` for optimistic concurrency control.

### Validation, Fallbacks & HTTP Error Mapping (`ErrorResponse`)

| Condition                                                                                                              | Exception                                                                                              | HTTP Status                 | `ErrorResponse.error`                       |
|:-----------------------------------------------------------------------------------------------------------------------|:-------------------------------------------------------------------------------------------------------|:----------------------------|:--------------------------------------------|
| Blank / `> 2000` char `TriageRequest.message`, null/invalid `TicketDecisionRequest`, non-positive `id`                 | `MethodArgumentNotValidException` / `ConstraintViolationException` / `HttpMessageNotReadableException` | `400 Bad Request`           | `VALIDATION_ERROR` / `INVALID_REQUEST_BODY` |
| Missing or invalid credentials                                                                                         | `AuthenticationException`                                                                              | `401 Unauthorized`          | `UNAUTHORIZED`                              |
| Missing `ai:chat` or `ai:admin` authority                                                                              | `AccessDeniedException`                                                                                | `403 Forbidden`             | `FORBIDDEN`                                 |
| Ticket ID not found                                                                                                    | `ResourceNotFoundException`                                                                            | `404 Not Found`             | `NOT_FOUND`                                 |
| Ticket is not `PENDING_HUMAN_APPROVAL`                                                                                 | `InvalidTicketStateException`                                                                          | `409 Conflict`              | `INVALID_TICKET_STATE`                      |
| Concurrent update (`@Version` conflict)                                                                                | `ObjectOptimisticLockingFailureException`                                                              | `409 Conflict`              | `OPTIMISTIC_LOCK_CONFLICT`                  |
| In-flight duplicate `Idempotency-Key`                                                                                  | `IdempotencyFilter`                                                                                    | `409 Conflict`              | `ProblemDetail` (`Idempotency Conflict`)    |
| `requestedAmountEur < 0` or `> order.totalAmount`                                                                      | `InvalidRefundAmountException`                                                                         | `422 Unprocessable Content` | `INVALID_REFUND_AMOUNT`                     |
| Null `TriageAnalysis`, null `category`/`severity`, null/blank `summary`, or structured-output parse/conversion failure | `AiInvalidResponseException`                                                                           | `502 Bad Gateway`           | `AI_INVALID_RESPONSE`                       |
| LLM provider timeout, rate limit, connection/transport outage                                                          | `AiServiceException`                                                                                   | `503 Service Unavailable`   | `AI_SERVICE_UNAVAILABLE`                    |

*Failure-separation rule:* `TriageAiService` must separate structured-output conversion/validation errors (`AiInvalidResponseException` → `502`, `InvalidRefundAmountException` → `422`) from provider/client transport errors (`AiServiceException` → `503`), and must never expose API keys or raw upstream error payloads in `ErrorResponse.message`.

---

## 5. Verification Plan

### Unit Tests (`*Test.java`, JUnit 5 + Mockito, no Spring context)

1. **`SupportTicketServiceTest`:**
   - Financial thresholds: `<= 100.00 EUR` non-`CRITICAL` → `AUTO_APPROVED`; `> 100.00 EUR` (e.g., `100.01`) → `PENDING_HUMAN_APPROVAL`; `CRITICAL` with `<= 100.00 EUR` → `PENDING_HUMAN_APPROVAL`.
   - Amount resolution: `null` or `0.00` `requestedAmountEur` uses `order.totalAmount` on financial claims and `0.00` on non-financial claims; negative `requestedAmountEur` or `requestedAmountEur > order.totalAmount` throws `InvalidRefundAmountException`.
   - Unknown/null order returns `Optional.empty()`.
   - Existing active financial claim returns existing ticket; `DataIntegrityViolationException` from the write transaction is caught outside it and resolves via a fresh read-only transaction calling `findExistingFinancialClaim`.
   - Human decision transitions: `PENDING_HUMAN_APPROVAL` → `APPROVED` / `REJECTED` sets `reviewedBy` and `reviewedAt`; missing ticket throws `ResourceNotFoundException`; `AUTO_APPROVED`, `APPROVED`, `REJECTED`, and `CLOSED` throw `InvalidTicketStateException`.
2. **`TriageAiServiceTest`:**
   - Wraps customer message in `<customer_message>` delimiters (neutralizing embedded closing tags) and delegates to `SupportTicketService`.
   - Null `TriageAnalysis`, missing `category`/`severity`, null/blank `summary`, or malformed structured output throws `AiInvalidResponseException` (`502`).
   - Safely defaults `null` `recommendedActions` to empty list and `null` `requestedAmountEur` to `0.00`.
   - Provider/transport failures throw `AiServiceException` (`503`).
   - `InvalidRefundAmountException` propagates without being wrapped into `AiServiceException`.
3. **`OrderToolsTest`:**
   - Returns `OrderSnapshot(found=true, ...)` with normalized uppercase order number for known orders.
   - Returns `OrderSnapshot(found=false, ..., "NOT_FOUND", ...)` safely for unknown, `null`, or blank order numbers.

### Integration Tests (`*IntegrationTest.java`, extending `BaseIntegrationTest` with `@MockitoBean ChatModel`)

1. **`TriageAiIntegrationTest`:**
   - Security: `401` unauthenticated; `200` for `krish` (`ai:chat`) and `admin`.
   - Request validation: `400` on blank or oversized (`> 2000` char) message.
   - Triage & financial thresholds: `<= 100 EUR` (`ORD-1001`) → `AUTO_APPROVED` persisted; `> 100 EUR` (`ORD-1002`) or `CRITICAL` → `PENDING_HUMAN_APPROVAL` persisted; unknown order → `ticketId = null`.
   - Financial amount guardrail (`422`): negative or `> order.totalAmount` refund claim → `422` (`INVALID_REFUND_AMOUNT`) with zero tickets created.
   - Duplicate claim constraint (`uq_support_tickets_refund_claim`): second active financial claim returns existing ticket; after `REJECTED`, a new financial claim creates a new ticket; split-parcel (`shipmentNumber`) claims remain distinct; concurrent duplicate insert triggers `DataIntegrityViolationException` recovery in a fresh read transaction cleanly against real PostgreSQL.
   - Failure separation (`502` vs `503`): mocked `ChatModel` provider error → `503` (`AI_SERVICE_UNAVAILABLE`); malformed JSON, missing `category`/`severity`, or blank `summary` → `502` (`AI_INVALID_RESPONSE`).
2. **`TicketDecisionIntegrationTest`:**
   - Security: `401` unauthenticated; `403` for `krish` (`ai:chat` without `ai:admin`); `200` for `admin` (`ai:admin`).
   - Decision happy paths: `APPROVE` → `APPROVED` and `REJECT` → `REJECTED` with `reviewedBy = "admin"`, `reviewedAt != null`, and `Order.paymentStatus` unchanged.
   - Validation & error paths: `400` on invalid/missing decision body or non-positive ID; `404` on unknown ticket ID; `409` (`INVALID_TICKET_STATE`) when deciding `AUTO_APPROVED`, `APPROVED`, `REJECTED`, or `CLOSED` tickets.
   - Optimistic concurrency: two concurrent `POST /api/v1/tickets/{id}/decision` calls → one `200 OK` and one `409 Conflict`.
   - Idempotency: duplicate `POST /api/v1/tickets/{id}/decision` with identical `Idempotency-Key` replays `200 OK`.
