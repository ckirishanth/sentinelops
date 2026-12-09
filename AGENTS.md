# AGENTS.md — SentinelOps (`Ai-playground`)

## Stack & Commands (Windows PowerShell)
- Java 25, Spring Boot 4.2.0, Spring AI 2.1.0, PostgreSQL 17 + Flyway, Redis 7.4, Virtual Threads, OTel/Jaeger.
- Jackson 3 (`tools.jackson.databind.*`; annotations `com.fasterxml.jackson.annotation.*`). Follow `pom.xml`; no Spring AI 1.x keys.
- Providers: `google-genai` (default) / `ollama` via `spring.ai.model.chat`.
- Verify: `.\mvnw.cmd test` | `.\mvnw.cmd test -Dtest=ClassName` | `.\mvnw.cmd verify`.

## Non-Negotiable Rules
1. **Java Authority:** Java/Postgres own refund math, thresholds (`>100 EUR` or `CRITICAL` -> `PENDING_HUMAN_APPROVAL`), state transitions, RBAC (`ai:chat`, `ai:admin`, `ROLE_ADMIN`), idempotency, and DB uniqueness.
2. **LLM Boundary & Validation:** Treat LLM, `@Tool`, and RAG outputs as untrusted. Validate required fields, enums, and amounts in Java; handle missing/malformed output explicitly. Keep domain services provider-agnostic.
3. **Transactions:** Keep state transitions atomic. Never hold DB transactions open during LLM, HTTP, or external network calls—run external calls before or after transactions.
4. **Resilience & Retries:** Handle timeouts, external failures, and unavailable infra explicitly. Use bounded retries only when the operation is safe to retry; non-idempotent operations require an idempotency guarantee.
5. **Simplicity & Layering:** Thin controllers, rules in domain services, AI orchestration separate from persistence. Never expose JPA entities; separate AI DTOs from REST DTOs (`@JsonIgnore` on helpers). No speculative abstractions, factories, or interfaces.
6. **Immutable Migrations & Contracts:** Never modify existing Flyway migrations. Add new migrations for schema changes. Schema or REST contract changes require an approved spec in `docs/specs/`.
7. **Security & Observability:** Read secrets from env vars (`GEMINI_API_KEY`); never weaken `SecurityConfig`/`@PreAuthorize`. Use structured logging + OTel tracing; never log secrets, PII, or full prompts containing personal data.
8. **Testing:** Fast JUnit 5 + Mockito unit tests for pure domain logic. Integration tests extend `BaseIntegrationTest` (Postgres 17 + Redis 7 Testcontainers) with `@MockitoBean ChatModel`. Mock external dependencies and never call live LLM providers during `test` or `verify`.

## Skills (`.agents/skills/`) & Done Criteria
- Use `aidlc-spec-first` (new endpoints/DTOs/migrations/AI flows), `spring-ai-boundary` (prompts/tools/advisors/RAG/sessions), and `spring-data-testing` (JPA/Flyway/Redis/tests).
- Small bugfixes skip specs: propose a brief plan, apply minimal diffs, and run `.\mvnw.cmd test`.
- Before finishing, report: changed files, exact Maven commands + results, and remaining risks/assumptions. Never report tests as passing unless they were executed and their results were observed.