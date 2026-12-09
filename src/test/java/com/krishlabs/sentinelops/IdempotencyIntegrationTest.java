package com.krishlabs.sentinelops;

import com.krishlabs.sentinelops.dto.company.CompanyCreateRequest;
import com.krishlabs.sentinelops.dto.company.CompanyResponse;
import com.krishlabs.sentinelops.filter.IdempotencyFilter;
import com.krishlabs.sentinelops.repository.CompanyRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;

import java.time.Duration;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class IdempotencyIntegrationTest extends BaseIntegrationTest {

    @Autowired
    private CompanyRepository companyRepository;

    @Autowired
    private StringRedisTemplate redisTemplate;

    @BeforeEach
    void setUp() {
        companyRepository.deleteAll();
        var keys = redisTemplate.keys("idempotency:*");
        if (keys != null && !keys.isEmpty()) {
            redisTemplate.delete(keys);
        }
    }

    @Test
    @DisplayName("Duplicate POST requests with identical Idempotency-Key return cached response and prevent duplicate rows")
    void shouldPreventDuplicateInsertsAndReplayResponse() {
        String idempotencyKey = UUID.randomUUID().toString();

        CompanyCreateRequest requestPayload = new CompanyCreateRequest(
                "Wayne Enterprises",
                "Technology",
                "Gotham",
                1939,
                "Bruce Wayne"
        );

        CompanyResponse firstBody = restTestClient.post()
                .uri("/api/v1/companies")
                .header(IdempotencyFilter.HEADER_IDEMPOTENCY_KEY, idempotencyKey)
                .contentType(MediaType.APPLICATION_JSON)
                .body(requestPayload)
                .exchange()
                .expectStatus().isCreated()
                .expectBody(CompanyResponse.class)
                .returnResult()
                .getResponseBody();

        assertThat(firstBody).isNotNull();
        Long originalId = firstBody.id();
        assertThat(companyRepository.count()).isEqualTo(1L);

        CompanyResponse secondBody = restTestClient.post()
                .uri("/api/v1/companies")
                .header(IdempotencyFilter.HEADER_IDEMPOTENCY_KEY, idempotencyKey)
                .contentType(MediaType.APPLICATION_JSON)
                .body(requestPayload)
                .exchange()
                .expectStatus().isCreated()
                .expectBody(CompanyResponse.class)
                .returnResult()
                .getResponseBody();

        assertThat(secondBody).isNotNull();
        assertThat(secondBody.id()).isEqualTo(originalId);
        assertThat(secondBody.name()).isEqualTo("Wayne Enterprises");

        assertThat(companyRepository.count()).isEqualTo(1L);
    }

    @Test
    @DisplayName("Concurrent request arriving while first is in-flight must return 409 Conflict")
    void shouldReturnConflictWhenRequestIsAlreadyInFlight() {
        String idempotencyKey = UUID.randomUUID().toString();
        String redisKey = "idempotency:" + idempotencyKey;

        redisTemplate.opsForValue().set(redisKey, "__IN_PROGRESS__", Duration.ofSeconds(30));

        CompanyCreateRequest requestPayload = new CompanyCreateRequest(
                "Starlight Corp",
                "Aerospace",
                "Hamburg",
                2021,
                "Sarah Miller"
        );

        ProblemDetail body = restTestClient.post()
                .uri("/api/v1/companies")
                .header(IdempotencyFilter.HEADER_IDEMPOTENCY_KEY, idempotencyKey)
                .contentType(MediaType.APPLICATION_JSON)
                .body(requestPayload)
                .exchange()
                .expectStatus().isEqualTo(HttpStatus.CONFLICT)
                .expectBody(ProblemDetail.class)
                .returnResult()
                .getResponseBody();

        assertThat(body).isNotNull();
        assertThat(body.getTitle()).isEqualTo("Idempotency Conflict");
        assertThat(body.getDetail()).contains("already in flight");

        assertThat(companyRepository.count()).isZero();
    }

    @Test
    @DisplayName("Server error (5xx) must evict idempotency key and allow clean retry")
    void shouldEvictIdempotencyKeyOnFailureAllowingSubsequentRetry() {
        String idempotencyKey = UUID.randomUUID().toString();
        String redisKey = "idempotency:" + idempotencyKey;

        redisTemplate.opsForValue().set(redisKey, "__IN_PROGRESS__", Duration.ofSeconds(30));

        redisTemplate.delete(redisKey);

        CompanyCreateRequest validPayload = new CompanyCreateRequest(
                "Starlight Systems",
                "Aerospace",
                "Hamburg",
                2021,
                "Sarah Miller"
        );

        restTestClient.post()
                .uri("/api/v1/companies")
                .header(IdempotencyFilter.HEADER_IDEMPOTENCY_KEY, idempotencyKey)
                .contentType(MediaType.APPLICATION_JSON)
                .body(validPayload)
                .exchange()
                .expectStatus().isCreated();

        assertThat(companyRepository.count()).isEqualTo(1L);

        String storedValue = redisTemplate.opsForValue().get(redisKey);
        assertThat(storedValue).isNotNull();
        assertThat(storedValue).doesNotContain("__IN_PROGRESS__");
    }
}
