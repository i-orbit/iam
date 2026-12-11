package com.inmaytide.orbit.iam.module.organization.controller;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.PageDTO;
import com.inmaytide.orbit.framework.core.domain.dto.PageQuery;
import com.inmaytide.orbit.framework.core.domain.dto.AffectedResult;
import com.inmaytide.orbit.framework.core.domain.dto.PageResult;
import com.inmaytide.orbit.iam.module.organization.domain.Organization;
import com.inmaytide.orbit.iam.module.organization.domain.OrganizationDetails;
import com.inmaytide.orbit.iam.module.organization.domain.SaveOrganizationRequest;
import com.inmaytide.orbit.iam.module.organization.service.OrganizationManagementService;
import jakarta.validation.Valid;
import com.inmaytide.orbit.iam.module.organization.repository.OrganizationRepository;
import com.inmaytide.orbit.iam.module.tenant.support.TenantScope;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/organizations")
@RequiredArgsConstructor
public class OrganizationController {
    private final OrganizationRepository repository;
    private final OrganizationManagementService management;

    @GetMapping
    @PreAuthorize("hasRole('TENANT_ADMIN')")
    public PageResult<OrganizationSummary> list(@ModelAttribute PageQuery query) {
        PageDTO<Organization> page = repository.selectPage(
                new PageDTO<>(query.getPageNumber(), query.getPageSize()),
                Wrappers.<Organization>lambdaQuery()
                        .eq(Organization::getTenantId, TenantScope.requireCurrentTenantId())
                        .orderByAsc(Organization::getName, Organization::getId));
        return PageResult.<OrganizationSummary>withQuery(query).total(page.getTotal())
                .elements(page.getRecords().stream()
                        .map(org -> new OrganizationSummary(org.getId(), org.getCode(), org.getName(), org.getDescription()))
                        .toList())
                .build();
    }

    /** Lists visible organization tree nodes and whether the caller can manage each one. */
    @GetMapping("/tree")
    public OrganizationManagementService.TreeResult tree() {
        return management.tree();
    }

    /** Returns details for the supplied organization ID. */
    @GetMapping("/{id}")
    public OrganizationDetails get(@PathVariable String id) {
        return management.get(id);
    }

    /** Creates an organization from the supplied fields and returns its details. */
    @PostMapping
    public OrganizationDetails create(@RequestBody @Valid SaveOrganizationRequest request) {
        return management.create(request);
    }

    /** Updates the specified organization from the supplied fields and returns its details. */
    @PutMapping("/{id}")
    public OrganizationDetails update(@PathVariable String id, @RequestBody @Valid SaveOrganizationRequest request) {
        return management.update(id, request);
    }

    /** Deletes the specified organization and returns the affected count. */
    @DeleteMapping("/{id}")
    public AffectedResult delete(@PathVariable String id) {
        return management.delete(id);
    }

    public record OrganizationSummary(String id, String code, String name, String description) {
    }
}
