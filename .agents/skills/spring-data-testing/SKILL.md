---
name: spring-data-testing
description: Enforces JPA, Flyway, Redis, and Testcontainers conventions in SentinelOps. Use when adding or changing entities, migrations, repositories, caches, or unit/integration tests.
---

# Persistence, Flyway & Testing Standard

Maintain schema integrity, atomic transactions, and deterministic test execution across PostgreSQL 17 and Redis 7.

## Persistence, Transactions & Migrations
1. Extend `BaseEntity` (`@Id`, `@Version`, `@CreatedDate`, `@LastModifiedDate`) for new JPA entities. Never return entities from controllers.
2. Keep `spring.jpa.hibernate.ddl-auto: validate` in tests. Never modify existing Flyway migrations. Always create a new `V<next>__<description>.sql` migration in `src/main/resources/db/migration` for schema changes.
3. Keep related database state changes atomic using `@Transactional`. Never hold database transactions open during LLM calls, HTTP requests, or other external operations.
4. Enforce uniqueness and idempotency invariants at the database level (indexes/constraints), not only in Java checks.
5. Keep Redis cache keys under `ai-playground:` via `CacheProperties` and preserve `IdempotencyFilter` semantics on `POST` endpoints.

## Test Split & Execution
1. **Unit tests (`*Test.java`):** Fast JUnit 5 + Mockito tests (no Spring context) for business logic, financial thresholds, state transitions, and edge cases.
2. **Integration tests (`*IntegrationTest.java`):** Extend `BaseIntegrationTest` (`@ServiceConnection` Postgres 17 + Redis 7, `@AutoConfigureRestTestClient` / `RestTestClient`). Cover real Flyway migrations, unique constraints, optimistic locking, Spring Security (`401`/`403`), and controller contracts.
3. **Isolation & determinism:** Tests must be deterministic and isolated. Clean up or isolate test data, and never depend on execution order or external services.
4. Run `.\mvnw.cmd test -Dtest=<TestClass>` during iteration and `.\mvnw.cmd verify` before completing a task.