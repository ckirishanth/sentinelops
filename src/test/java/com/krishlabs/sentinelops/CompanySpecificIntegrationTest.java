package com.krishlabs.sentinelops;

import com.krishlabs.sentinelops.domain.Company;
import com.krishlabs.sentinelops.dto.company.CompanySearchCriteria;
import com.krishlabs.sentinelops.repository.CompanyRepository;
import com.krishlabs.sentinelops.specification.CompanySpecifications;
import org.assertj.core.api.InstanceOfAssertFactories;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

public class CompanySpecificIntegrationTest extends BaseIntegrationTest {

    @Autowired
    private CompanyRepository companyRepository;

    @BeforeEach
    void setUp() {
        companyRepository.deleteAll();

        Company c1 = createCompany("Alpha Tech", "Elena Vance", "Berlin", "Software", 2012);
        Company c2 = createCompany("Beta Logistics", "Marcus Becker", "Hamburg", "Logistics", 2018);
        Company c3 = createCompany("Gamma Health", "Sophia Chen", "Munich", "Healthcare", 2021);

        companyRepository.saveAllAndFlush(List.of(c1, c2, c3));
    }

    @Test
    @DisplayName("Filter companies by partial name and minimum founded year")
    void shouldFilterByNameAndFoundedYear() {
        CompanySearchCriteria criteria = new CompanySearchCriteria(
                "tech",
                null,
                null,
                2010,
                null
        );

        Specification<Company> spec = CompanySpecifications.withCriteria(criteria);
        var result = companyRepository.findAll(spec, PageRequest.of(0, 10));

        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getContent().getFirst().getName()).isEqualTo("Alpha Tech");
    }

    @Test
    @DisplayName("Filter companies by industry returns exact matches")
    void shouldFilterByIndustry() {
        CompanySearchCriteria criteria = new CompanySearchCriteria(
                null,
                "Logistics",
                null,
                null,
                null
        );

        Specification<Company> spec = CompanySpecifications.withCriteria(criteria);
        var result = companyRepository.findAll(spec, PageRequest.of(0, 10));

        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getContent().getFirst().getName()).isEqualTo("Beta Logistics");
    }

    @Test
    @DisplayName("Empty criteria returns all records")
    void shouldReturnAllWhenCriteriaEmpty() {
        CompanySearchCriteria criteria = new CompanySearchCriteria(null, null, null, null, null);

        Specification<Company> spec = CompanySpecifications.withCriteria(criteria);
        var result = companyRepository.findAll(spec, PageRequest.of(0, 10));

        assertThat(result.getContent()).hasSize(3);
    }

    @Test
    @DisplayName("Query with whitespace should be stripped and match successfully")
    void shouldStripWhitespaceAndFindCompany() {
        Map<String, Object> body = restTestClient.get()
                .uri(uriBuilder -> uriBuilder.path("/api/v1/companies")
                        .queryParam("name", "   Alpha Tech   ")
                        .build())
                .exchange()
                .expectStatus().isOk()
                .expectBody(new ParameterizedTypeReference<Map<String, Object>>() {})
                .returnResult()
                .getResponseBody();

        assertThat(body).isNotNull();
        assertThat(body)
                .extracting("content")
                .asInstanceOf(InstanceOfAssertFactories.LIST)
                .first()
                .asInstanceOf(InstanceOfAssertFactories.MAP)
                .containsEntry("name", "Alpha Tech");
    }

    @Test
    @DisplayName("Invalid year range should return 400 Bad Request")
    void shouldReturnBadRequestWhenYearRangeIsInvalid() {
        ProblemDetail body = restTestClient.get()
                .uri(uriBuilder -> uriBuilder.path("/api/v1/companies")
                        .queryParam("foundedAfter", 2025)
                        .queryParam("foundedBefore", 2010)
                        .build())
                .exchange()
                .expectStatus().isBadRequest()
                .expectBody(ProblemDetail.class)
                .returnResult()
                .getResponseBody();

        assertThat(body).isNotNull();
        assertThat(body.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST.value());
    }

    private Company createCompany(String name, String ceo, String hq, String industry, int foundedYear) {
        Company company = new Company();
        company.setName(name);
        company.setCeo(ceo);
        company.setHeadquarters(hq);
        company.setIndustry(industry);
        company.setFoundedYear(foundedYear);
        return company;
    }
}
