package com.krishlabs.sentinelops.service;

import com.krishlabs.sentinelops.domain.Company;
import com.krishlabs.sentinelops.domain.Department;
import com.krishlabs.sentinelops.dto.company.CompanyCreateRequest;
import com.krishlabs.sentinelops.dto.company.CompanyPatchRequest;
import com.krishlabs.sentinelops.dto.company.CompanyResponse;
import com.krishlabs.sentinelops.dto.company.CompanySearchCriteria;
import com.krishlabs.sentinelops.dto.company.CompanyUpdateRequest;
import com.krishlabs.sentinelops.dto.department.DepartmentResponse;
import com.krishlabs.sentinelops.exception.ResourceNotFoundException;
import com.krishlabs.sentinelops.mapper.CompanyMapper;
import com.krishlabs.sentinelops.mapper.DepartmentMapper;
import com.krishlabs.sentinelops.repository.CompanyRepository;
import com.krishlabs.sentinelops.repository.DepartmentRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CompanyServiceTest {

    @Mock
    private CompanyRepository companyRepository;

    @Mock
    private DepartmentRepository departmentRepository;

    @Mock
    private CompanyMapper companyMapper;

    @Mock
    private DepartmentMapper departmentMapper;

    @InjectMocks
    private CompanyService companyService;

    @Test
    @SuppressWarnings("unchecked")
    void searchCompanies_returnsMappedPage() {
        CompanySearchCriteria criteria = new CompanySearchCriteria("Acme", null, null, null, null);
        Pageable pageable = PageRequest.of(0, 10);
        Company company = companyWithId(1L, "Acme Corp");
        CompanyResponse expected = companyResponse(1L, "Acme Corp");

        when(companyRepository.findAll(any(Specification.class), eq(pageable)))
                .thenReturn(new PageImpl<>(List.of(company), pageable, 1));
        when(companyMapper.toResponse(company)).thenReturn(expected);

        Page<CompanyResponse> result = companyService.searchCompanies(criteria, pageable);

        assertThat(result.getContent()).containsExactly(expected);
        verify(companyRepository).findAll(any(Specification.class), eq(pageable));
        verify(companyMapper).toResponse(company);
    }

    @Test
    void getCompany_returnsMappedResponseWhenFound() {
        Company company = companyWithId(5L, "SentinelOps");
        CompanyResponse expected = companyResponse(5L, "SentinelOps");
        when(companyRepository.findById(5L)).thenReturn(Optional.of(company));
        when(companyMapper.toResponse(company)).thenReturn(expected);

        CompanyResponse result = companyService.getCompany(5L);

        assertThat(result).isEqualTo(expected);
    }

    @Test
    void getCompany_throwsResourceNotFoundWhenMissing() {
        when(companyRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> companyService.getCompany(99L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Company not found with id: 99");

        verifyNoInteractions(companyMapper);
    }

    @Test
    void getDepartments_returnsMappedPageWhenCompanyExists() {
        Pageable pageable = PageRequest.of(0, 5);
        Department department = new Department();
        ReflectionTestUtils.setField(department, "id", 10L);
        department.setName("Platform");
        DepartmentResponse expected = new DepartmentResponse(
                10L, "Platform", 3L, null, 0L,
                Instant.parse("2026-01-01T00:00:00Z"),
                Instant.parse("2026-01-01T00:00:00Z")
        );

        when(companyRepository.existsById(3L)).thenReturn(true);
        when(departmentRepository.findByCompanyId(3L, pageable))
                .thenReturn(new PageImpl<>(List.of(department), pageable, 1));
        when(departmentMapper.toResponse(department)).thenReturn(expected);

        Page<DepartmentResponse> result = companyService.getDepartments(3L, pageable);

        assertThat(result.getContent()).containsExactly(expected);
    }

    @Test
    void getDepartments_throwsResourceNotFoundWhenCompanyMissing() {
        Pageable pageable = PageRequest.of(0, 5);
        when(companyRepository.existsById(404L)).thenReturn(false);

        assertThatThrownBy(() -> companyService.getDepartments(404L, pageable))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Company not found with id: 404");

        verifyNoInteractions(departmentRepository, departmentMapper);
    }

    @Test
    void createCompany_mapsSavesAndReturnsResponse() {
        CompanyCreateRequest request = new CompanyCreateRequest("Acme", "Tech", "Berlin", 2020, "Jane");
        Company mapped = new Company();
        Company saved = companyWithId(1L, "Acme");
        CompanyResponse expected = companyResponse(1L, "Acme");

        when(companyMapper.toEntity(request)).thenReturn(mapped);
        when(companyRepository.save(mapped)).thenReturn(saved);
        when(companyMapper.toResponse(saved)).thenReturn(expected);

        CompanyResponse result = companyService.createCompany(request);

        assertThat(result).isEqualTo(expected);
        InOrder order = inOrder(companyMapper, companyRepository);
        order.verify(companyMapper).toEntity(request);
        order.verify(companyRepository).save(mapped);
        order.verify(companyMapper).toResponse(saved);
    }

    @Test
    void updateCompany_updatesFlushesAndReturnsResponse() {
        Company existing = companyWithId(2L, "Old Name");
        Company flushed = companyWithId(2L, "New Name");
        CompanyUpdateRequest request = new CompanyUpdateRequest("New Name", "FinTech", "Munich", 2021, "Bob");
        CompanyResponse expected = companyResponse(2L, "New Name");

        when(companyRepository.findById(2L)).thenReturn(Optional.of(existing));
        when(companyRepository.saveAndFlush(existing)).thenReturn(flushed);
        when(companyMapper.toResponse(flushed)).thenReturn(expected);

        CompanyResponse result = companyService.updateCompany(2L, request);

        assertThat(result).isEqualTo(expected);
        InOrder order = inOrder(companyMapper, companyRepository);
        order.verify(companyMapper).updateEntity(existing, request);
        order.verify(companyRepository).saveAndFlush(existing);
        order.verify(companyMapper).toResponse(flushed);
    }

    @Test
    void updateCompany_throwsResourceNotFoundWhenMissing() {
        CompanyUpdateRequest request = new CompanyUpdateRequest("New Name", "FinTech", "Munich", 2021, "Bob");
        when(companyRepository.findById(77L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> companyService.updateCompany(77L, request))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Company not found with id: 77");

        verify(companyRepository, never()).saveAndFlush(any());
        verifyNoInteractions(companyMapper);
    }

    @Test
    void patchCompany_patchesFlushesAndReturnsResponse() {
        Company existing = companyWithId(4L, "Before");
        Company flushed = companyWithId(4L, "After");
        CompanyPatchRequest request = new CompanyPatchRequest("After", null, null, null, null);
        CompanyResponse expected = companyResponse(4L, "After");

        when(companyRepository.findById(4L)).thenReturn(Optional.of(existing));
        when(companyRepository.saveAndFlush(existing)).thenReturn(flushed);
        when(companyMapper.toResponse(flushed)).thenReturn(expected);

        CompanyResponse result = companyService.patchCompany(4L, request);

        assertThat(result).isEqualTo(expected);
        InOrder order = inOrder(companyMapper, companyRepository);
        order.verify(companyMapper).patchEntity(existing, request);
        order.verify(companyRepository).saveAndFlush(existing);
        order.verify(companyMapper).toResponse(flushed);
    }

    @Test
    void patchCompany_throwsResourceNotFoundWhenMissing() {
        CompanyPatchRequest request = new CompanyPatchRequest("After", null, null, null, null);
        when(companyRepository.findById(88L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> companyService.patchCompany(88L, request))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Company not found with id: 88");

        verify(companyRepository, never()).saveAndFlush(any());
        verifyNoInteractions(companyMapper);
    }

    @Test
    void deleteCompany_deletesFoundEntity() {
        Company existing = companyWithId(6L, "ToDelete");
        when(companyRepository.findById(6L)).thenReturn(Optional.of(existing));

        companyService.deleteCompany(6L);

        verify(companyRepository).delete(existing);
    }

    @Test
    void deleteCompany_throwsResourceNotFoundWhenMissing() {
        when(companyRepository.findById(66L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> companyService.deleteCompany(66L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Company not found with id: 66");

        verify(companyRepository, never()).delete(any(Company.class));
    }

    private static Company companyWithId(Long id, String name) {
        Company company = new Company();
        ReflectionTestUtils.setField(company, "id", id);
        company.setName(name);
        return company;
    }

    private static CompanyResponse companyResponse(Long id, String name) {
        Instant now = Instant.parse("2026-01-01T00:00:00Z");
        return new CompanyResponse(id, name, "Tech", "Berlin", 2020, "Jane", 0L, now, now);
    }
}
