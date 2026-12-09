package com.krishlabs.sentinelops.mapper;

import com.krishlabs.sentinelops.domain.Company;
import com.krishlabs.sentinelops.dto.company.CompanyCreateRequest;
import com.krishlabs.sentinelops.dto.company.CompanyPatchRequest;
import com.krishlabs.sentinelops.dto.company.CompanyResponse;
import com.krishlabs.sentinelops.dto.company.CompanyUpdateRequest;
import org.springframework.stereotype.Component;

@Component
public class CompanyMapper {

    public Company toEntity(CompanyCreateRequest request) {
        Company company = new Company();

        company.setName(request.name().strip());
        company.setIndustry(request.industry().strip());
        company.setHeadquarters(request.headquarters().strip());
        company.setFoundedYear(request.foundedYear());
        company.setCeo(request.ceo().strip());

        return company;
    }

    public void updateEntity(
            Company company,
            CompanyUpdateRequest request
    ) {
        company.setName(request.name().strip());
        company.setIndustry(request.industry().strip());
        company.setHeadquarters(request.headquarters().strip());
        company.setFoundedYear(request.foundedYear());
        company.setCeo(request.ceo().strip());
    }

    public void patchEntity(Company company, CompanyPatchRequest request) {
        if (request.name() != null) {
            company.setName(request.name().strip());
        }

        if (request.industry() != null) {
            company.setIndustry(request.industry().strip());
        }

        if (request.headquarters() != null) {
            company.setHeadquarters(request.headquarters().strip());
        }

        if (request.foundedYear() != null) {
            company.setFoundedYear(request.foundedYear());
        }

        if (request.ceo() != null) {
            company.setCeo(request.ceo().strip());
        }
    }

    public CompanyResponse toResponse(Company company) {
        return new CompanyResponse(
                company.getId(),
                company.getName(),
                company.getIndustry(),
                company.getHeadquarters(),
                company.getFoundedYear(),
                company.getCeo(),
                company.getVersion(),
                company.getCreatedAt(),
                company.getUpdatedAt()
        );
    }

}
