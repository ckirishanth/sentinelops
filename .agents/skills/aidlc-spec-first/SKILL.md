---
name: aidlc-spec-first
description: Runs an AI-DLC Inception approval gate before writing code. Use for new endpoints, features, DTO/contract changes, Flyway migrations, or AI workflows in SentinelOps. Skip for small bugfixes or isolated refactors per AGENTS.md.
---

# AI-DLC Spec-First Gate

Enforce Inception, explicit human approval, and scoped Construction before modifying `src/main` or `src/test`.

## 1. Inception & Clarification
1. **Inspect baseline:** Read affected controllers, services, DTOs, entities, repositories, `SecurityConfig`, `application.yaml`, existing tests, and relevant Flyway migrations.
2. **Clarify gaps:** Ask at most 5 concrete questions covering business rules, security/RBAC, edge cases, and failure modes. Do not ask questions already answered by the codebase, `AGENTS.md`, existing specs, or documented business rules. Wait for answers if any material ambiguity remains.

## 2. Specification & Decision Ownership
3. **Write `docs/specs/<feature-slug>.md`** containing:
   - **Goal:** 1 sentence.
   - **API & Auth Contract:** Method, path, required role/authority, request/response JSON.
   - **Decision & Authority Matrix:** Map every rule and AI capability to its exact owner before coding (follow SentinelOps defaults: Refund calculation → Java, Approval threshold → Java, Refund approval → Human/Java workflow, Authorization → Spring Security, Customer classification/extraction → LLM, Policy retrieval → RAG).
   - **Guardrails & Failure Modes:** Validation, rate/size limits, malformed/empty LLM fallback, transaction boundaries, and HTTP error mapping (`ErrorResponse`).
   - **Verification Plan:** Exact unit tests and `BaseIntegrationTest` cases to write.
4. **Log trade-offs:** Append non-obvious architectural decisions and rationale to `docs/specs/decisions.md`.

## 3. Mandatory Human Approval Gate
5. **STOP before editing code:** Summarize the spec and ask: *"Approve this Inception spec to start Construction?"*
   - No modifications to `src/` are allowed before approval.
   - Approval applies **only** to the reviewed spec version. Any material change to scope, API contracts, security, or business rules requires updated approval.

## 4. Construction & Verification (After Approval)
6. **Stay strictly within scope:** Implement only the approved spec and planned tests. Do not silently expand scope. If implementation reveals a requirement that conflicts with the approved spec, stop and request clarification or updated approval before proceeding.
7. **Verify:** Run `.\mvnw.cmd verify` and report exact files changed, commands executed, observed test results, and remaining risks.