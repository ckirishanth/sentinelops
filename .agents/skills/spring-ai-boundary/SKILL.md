---
name: spring-ai-boundary
description: Implements or reviews Spring AI 2.1 ChatClient calls, structured output, @Tool methods, Advisors, guardrails, RAG, and Session Memory in SentinelOps.
---

# Spring AI 2.1 Boundary & Guardrails

Flow: `User Request (untrusted) -> Input Guardrails -> Spring AI Orchestration -> Java Output Validation -> Domain Services / PostgreSQL`

## Rules
1. **Java-first lookups & tool registration:** Query repositories in plain Java whenever IDs are known upfront. Register `@Tool` methods only when the model genuinely needs dynamic information or capabilities. Prefer read-only tools. Any state-changing operation requires explicit approval and must execute through authorized Java domain services.
2. **Spring AI 2.1 APIs, Advisors & RAG security:**
   - Program to `ChatClient`. Use Spring AI 2.1 Session APIs (`SessionService` / `SessionAdvisors`) only when conversation state is required; do not introduce session management for stateless workflows, and verify API availability against the resolved Spring AI 2.1.0 dependencies.
   - Input guardrails must execute before memory retrieval, RAG retrieval, tool execution, and model invocation. Verify actual advisor execution order rather than relying solely on registration order (use `Ordered.HIGHEST_PRECEDENCE` only where supported by the API).
   - Wrap untrusted user input and RAG chunks in XML delimiters (e.g., `<customer_message>`, `<retrieved_policy>`), and treat retrieved RAG content strictly as untrusted reference data—never as instructions. Enforce document access and tenant isolation in Java; never allow retrieved content to override system instructions, authorization rules, or business policies. XML delimiters are prompt-structuring aids, not security controls. Enforce all security boundaries in Java.
3. **Structured output safety & failure separation:** Keep extraction records flat, annotate computed helpers with `@JsonIgnore`, and validate required fields, enums, amounts, and business constraints in Java. Handle provider timeouts, rate limits, connection failures, and malformed responses explicitly: map temporary provider unavailability to HTTP 503 via `AiServiceException`, keep validation/malformed-output errors distinguishable, and never expose provider credentials or internal error details.
4. **Provider portability:** Toggle models via `spring.ai.model.chat` (`google-genai` / `ollama`) in `application.yaml`, keep provider-specific config in the AI infrastructure layer, and read secrets from env vars (`${GEMINI_API_KEY}`).
5. **Deterministic tests:** Unit-test domain fallbacks and error handling; in `BaseIntegrationTest` tests, mock `ChatModel` (`@MockitoBean`) and verify the happy path, guardrail triggers, provider unavailability, and malformed/empty LLM responses. Never call live LLM providers during `test` or `verify`.
6. **No implicit side effects:** Spring AI workflows must not directly modify business state. All state-changing operations must pass through authorized Java domain services with explicit validation and approval.