package com.inmaytide.orbit.iam.module.role.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.inmaytide.orbit.framework.core.domain.dto.EntitySummary;
import com.inmaytide.orbit.framework.core.exception.ProblemDetailsException;
import com.inmaytide.orbit.framework.security.SecurityUtils;
import com.inmaytide.orbit.framework.security.configuration.SecurityErrorCode;
import com.inmaytide.orbit.iam.constants.ErrorCode;
import com.inmaytide.orbit.iam.module.role.domain.Role;
import com.inmaytide.orbit.iam.module.role.domain.RoleDataPermissions;
import com.inmaytide.orbit.iam.module.role.repository.RoleDataPermissionRepository;
import com.inmaytide.orbit.iam.module.role.repository.RoleDataPermissionRepository.Grant;
import com.inmaytide.orbit.iam.module.role.repository.RoleRepository;
import com.inmaytide.orbit.iam.module.role.service.RoleDataPermissionService;
import com.inmaytide.orbit.iam.module.tenant.support.TenantScope;
import com.inmaytide.orbit.iam.module.user.service.AuthenticatedUserCache;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class RoleDataPermissionServiceImpl implements RoleDataPermissionService {

    private static final String ORGANIZATION = "ORGANIZATION";

    private static final String AREA = "AREA";

    private final RoleRepository roles;

    private final RoleDataPermissionRepository grants;

    private final AuthenticatedUserCache authenticatedUserCache;

    @Override
    public RoleDataPermissions get(String roleId) {
        Role role = requireRole(roleId, false);
        return permissions(grants.findByRoleId(role.getId()));
    }

    @Override
    public Options options(String roleId) {
        Role role = requireRole(roleId, false);
        return new Options(grants.findOrganizationOptions(role.getTenantId()), grants.findAreaOptions(role.getTenantId()));
    }

    @Override
    @Transactional
    public RoleDataPermissions replace(String roleId, RoleDataPermissions request) {
        Role role = requireRole(roleId, true);
        List<String> organizations = request.organizationIds().stream().distinct().sorted().toList();
        List<String> areas = request.areaIds().stream().distinct().sorted().toList();
        validate(organizations, grants.findOrganizationOptions(role.getTenantId()));
        validate(areas, grants.findAreaOptions(role.getTenantId()));

        grants.deleteOrganizations(role.getId());
        grants.deleteAreas(role.getId());
        if (!organizations.isEmpty()) {
            grants.insertOrganizations(role.getId(), organizations);
        }
        if (!areas.isEmpty()) {
            grants.insertAreas(role.getId(), areas);
        }
        authenticatedUserCache.invalidateTenantAfterCommit(role.getTenantId());
        return new RoleDataPermissions(organizations, areas);
    }

    @Override
    public EffectiveScope current() {
        String tenantId = TenantScope.requireCurrentTenantId();
        String userId = SecurityUtils.getCurrentAuthenticatedUserId().orElseThrow(() -> new ProblemDetailsException(SecurityErrorCode.AUTHENTICATION_REQUIRED));
        boolean tenantAdministrator = grants.isSharedTenantAdministrator(userId, tenantId);
        return new EffectiveScope(tenantId, tenantAdministrator ? List.of() : effectiveDataPermissions(userId, tenantId),
                tenantAdministrator);
    }

    @Override
    public List<RoleDataPermissions> effectiveDataPermissions(String userId, String tenantId) {
        return grants.findEffectiveGrants(userId, tenantId).stream()
                .collect(Collectors.groupingBy(Grant::roleId))
                .values().stream()
                .map(RoleDataPermissionServiceImpl::effectivePermissions)
                .filter(Objects::nonNull)
                .toList();
    }

    private Role requireRole(String id, boolean lock) {
        var wrapper = Wrappers.<Role>lambdaQuery().eq(Role::getId, id);
        TenantScope.applyTenantFilter(wrapper, Role::getTenantId, null);
        if (lock) {
            wrapper.last("FOR UPDATE");
        }
        Role role = roles.selectOne(wrapper);
        if (role == null) {
            throw new ProblemDetailsException(com.inmaytide.orbit.framework.core.exception.ErrorCode.NOT_FOUND);
        }
        if (role.isSharedTenantAdministrator()) {
            throw new AccessDeniedException("系统租户管理员角色的数据权限由租户范围决定");
        }
        return role;
    }

    private static void validate(List<String> ids, List<EntitySummary> options) {
        var validIds = new HashSet<>(options.stream().map(EntitySummary::getId).toList());
        if (!validIds.containsAll(ids)) {
            throw new ProblemDetailsException(ErrorCode.ROLE_DATA_PERMISSION_INVALID);
        }
    }

    private static RoleDataPermissions effectivePermissions(List<Grant> rows) {
        RoleDataPermissions permissions = permissions(rows);
        // Some targets can be deleted or disabled after assignment. A configured dimension
        // with no remaining valid targets must not turn into an unrestricted dimension.
        if ((permissions.organizationIds().isEmpty() && hasDimension(rows, ORGANIZATION))
                || (permissions.areaIds().isEmpty() && hasDimension(rows, AREA))) {
            return null;
        }
        return permissions;
    }

    private static boolean hasDimension(List<Grant> rows, String dimension) {
        return rows.stream().anyMatch(row -> dimension.equals(row.dimension()));
    }

    private static RoleDataPermissions permissions(List<Grant> rows) {
        return new RoleDataPermissions(targetIds(rows, ORGANIZATION), targetIds(rows, AREA));
    }

    private static List<String> targetIds(List<Grant> rows, String dimension) {
        return rows.stream().filter(row -> dimension.equals(row.dimension()))
                .map(Grant::targetId).filter(Objects::nonNull).distinct().sorted().toList();
    }
}
