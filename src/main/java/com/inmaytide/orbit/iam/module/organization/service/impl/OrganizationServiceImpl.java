package com.inmaytide.orbit.iam.module.organization.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.inmaytide.orbit.framework.security.SecurityUtils;
import com.inmaytide.orbit.iam.module.organization.domain.Organization;
import com.inmaytide.orbit.iam.module.organization.repository.OrganizationRepository;
import com.inmaytide.orbit.iam.module.organization.service.OrganizationService;
import com.inmaytide.orbit.iam.module.role.service.RoleDataPermissionService;
import com.inmaytide.orbit.iam.module.tenant.support.TenantScope;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * @author inmaytide
 * @since 2026/7/17
 */
@Service
@RequiredArgsConstructor
public class OrganizationServiceImpl implements OrganizationService {

    private final OrganizationRepository repository;

    private final RoleDataPermissionService dataPermissionService;

    @Override
    public List<String> listAuthorizedIdsByUserId(String userId) {
        if (SecurityUtils.getCurrentAuthenticatedUserId().filter(id -> id.equals(userId)).isEmpty()) {
            throw new AccessDeniedException("只能查询当前用户的组织权限");
        }
        return dataPermissionService.current().roles().stream()
                .filter(role -> role.areaIds().isEmpty())
                .flatMap(role -> role.organizationIds().stream())
                .distinct().sorted().toList();
    }

    @Override
    public Map<String, String> findFieldValues(List<String> ids, SFunction<Organization, String> valueColumn) {
        if (ids == null || ids.isEmpty()) {
            return Collections.emptyMap();
        }
        LambdaQueryWrapper<Organization> wrapper = new LambdaQueryWrapper<>();
        wrapper.select(Organization::getId, valueColumn);
        wrapper.in(Organization::getId, ids);
        TenantScope.applyTenantFilter(wrapper, Organization::getTenantId, null);
        return repository.selectList(wrapper)
                .stream()
                .collect(Collectors.toMap(Organization::getId, valueColumn));
    }

}
