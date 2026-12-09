package com.krishlabs.sentinelops.mapper;

import com.krishlabs.sentinelops.domain.Company;
import com.krishlabs.sentinelops.dto.company.CompanyCreateRequest;
import com.krishlabs.sentinelops.dto.company.CompanyPatchRequest;
import com.krishlabs.sentinelops.dto.company.CompanyResponse;
import com.krishlabs.sentinelops.dto.company.CompanyUpdateRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

class CompanyMapperTest {

    private CompanyMapper companyMapper;

    @BeforeEach
    void setUp() {
        companyMapper = new CompanyMapper();
    }

    @Test
    void toEntity_mapsAndStripsWhitespace() {
        CompanyCreateRequest request = new CompanyCreateRequest(
                " \u2000Acme Corp\t ",
                "  Technology\n ",
                "  Berlin ",
                2015,
                "  Jane Doe  "
        );

        Company company = companyMapper.toEntity(request);

        assertThat(company.getName()).isEqualTo("Acme Corp");
        assertThat(company.getIndustry()).isEqualTo("Technology");
        assertThat(company.getHeadquarters()).isEqualTo("Berlin");
        assertThat(company.getFoundedYear()).isEqualTo(2015);
        assertThat(company.getCeo()).isEqualTo("Jane Doe");
    }

    @Test
    void updateEntity_overwritesAndStripsAllFields() {
        Company company = createCompany("Old Name", "Old Industry", "Old HQ", 1999, "Old CEO");
        CompanyUpdateRequest request = new CompanyUpdateRequest(
                "  New Name\t",
                "\u2000New Industry ",
                "  Munich  ",
                2022,
                "  New CEO\n"
        );

        companyMapper.updateEntity(company, request);

        assertThat(company.getName()).isEqualTo("New Name");
        assertThat(company.getIndustry()).isEqualTo("New Industry");
        assertThat(company.getHeadquarters()).isEqualTo("Munich");
        assertThat(company.getFoundedYear()).isEqualTo(2022);
        assertThat(company.getCeo()).isEqualTo("New CEO");
    }

    @Test
    void patchEntity_updatesAllFieldsWhenAllPresent() {
        Company company = createCompany("Existing Corp", "FinTech", "Hamburg", 2010, "Alice");
        CompanyPatchRequest request = new CompanyPatchRequest(
                "  Updated Corp  ",
                "  Cloud Infrastructure ",
                "\tFrankfurt ",
                2018,
                "  Bob  "
        );

        companyMapper.patchEntity(company, request);

        assertThat(company.getName()).isEqualTo("Updated Corp");
        assertThat(company.getIndustry()).isEqualTo("Cloud Infrastructure");
        assertThat(company.getHeadquarters()).isEqualTo("Frankfurt");
        assertThat(company.getFoundedYear()).isEqualTo(2018);
        assertThat(company.getCeo()).isEqualTo("Bob");
    }

    @Test
    void patchEntity_leavesAllFieldsUnchangedWhenAllNull() {
        Company company = createCompany("Existing Corp", "FinTech", "Hamburg", 2010, "Alice");
        CompanyPatchRequest request = new CompanyPatchRequest(null, null, null, null, null);

        companyMapper.patchEntity(company, request);

        assertThat(company.getName()).isEqualTo("Existing Corp");
        assertThat(company.getIndustry()).isEqualTo("FinTech");
        assertThat(company.getHeadquarters()).isEqualTo("Hamburg");
        assertThat(company.getFoundedYear()).isEqualTo(2010);
        assertThat(company.getCeo()).isEqualTo("Alice");
    }

    @Test
    void patchEntity_updatesOnlyProvidedFieldsOnPartialPatch() {
        Company company = createCompany("Existing Corp", "FinTech", "Hamburg", 2010, "Alice");
        CompanyPatchRequest request = new CompanyPatchRequest(
                "  Updated Corp  ",
                null,
                "\tFrankfurt ",
                null,
                null
        );

        companyMapper.patchEntity(company, request);

        assertThat(company.getName()).isEqualTo("Updated Corp");
        assertThat(company.getIndustry()).isEqualTo("FinTech");
        assertThat(company.getHeadquarters()).isEqualTo("Frankfurt");
        assertThat(company.getFoundedYear()).isEqualTo(2010);
        assertThat(company.getCeo()).isEqualTo("Alice");
    }

    @Test
    void toResponse_mapsAllEntityAndAuditFields() {
        Company company = createCompany("SentinelOps", "Security", "Berlin", 2021, "Krish");
        Instant createdAt = Instant.parse("2026-01-10T08:00:00Z");
        Instant updatedAt = Instant.parse("2026-01-11T09:30:00Z");
        ReflectionTestUtils.setField(company, "id", 7L);
        ReflectionTestUtils.setField(company, "version", 3L);
        ReflectionTestUtils.setField(company, "createdAt", createdAt);
        ReflectionTestUtils.setField(company, "updatedAt", updatedAt);

        CompanyResponse response = companyMapper.toResponse(company);

        assertThat(response.id()).isEqualTo(7L);
        assertThat(response.name()).isEqualTo("SentinelOps");
        assertThat(response.industry()).isEqualTo("Security");
        assertThat(response.headquarters()).isEqualTo("Berlin");
        assertThat(response.foundedYear()).isEqualTo(2021);
        assertThat(response.ceo()).isEqualTo("Krish");
        assertThat(response.version()).isEqualTo(3L);
        assertThat(response.createdAt()).isEqualTo(createdAt);
        assertThat(response.updatedAt()).isEqualTo(updatedAt);
    }

    private static Company createCompany(String name, String industry, String headquarters, int foundedYear, String ceo) {
        Company company = new Company();
        company.setName(name);
        company.setIndustry(industry);
        company.setHeadquarters(headquarters);
        company.setFoundedYear(foundedYear);
        company.setCeo(ceo);
        return company;
    }
}
