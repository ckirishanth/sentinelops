package com.krishlabs.sentinelops;

import com.krishlabs.sentinelops.config.RedisConfig;
import com.krishlabs.sentinelops.domain.Company;
import com.krishlabs.sentinelops.dto.company.CompanyPatchRequest;
import com.krishlabs.sentinelops.dto.company.CompanyResponse;
import com.krishlabs.sentinelops.dto.company.CompanyUpdateRequest;
import com.krishlabs.sentinelops.repository.CompanyRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.http.MediaType;

import java.util.Objects;

import static org.assertj.core.api.Assertions.assertThat;

class CompanyCacheIntegrationTest extends BaseIntegrationTest {

    @Autowired
    private CompanyRepository companyRepository;

    @Autowired
    private CacheManager cacheManager;

    private Long companyId;

    @BeforeEach
    void setUp() {
        companyRepository.deleteAll();

        Cache cache = getCache();
        cache.clear();

        Company company = new Company();
        company.setName("Aperture Science");
        company.setCeo("Cave Johnson");
        company.setHeadquarters("Upper Michigan");
        company.setIndustry("Portal Tech");
        company.setFoundedYear(1953);

        Company saved = companyRepository.saveAndFlush(company);
        this.companyId = saved.getId();
    }

    @Test
    @DisplayName("First GET populates Redis cache; second GET retrieves from cache without hitting DB")
    void shouldPopulateCacheOnMissAndServeFromCacheOnHit() {
        Cache cache = getCache();

        assertThat(cache.get(companyId)).isNull();

        CompanyResponse firstBody = restTestClient.get()
                .uri("/api/v1/companies/{id}", companyId)
                .exchange()
                .expectStatus().isOk()
                .expectBody(CompanyResponse.class)
                .returnResult()
                .getResponseBody();
        assertThat(firstBody).isNotNull();
        assertThat(firstBody.name()).isEqualTo("Aperture Science");

        Cache.ValueWrapper cachedValue = cache.get(companyId);
        assertThat(cachedValue).isNotNull();
        assertThat(cachedValue.get()).isInstanceOf(CompanyResponse.class);
        assertThat(((CompanyResponse) Objects.requireNonNull(cachedValue.get())).name()).isEqualTo("Aperture Science");

        Company entity = companyRepository.findById(companyId).orElseThrow();
        entity.setName("Direct DB Override Without Eviction");
        companyRepository.saveAndFlush(entity);

        CompanyResponse secondBody = restTestClient.get()
                .uri("/api/v1/companies/{id}", companyId)
                .exchange()
                .expectStatus().isOk()
                .expectBody(CompanyResponse.class)
                .returnResult()
                .getResponseBody();
        assertThat(secondBody).isNotNull();
        assertThat(secondBody.name()).isEqualTo("Aperture Science");
    }

    @Test
    @DisplayName("PUT updateCompany must invalidate the Redis cache entry")
    void shouldEvictCacheWhenCompanyIsUpdatedViaPut() {
        Cache cache = getCache();

        restTestClient.get()
                .uri("/api/v1/companies/{id}", companyId)
                .exchange()
                .expectStatus().isOk();
        assertThat(cache.get(companyId)).isNotNull();

        CompanyUpdateRequest updateRequest = new CompanyUpdateRequest(
                "Aperture Laboratories",
                "Portal Tech",
                "Upper Michigan",
                1953,
                "Cave Johnson"
        );

        restTestClient.put()
                .uri("/api/v1/companies/{id}", companyId)
                .contentType(MediaType.APPLICATION_JSON)
                .body(updateRequest)
                .exchange()
                .expectStatus().isOk();

        assertThat(cache.get(companyId)).isNull();

        CompanyResponse nextGetBody = restTestClient.get()
                .uri("/api/v1/companies/{id}", companyId)
                .exchange()
                .expectStatus().isOk()
                .expectBody(CompanyResponse.class)
                .returnResult()
                .getResponseBody();
        assertThat(nextGetBody).isNotNull();
        assertThat(nextGetBody.name()).isEqualTo("Aperture Laboratories");
        assertThat(cache.get(companyId)).isNotNull();
    }

    @Test
    @DisplayName("PATCH patchCompany must invalidate the Redis cache entry")
    void shouldEvictCacheWhenCompanyIsPatched() {
        Cache cache = getCache();

        restTestClient.get()
                .uri("/api/v1/companies/{id}", companyId)
                .exchange()
                .expectStatus().isOk();
        assertThat(cache.get(companyId)).isNotNull();

        CompanyPatchRequest patchRequest = new CompanyPatchRequest(
                "Aperture Innovators",
                null,
                null,
                null,
                null
        );

        restTestClient.patch()
                .uri("/api/v1/companies/{id}", companyId)
                .contentType(MediaType.APPLICATION_JSON)
                .body(patchRequest)
                .exchange()
                .expectStatus().isOk();

        assertThat(cache.get(companyId)).isNull();

        CompanyResponse getBody = restTestClient.get()
                .uri("/api/v1/companies/{id}", companyId)
                .exchange()
                .expectStatus().isOk()
                .expectBody(CompanyResponse.class)
                .returnResult()
                .getResponseBody();
        assertThat(getBody).isNotNull();
        assertThat(getBody.name()).isEqualTo("Aperture Innovators");
    }

    @Test
    @DisplayName("DELETE deleteCompany must invalidate the Redis cache entry")
    void shouldEvictCacheWhenCompanyIsDeleted() {
        Cache cache = getCache();

        restTestClient.get()
                .uri("/api/v1/companies/{id}", companyId)
                .exchange()
                .expectStatus().isOk();
        assertThat(cache.get(companyId)).isNotNull();

        restTestClient.delete()
                .uri("/api/v1/companies/{id}", companyId)
                .exchange()
                .expectStatus().isNoContent();

        assertThat(cache.get(companyId)).isNull();

        restTestClient.get()
                .uri("/api/v1/companies/{id}", companyId)
                .exchange()
                .expectStatus().isNotFound();
    }

    private Cache getCache() {
        Cache cache = cacheManager.getCache(RedisConfig.CACHE_COMPANIES);
        assertThat(cache).as("Redis cache '%s' must be configured", RedisConfig.CACHE_COMPANIES).isNotNull();
        return cache;
    }
}
