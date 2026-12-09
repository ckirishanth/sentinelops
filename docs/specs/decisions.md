# Architecture Decision Log (`docs/specs/decisions.md`)

## ADR-001: Single Human Decision Endpoint Protected by `ai:admin`
- **Context:** `SecurityConfig` defines both `ROLE_ADMIN` (`/api/v1/admin/**`) and fine-grained authority `ai:admin` (assigned to `admin` in `UserDetailsService`), while `krish` holds `ROLE_USER` and `ai:chat`.
- **Decision:** Expose `POST /api/v1/tickets/{id}/decision` accepting `{ "decision": "APPROVE" | "REJECT" }` guarded by `hasAuthority('ai:admin')` in both `SecurityConfig` and `@PreAuthorize`.
- **Rationale:** Matches the scoped requirement for a human approve/reject decision endpoint while decoupling ticket-review permissions (`ai:admin`) from system administration (`ROLE_ADMIN`) and blocking `ai:chat`-only callers (`403`).

## ADR-002: Reuse Existing V2 `support_tickets` Schema Without Order Mutation
- **Context:** `V2__init_ecommerce_ops.sql` already includes `approval_status`, `reviewed_by`, `reviewed_at`, and `version` (`@Version`).
- **Decision:** Keep the existing V2 schema (no `V3` migration), record `reviewedBy` and `reviewedAt` on `PENDING_HUMAN_APPROVAL -> APPROVED | REJECTED`, and leave `Order.paymentStatus` unchanged.
- **Rationale:** Avoids premature schema changes and payment-settlement side effects on `orders` until split-parcel refund settlement rules are defined.

## ADR-003: Distinct Error Mapping for Provider Outage (`503`), Malformed LLM Output (`502`), and Invalid Refund Amount (`422`)
- **Context:** `TriageAiService.triage()` previously wrapped every `Exception` into `AiServiceException` (`503`), conflating upstream outages with malformed/incomplete LLM output (including blank `summary`) and business-rule violations.
- **Decision:** Keep `AiServiceException` (`503 AI_SERVICE_UNAVAILABLE`) for provider/transport outages, add `AiInvalidResponseException` (`502 AI_INVALID_RESPONSE`) for null/unparseable/incomplete LLM output (including null/blank `summary`), and add `InvalidRefundAmountException` (`422 INVALID_REFUND_AMOUNT`) for negative or `> order.totalAmount` amounts.
- **Rationale:** Satisfies `spring-ai-boundary` rule 3 by separating retryable provider outages from non-retryable model output defects and deterministic Java financial rejections.

## ADR-004: Transaction-Safe Deduplication Using Isolated `TransactionTemplate` Calls
- **Context:** `SupportTicketService.createOrGet()` previously caught `DataIntegrityViolationException` and invoked `findExistingFinancialClaim()` inside the same `@Transactional` method. In PostgreSQL, a unique-constraint error aborts the current SQL transaction and Hibernate marks it rollback-only, causing the fallback SELECT to fail.
- **Decision:** Keep `createOrGet()` outside a single long-lived transaction; execute the `saveAndFlush` insert inside an isolated `PROPAGATION_REQUIRES_NEW` write `TransactionTemplate`, catch `DataIntegrityViolationException` outside that boundary, and run the fallback `findExistingFinancialClaim()` lookup in a fresh `PROPAGATION_REQUIRES_NEW` read-only `TransactionTemplate`.
- **Rationale:** Prevents PostgreSQL aborted-transaction failures during concurrent financial claim deduplication.

## ADR-005: Remove `SimpleLoggerAdvisor` and `OrderTools` PII Logging
- **Context:** `TriageAiService` registered `SimpleLoggerAdvisor` (logging full customer messages/prompts) and `OrderTools` printed `OrderSnapshot` (containing `customerEmail`) to stdout and logs.
- **Decision:** Remove `SimpleLoggerAdvisor` and `System.out.println` / `customerEmail` logging, logging only non-PII operational identifiers (`orderNumber`, `category`, `severity`, `ticketId`, `approvalStatus`), and wrap customer input in `<customer_message>` delimiters.
- **Rationale:** Enforces `AGENTS.md` rule 7 (no PII or full customer prompts in logs) and `spring-ai-boundary` rule 2 (XML prompt boundaries).
