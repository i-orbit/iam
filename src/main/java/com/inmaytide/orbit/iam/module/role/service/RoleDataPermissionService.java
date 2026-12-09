package com.inmaytide.orbit.iam.module.role.service;

import com.inmaytide.orbit.framework.core.domain.dto.EntityReference;
import com.inmaytide.orbit.iam.module.role.domain.RoleDataPermissions;

import java.util.List;

/**
 * @author inmaytide
 * @since 2026/12/7
 */
public interface RoleDataPermissionService {

    record Options(List<EntityReference> organizations, List<EntityReference> areas) {
    }

    record EffectiveScope(String tenantId, List<RoleDataPermissions> roles, boolean tenantAdministrator) {
    }

    RoleDataPermissions get(String roleId);

    Options options(String roleId);

    RoleDataPermissions replace(String roleId, RoleDataPermissions request);

    EffectiveScope current();

    List<RoleDataPermissions> effectiveDataPermissions(String userId, String tenantId);

}
