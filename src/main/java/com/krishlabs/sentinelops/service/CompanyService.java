package com.krishlabs.sentinelops.service;

import com.krishlabs.sentinelops.domain.Company;
import com.krishlabs.sentinelops.dto.company.*;
import com.krishlabs.sentinelops.dto.department.DepartmentResponse;
import com.krishlabs.sentinelops.exception.ResourceNotFoundException;
import com.krishlabs.sentinelops.mapper.CompanyMapper;
import com.krishlabs.sentinelops.mapper.DepartmentMapper;
import com.krishlabs.sentinelops.repository.CompanyRepository;
import com.krishlabs.sentinelops.repository.DepartmentRepository;
import com.krishlabs.sentinelops.specification.CompanySpecifications;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import static com.krishlabs.sentinelops.config.RedisConfig.CACHE_COMPANIES;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CompanyService {

    private final CompanyRepository companyRepository;
    private final DepartmentRepository departmentRepository;
    private final CompanyMapper companyMapper;
    private final DepartmentMapper departmentMapper;

    public Page<CompanyResponse> searchCompanies(CompanySearchCriteria criteria, Pageable pageable) {
        Specification<Company> spec = CompanySpecifications.withCriteria(criteria);
        return companyRepository.findAll(spec, pageable)
                .map(companyMapper::toResponse);
    }

    @Cacheable(value = CACHE_COMPANIES, key = "#id", sync = true)
    public CompanyResponse getCompany(Long id) {
        return companyRepository.findById(id)
                .map(companyMapper::toResponse)
                .orElseThrow(() -> new ResourceNotFoundException("Company" , id));
    }

    public Page<DepartmentResponse> getDepartments(Long companyId, Pageable pageable) {
        if (!companyRepository.existsById(companyId)) {
            throw new ResourceNotFoundException("Company", companyId);
        }
        return departmentRepository.findByCompanyId(companyId, pageable)
                .map(departmentMapper::toResponse);
    }

    @Transactional
    public CompanyResponse createCompany(CompanyCreateRequest request) {
        Company company = companyMapper.toEntity(request);
        Company saved = companyRepository.save(company);
        return companyMapper.toResponse(saved);
    }

    @CacheEvict(value = CACHE_COMPANIES, key = "#id")
    @Transactional
    public CompanyResponse updateCompany(Long id, CompanyUpdateRequest request) {
        Company company = companyRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Company", id));
        companyMapper.updateEntity(company, request);
        Company updated = companyRepository.saveAndFlush(company);
        return companyMapper.toResponse(updated);
    }

    @CacheEvict(value = CACHE_COMPANIES, key = "#id")
    @Transactional
    public CompanyResponse patchCompany(Long id, CompanyPatchRequest request) {
        Company company = companyRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Company", id));

        companyMapper.patchEntity(company, request);
        Company updated = companyRepository.saveAndFlush(company);
        return companyMapper.toResponse(updated);
    }

    @CacheEvict(value = CACHE_COMPANIES, key = "#id")
    @Transactional
    public void deleteCompany(Long id) {
        Company company = companyRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Company", id));

        companyRepository.delete(company);
    }


}
