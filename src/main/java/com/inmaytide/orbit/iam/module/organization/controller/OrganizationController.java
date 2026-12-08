package com.inmaytide.orbit.iam.module.organization.controller;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.PageDTO;
import com.inmaytide.orbit.framework.core.domain.dto.PageQuery;
import com.inmaytide.orbit.framework.core.domain.dto.PageResult;
import com.inmaytide.orbit.iam.module.organization.domain.Organization;
import com.inmaytide.orbit.iam.module.organization.repository.OrganizationRepository;
import com.inmaytide.orbit.iam.module.tenant.support.TenantScope;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/organizations")
@PreAuthorize("hasRole('TENANT_ADMIN')")
@RequiredArgsConstructor
public class OrganizationController {
    private final OrganizationRepository repository;

    @GetMapping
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

    public record OrganizationSummary(String id, String code, String name, String description) {
    }
}
