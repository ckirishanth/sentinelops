package com.krishlabs.sentinelops;

import com.krishlabs.sentinelops.dto.company.CompanyCreateRequest;
import com.krishlabs.sentinelops.dto.company.CompanyResponse;
import com.krishlabs.sentinelops.dto.error.ErrorResponse;
import com.krishlabs.sentinelops.repository.CompanyRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;

import static org.assertj.core.api.Assertions.assertThat;

class ApiVersioningIntegrationTest extends BaseIntegrationTest {

    @Autowired
    private CompanyRepository companyRepository;

    @BeforeEach
    void setUp() {
        companyRepository.deleteAll();
    }

    @Test
    @DisplayName("Valid v1 API request succeeds and Location header includes /api/v1/")
    void shouldAcceptVersion1AndReturnVersionedLocationHeader() {
        CompanyCreateRequest request = new CompanyCreateRequest(
                "Versioned Corp",
                "Software",
                "Berlin",
                2022,
                "Ada Lovelace"
        );

        var exchangeResult = restTestClient.post()
                .uri("/api/v1/companies")
                .contentType(MediaType.APPLICATION_JSON)
                .body(request)
                .exchange()
                .expectStatus().isCreated()
                .expectBody(CompanyResponse.class)
                .returnResult();

        CompanyResponse created = exchangeResult.getResponseBody();
        assertThat(created).isNotNull();
        assertThat(exchangeResult.getResponseHeaders().getLocation()).isNotNull();
        assertThat(exchangeResult.getResponseHeaders().getLocation().getPath())
                .isEqualTo("/api/v1/companies/" + created.id());

        CompanyResponse fetched = restTestClient.get()
                .uri("/api/v1/companies/{id}", created.id())
                .exchange()
                .expectStatus().isOk()
                .expectBody(CompanyResponse.class)
                .returnResult()
                .getResponseBody();

        assertThat(fetched).isNotNull();
        assertThat(fetched.name()).isEqualTo("Versioned Corp");
    }

    @Test
    @DisplayName("Unsupported API version returns 400 Bad Request with standard ErrorResponse")
    void shouldReturn400ErrorResponseForUnsupportedApiVersion() {
        ErrorResponse body = restTestClient.get()
                .uri("/api/v99/companies")
                .exchange()
                .expectStatus().isBadRequest()
                .expectBody(ErrorResponse.class)
                .returnResult()
                .getResponseBody();

        assertThat(body).isNotNull();
        assertThat(body.status()).isEqualTo(400);
        assertThat(body.error()).isEqualTo("INVALID_API_VERSION");
        assertThat(body.message()).contains("99");
        assertThat(body.path()).isEqualTo("/api/v99/companies");
    }

    @Test
    @DisplayName("Unsupported API version on secured endpoint passes RBAC and returns 400 INVALID_API_VERSION")
    void shouldReturn400ForUnsupportedVersionOnSecuredEndpoint() {
        ErrorResponse body = withBasicAuth("admin", "admin123").post()
                .uri("/api/v99/tickets/1/decision")
                .contentType(MediaType.APPLICATION_JSON)
                .body("{\"decision\":\"APPROVE\"}")
                .exchange()
                .expectStatus().isBadRequest()
                .expectBody(ErrorResponse.class)
                .returnResult()
                .getResponseBody();

        assertThat(body).isNotNull();
        assertThat(body.status()).isEqualTo(400);
        assertThat(body.error()).isEqualTo("INVALID_API_VERSION");
        assertThat(body.path()).isEqualTo("/api/v99/tickets/1/decision");
    }

    @Test
    @DisplayName("Non-API endpoint (/actuator/health) responds without API version validation error")
    void shouldAllowNonApiEndpointWithoutApiVersionError() {
        restTestClient.get()
                .uri("/actuator/health")
                .exchange()
                .expectStatus().isOk();
    }
}
