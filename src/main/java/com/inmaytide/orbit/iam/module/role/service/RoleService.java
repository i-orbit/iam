package com.inmaytide.orbit.iam.module.role.service;

import com.inmaytide.orbit.framework.core.domain.dto.PageResult;
import com.inmaytide.orbit.framework.core.domain.dto.AffectedResult;
import com.inmaytide.orbit.iam.module.role.domain.SaveRoleRequest;
import com.inmaytide.orbit.iam.module.role.domain.RoleQuery;
import com.inmaytide.orbit.iam.module.role.domain.RoleVO;

import java.util.List;
import java.util.Optional;

/**
 * @author inmaytide
 * @since 2026/11/25
 */
public interface RoleService {

    String RESOURCE_TYPE = "Role";

    PageResult<RoleVO> pagination(RoleQuery query);

    Optional<RoleVO> get(String id);

    /** Creates a tenant role when id is null, or updates the supplied role, and returns it. */
    RoleVO save(String id, SaveRoleRequest request);

    /** Deletes an unassigned tenant role and returns the affected count. */
    AffectedResult delete(String id);

    List<String> menuIds(String roleId);

    List<String> replaceMenus(String roleId, List<String> menuIds);

}
