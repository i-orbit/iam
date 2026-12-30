package com.inmaytide.orbit.iam.module.menu.controller;

import com.inmaytide.orbit.iam.constants.BusinessType;
import com.inmaytide.orbit.framework.core.domain.dto.AffectedResult;
import com.inmaytide.orbit.framework.core.domain.dto.TreeNode;
import com.inmaytide.orbit.framework.core.domain.ValidationGroups.Update;
import com.inmaytide.orbit.framework.log.OperationType;
import com.inmaytide.orbit.framework.log.annotation.OperationLog;
import com.inmaytide.orbit.framework.security.SecurityUtils;
import com.inmaytide.orbit.iam.module.menu.domain.CreateOrUpdateStandardMenuRequest;
import com.inmaytide.orbit.iam.module.menu.domain.StandardMenuVO;
import com.inmaytide.orbit.iam.module.menu.service.StandardMenuService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * @author inmaytide
 * @since 2026/12/03
 */
@RestController
@Tag(name = "标准功能菜单")
@RequestMapping("/api/standard-menus")
@RequiredArgsConstructor
public class StandardMenuController {

    private static final String SUPER_ADMIN_PERMISSION =
            "hasRole('" + SecurityUtils.ROLE_SUPER_ADMIN + "')";

    private final StandardMenuService service;

    @GetMapping("tree")
    @Operation(summary = "查询指定功能模块的标准菜单树")
    @OperationLog(operationType = OperationType.QUERY, businessType = BusinessType.Codes.STANDARD_MENU)
    @PreAuthorize(SUPER_ADMIN_PERMISSION)
    public List<TreeNode<StandardMenuVO>> tree(@RequestParam String moduleCode) {
        return service.tree(moduleCode);
    }

    @GetMapping("{id}")
    @Operation(summary = "查询指定标准菜单")
    @PreAuthorize(SUPER_ADMIN_PERMISSION)
    public StandardMenuVO get(@PathVariable String id) {
        return service.get(id);
    }

    @PostMapping
    @Operation(summary = "创建标准菜单")
    @OperationLog(operationType = OperationType.CREATE, businessType = BusinessType.Codes.STANDARD_MENU)
    @PreAuthorize(SUPER_ADMIN_PERMISSION)
    public StandardMenuVO create(@RequestBody @Validated CreateOrUpdateStandardMenuRequest request) {
        return service.create(request);
    }

    @PutMapping
    @Operation(summary = "修改标准菜单")
    @OperationLog(operationType = OperationType.UPDATE, businessType = BusinessType.Codes.STANDARD_MENU)
    @PreAuthorize(SUPER_ADMIN_PERMISSION)
    public StandardMenuVO update(
            @RequestBody @Validated(Update.class) CreateOrUpdateStandardMenuRequest request) {
        return service.update(request);
    }

    @DeleteMapping("{id}")
    @Operation(summary = "删除标准菜单")
    @OperationLog(operationType = OperationType.DELETE, businessType = BusinessType.Codes.STANDARD_MENU)
    @PreAuthorize(SUPER_ADMIN_PERMISSION)
    public AffectedResult delete(@PathVariable String id) {
        return service.delete(id);
    }

    @PostMapping("sync/{moduleCode}")
    @Operation(summary = "同步标准菜单到已开通该模块的租户")
    @OperationLog(operationType = OperationType.UPDATE, businessType = BusinessType.Codes.STANDARD_MENU)
    @PreAuthorize(SUPER_ADMIN_PERMISSION)
    public AffectedResult sync(@PathVariable String moduleCode) {
        return service.syncToTenants(moduleCode);
    }

}
