package com.krishlabs.sentinelops;

import com.krishlabs.sentinelops.domain.Company;
import com.krishlabs.sentinelops.dto.company.CompanyUpdateRequest;
import com.krishlabs.sentinelops.repository.CompanyRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

public class CompanyConcurrencyIntegrationTest extends BaseIntegrationTest {

    @Autowired
    private CompanyRepository companyRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private TransactionTemplate transactionTemplate;

    private Long companyId;

    @BeforeEach
    void setUp() {
        companyRepository.deleteAll();

        Company company = new Company();
        company.setName("XOHO Corp");
        company.setCeo("Alice Smith");
        company.setHeadquarters("Berlin");
        company.setIndustry("Tech");
        company.setFoundedYear(2010);

        Company saved = companyRepository.saveAndFlush(company);
        this.companyId = saved.getId();
    }

    @Test
    @DisplayName("Concurrent updates should increment version and throw 409 Conflict on stale state")
    void shouldHandleOptimisticLockingOnConcurrentUpdates() throws Exception {
        List<HttpStatusCode> statuses = executeOverlappingPutPair(
                new CompanyUpdateRequest("XOHO Corp Updated By Thread 1", "Tech", "Berlin", 2010, "Alice Smith"),
                new CompanyUpdateRequest("XOHO Corp Updated By Thread 2", "Tech", "Berlin", 2010, "Alice Smith")
        );

        AtomicInteger successCount = new AtomicInteger();
        AtomicInteger conflictCount = new AtomicInteger();
        for (HttpStatusCode status : statuses) {
            if (status == HttpStatus.OK) {
                successCount.incrementAndGet();
            } else if (status == HttpStatus.CONFLICT) {
                conflictCount.incrementAndGet();
            }
        }

        Company finalCompany = companyRepository.findById(companyId).orElseThrow();
        assertThat(finalCompany.getVersion()).isGreaterThan(0L);
        assertThat(finalCompany.getName()).isIn("XOHO Corp Updated By Thread 1", "XOHO Corp Updated By Thread 2");
        assertThat(successCount.get()).isEqualTo(1);
        assertThat(conflictCount.get()).isEqualTo(1);
    }

    @Test
    @DisplayName("Concurrent updates with the same version: one succeeds, one conflicts")
    void shouldRejectStaleConcurrentUpdate() throws Exception {
        Company initial = companyRepository.findById(companyId).orElseThrow();
        Long originalVersion = initial.getVersion();

        List<HttpStatusCode> statuses = executeOverlappingPutPair(
                new CompanyUpdateRequest("XOHO Corp Updated By Thread 1", "Tech", "Berlin", 2010, "Alice Smith"),
                new CompanyUpdateRequest("XOHO Corp Updated By Thread 2", "Tech", "Berlin", 2010, "Alice Smith")
        );

        assertThat(statuses).containsExactlyInAnyOrder(HttpStatus.OK, HttpStatus.CONFLICT);

        Company finalCompany = companyRepository.findById(companyId).orElseThrow();
        assertThat(finalCompany.getVersion()).isEqualTo(originalVersion + 1);
        assertThat(finalCompany.getName()).isIn("XOHO Corp Updated By Thread 1", "XOHO Corp Updated By Thread 2");
    }

    /**
     * Holds a PostgreSQL row lock (SELECT ... FOR UPDATE) while both HTTP PUT requests read
     * the initial version and block on their UPDATE statements, then rolls back the holder
     * transaction so both requests race cleanly on the same @Version row.
     */
    private List<HttpStatusCode> executeOverlappingPutPair(
            CompanyUpdateRequest request1,
            CompanyUpdateRequest request2) throws Exception {

        CountDownLatch lockAcquired = new CountDownLatch(1);
        CountDownLatch releaseLock = new CountDownLatch(1);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);

        ExecutorService executor = Executors.newFixedThreadPool(3);
        try {
            Future<?> lockHolder = executor.submit(() -> transactionTemplate.executeWithoutResult(status -> {
                jdbcTemplate.queryForObject(
                        "SELECT id FROM companies WHERE id = ? FOR UPDATE",
                        Long.class,
                        companyId
                );
                lockAcquired.countDown();
                try {
                    releaseLock.await(10, TimeUnit.SECONDS);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
                status.setRollbackOnly();
            }));

            assertThat(lockAcquired.await(5, TimeUnit.SECONDS))
                    .as("Row lock holder should acquire lock")
                    .isTrue();

            Callable<HttpStatusCode> update1 = () -> {
                ready.countDown();
                start.await(5, TimeUnit.SECONDS);
                return restTestClient.put()
                        .uri("/api/v1/companies/{id}", companyId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(request1)
                        .exchange()
                        .returnResult(String.class)
                        .getStatus();
            };

            Callable<HttpStatusCode> update2 = () -> {
                ready.countDown();
                start.await(5, TimeUnit.SECONDS);
                return restTestClient.put()
                        .uri("/api/v1/companies/{id}", companyId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(request2)
                        .exchange()
                        .returnResult(String.class)
                        .getStatus();
            };

            Future<HttpStatusCode> future1 = executor.submit(update1);
            Future<HttpStatusCode> future2 = executor.submit(update2);

            assertThat(ready.await(5, TimeUnit.SECONDS))
                    .as("Both workers should be ready")
                    .isTrue();

            start.countDown();

            long deadlineNanos = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
            int waitingUpdates = 0;
            while (System.nanoTime() < deadlineNanos) {
                Integer count = jdbcTemplate.queryForObject(
                        """
                        SELECT COUNT(*)
                        FROM pg_stat_activity
                        WHERE state = 'active'
                          AND wait_event_type = 'Lock'
                          AND pid <> pg_backend_pid()
                          AND LOWER(query) LIKE '%update companies%'
                        """,
                        Integer.class
                );
                waitingUpdates = count != null ? count : 0;
                if (waitingUpdates >= 2) {
                    break;
                }
                Thread.sleep(20);
            }
            assertThat(waitingUpdates)
                    .as("Both concurrent PUT updates should be waiting on the row lock")
                    .isGreaterThanOrEqualTo(2);

            releaseLock.countDown();
            lockHolder.get(5, TimeUnit.SECONDS);

            return List.of(future1.get(10, TimeUnit.SECONDS), future2.get(10, TimeUnit.SECONDS));
        } finally {
            releaseLock.countDown();
            start.countDown();
            executor.shutdownNow();
        }
    }
}
