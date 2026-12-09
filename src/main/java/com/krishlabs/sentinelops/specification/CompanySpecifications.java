package com.krishlabs.sentinelops.specification;

import com.krishlabs.sentinelops.domain.Company;
import com.krishlabs.sentinelops.dto.company.CompanySearchCriteria;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.util.StringUtils;

public final class CompanySpecifications {

    private CompanySpecifications() {
    }

    public static Specification<Company> withCriteria(CompanySearchCriteria criteria) {
        if (criteria == null) {
            return (_, _, cb) -> cb.conjunction();
        }

        return Specification.where(nameContains(criteria.name()))
                .and(industryEquals(criteria.industry()))
                .and(headquartersContains(criteria.headquarters()))
                .and(foundedAfter(criteria.foundedAfter()))
                .and(foundedBefore(criteria.foundedBefore()));
    }

    public static Specification<Company> nameContains(String name) {
        return (root, _, cb) -> !StringUtils.hasText(name)
                ? cb.conjunction()
                : cb.like(cb.lower(root.get("name")), "%" + name.trim().toLowerCase() + "%");
    }

    public static Specification<Company> industryEquals(String industry) {
        return (root, _, cb) -> !StringUtils.hasText(industry)
                ? cb.conjunction()
                : cb.equal(cb.lower(root.get("industry")), industry.trim().toLowerCase());
    }

    public static Specification<Company> headquartersContains(String hq) {
        return (root, _, cb) -> !StringUtils.hasText(hq)
            ? cb.conjunction()
            : cb.like(cb.lower(root.get("headquarters")), "%" + hq.trim().toLowerCase() + "%");
    }

    public static Specification<Company> foundedAfter(Integer year) {
        return (root, _, cb) -> year == null
                ? cb.conjunction()
                : cb.greaterThanOrEqualTo(root.get("foundedYear"), year);
    }

    public static Specification<Company> foundedBefore(Integer year) {
        return (root, _, cb) -> year == null
                ? cb.conjunction()
                : cb.lessThanOrEqualTo(root.get("foundedYear"), year);
    }
}
