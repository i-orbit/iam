package com.inmaytide.orbit.iam.module.menu.service;

import com.inmaytide.orbit.framework.core.domain.dto.AffectedResult;
import com.inmaytide.orbit.framework.core.domain.dto.TreeNode;
import com.inmaytide.orbit.iam.module.menu.domain.CreateOrUpdateMenuRequest;
import com.inmaytide.orbit.iam.module.menu.domain.MenuQuery;
import com.inmaytide.orbit.iam.module.menu.domain.MenuScopeVO;
import com.inmaytide.orbit.iam.module.menu.domain.MenuVO;

import java.util.List;

/**
 * @author inmaytide
 * @since 2026/11/30
 */
public interface MenuService {

    String RESOURCE_TYPE = "Menu";

    MenuScopeVO managementScope();

    List<TreeNode<MenuVO>> tree(MenuQuery query);

    MenuVO get(String id);

    MenuVO create(CreateOrUpdateMenuRequest request);

    MenuVO update(CreateOrUpdateMenuRequest request);

    AffectedResult delete(String id);

    MenuVO updateStatus(String id, Integer status);

    List<TreeNode<MenuVO>> current();

}
