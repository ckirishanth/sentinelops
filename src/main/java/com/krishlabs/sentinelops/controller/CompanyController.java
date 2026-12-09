package com.krishlabs.sentinelops.controller;

import com.krishlabs.sentinelops.dto.company.*;
import com.krishlabs.sentinelops.dto.department.DepartmentResponse;
import com.krishlabs.sentinelops.service.CompanyService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;

@Validated
@RestController
@RequestMapping(path = "/api/{version}/companies", version = "1.0")
@RequiredArgsConstructor
public class CompanyController {

    private final CompanyService companyService;

    @GetMapping
    public Page<CompanyResponse> getCompanies(
            @Valid CompanySearchCriteria criteria,
            @PageableDefault(size = 20, sort = "name", direction = Sort.Direction.ASC) Pageable pageable
    ) {
        return companyService.searchCompanies(criteria, pageable);
    }

    @GetMapping("/{id}")
    public CompanyResponse getCompany(@PathVariable @Positive Long id) {
        return companyService.getCompany(id);
    }

    @PostMapping
    public ResponseEntity<CompanyResponse> createCompany(@Valid @RequestBody CompanyCreateRequest request) {
        CompanyResponse company = companyService.createCompany(request);
        URI location = ServletUriComponentsBuilder
                .fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(company.id())
                .toUri();
        return ResponseEntity.created(location).body(company);
    }

    @PutMapping("/{id}")
    public CompanyResponse updateCompany(@PathVariable @Positive Long id,
                                         @Valid @RequestBody CompanyUpdateRequest request) {
        return companyService.updateCompany(id, request);
    }

    @PatchMapping("/{id}")
    public CompanyResponse patchCompany(@PathVariable @Positive Long id,
                                        @Valid @RequestBody CompanyPatchRequest request) {
        return companyService.patchCompany(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteCompany(@PathVariable @Positive Long id) {
        companyService.deleteCompany(id);
    }


    @GetMapping("/{companyId}/departments")
    public Page<DepartmentResponse> getDepartments(@PathVariable @Positive Long companyId,
                                                   @PageableDefault(size = 20, sort = "name") Pageable pageable) {
        return companyService.getDepartments(companyId, pageable);
    }


}
