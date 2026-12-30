package com.inmaytide.orbit.iam.module.menu.controller;

import com.inmaytide.orbit.iam.constants.BusinessType;
import com.inmaytide.orbit.framework.core.domain.dto.AffectedResult;
import com.inmaytide.orbit.framework.core.domain.dto.TreeNode;
import com.inmaytide.orbit.framework.core.domain.ValidationGroups.Update;
import com.inmaytide.orbit.framework.log.OperationType;
import com.inmaytide.orbit.framework.log.annotation.OperationLog;
import com.inmaytide.orbit.iam.module.menu.domain.CreateOrUpdateMenuRequest;
import com.inmaytide.orbit.iam.module.menu.domain.MenuQuery;
import com.inmaytide.orbit.iam.module.menu.domain.MenuScopeVO;
import com.inmaytide.orbit.iam.module.menu.domain.MenuVO;
import com.inmaytide.orbit.iam.module.menu.domain.UpdateMenuStatusRequest;
import com.inmaytide.orbit.iam.module.menu.service.MenuService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * @author inmaytide
 * @since 2026/11/30
 */
@RestController
@Tag(name = "菜单管理")
@RequestMapping("/api/menus")
@RequiredArgsConstructor
public class MenuController {

    private static final String MENU_MANAGER = "hasAnyRole('SUPER_ADMIN','TENANT_ADMIN')";

    private final MenuService service;

    @GetMapping("scope")
    @Operation(summary = "查询当前用户可管理的菜单范围")
    @PreAuthorize(MENU_MANAGER)
    public MenuScopeVO managementScope() {
        return service.managementScope();
    }

    @GetMapping("tree")
    @Operation(summary = "查询菜单树")
    @OperationLog(operationType = OperationType.QUERY, businessType = BusinessType.Codes.MENU)
    @PreAuthorize(MENU_MANAGER)
    public List<TreeNode<MenuVO>> tree(@ModelAttribute MenuQuery query) {
        return service.tree(query);
    }

    @GetMapping("current")
    @Operation(summary = "查询当前用户的菜单树")
    public List<TreeNode<MenuVO>> current() {
        return service.current();
    }

    @GetMapping("{id}")
    @Operation(summary = "查询指定菜单详细信息")
    @PreAuthorize(MENU_MANAGER)
    public MenuVO get(@PathVariable String id) {
        return service.get(id);
    }

    @PostMapping
    @Operation(summary = "创建菜单")
    @OperationLog(operationType = OperationType.CREATE, businessType = BusinessType.Codes.MENU)
    @PreAuthorize(MENU_MANAGER)
    public MenuVO create(@RequestBody @Validated CreateOrUpdateMenuRequest request) {
        return service.create(request);
    }

    @PutMapping
    @Operation(summary = "修改菜单")
    @OperationLog(operationType = OperationType.UPDATE, businessType = BusinessType.Codes.MENU)
    @PreAuthorize(MENU_MANAGER)
    public MenuVO update(@RequestBody @Validated(Update.class) CreateOrUpdateMenuRequest request) {
        return service.update(request);
    }

    @DeleteMapping("{id}")
    @Operation(summary = "删除菜单")
    @OperationLog(operationType = OperationType.DELETE, businessType = BusinessType.Codes.MENU)
    @PreAuthorize(MENU_MANAGER)
    public AffectedResult delete(@PathVariable String id) {
        return service.delete(id);
    }

    @PutMapping("{id}/status")
    @Operation(summary = "启用/禁用菜单")
    @OperationLog(operationType = OperationType.UPDATE, businessType = BusinessType.Codes.MENU)
    @PreAuthorize(MENU_MANAGER)
    public MenuVO updateStatus(@PathVariable String id,
                               @RequestBody @Validated UpdateMenuStatusRequest request) {
        return service.updateStatus(id, request.getStatus());
    }

}
