package com.inmaytide.orbit.iam.module.menu.service;

import com.inmaytide.orbit.framework.core.domain.dto.AffectedResult;
import com.inmaytide.orbit.framework.core.domain.dto.TreeNode;
import com.inmaytide.orbit.iam.module.menu.domain.CreateOrUpdateStandardMenuRequest;
import com.inmaytide.orbit.iam.module.menu.domain.StandardMenuVO;

import java.util.Collection;
import java.util.List;

/**
 * 系统级标准功能菜单。
 *
 * @author inmaytide
 * @since 2026/12/03
 */
public interface StandardMenuService {

    String RESOURCE_TYPE = "StandardMenu";

    List<TreeNode<StandardMenuVO>> tree(String moduleCode);

    StandardMenuVO get(String id);

    StandardMenuVO create(CreateOrUpdateStandardMenuRequest request);

    StandardMenuVO update(CreateOrUpdateStandardMenuRequest request);

    AffectedResult delete(String id);

    /**
     * 手动将指定模块的标准菜单同步到所有已开通该模块的租户。
     */
    AffectedResult syncToTenants(String moduleCode);

    void ensureBasicModuleMenus(String moduleCode);

    /**
     * 租户开通模块后，按编码补齐缺失的普通业务菜单。
     */
    void ensureTenantMenus(String tenantId, Collection<String> moduleCodes);

}
