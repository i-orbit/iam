package com.inmaytide.orbit.iam.module.role.controller;

import com.inmaytide.orbit.framework.core.exception.ErrorCode;
import com.inmaytide.orbit.iam.constants.BusinessType;
import com.inmaytide.orbit.framework.core.domain.dto.PageResult;
import com.inmaytide.orbit.framework.core.exception.ProblemDetailsException;
import com.inmaytide.orbit.framework.log.OperationType;
import com.inmaytide.orbit.framework.log.annotation.OperationLog;
import com.inmaytide.orbit.iam.module.role.domain.RoleQuery;
import com.inmaytide.orbit.iam.module.role.domain.RoleVO;
import com.inmaytide.orbit.iam.module.role.domain.UpdateRoleMenusRequest;
import com.inmaytide.orbit.iam.module.role.service.RoleService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import jakarta.validation.Valid;
import com.inmaytide.orbit.framework.core.domain.dto.AffectedResult;
import com.inmaytide.orbit.iam.module.role.domain.SaveRoleRequest;

/**
 * @author inmaytide
 * @since 2026/11/25
 */
@RestController
@Tag(name = "角色管理")
@RequestMapping("/api/roles")
@RequiredArgsConstructor
public class RoleController {

    private final RoleService service;

    @GetMapping
    @Operation(summary = "查询当前用户所属租户的角色信息列表")
    @OperationLog(operationType = OperationType.QUERY, businessType = BusinessType.Codes.ROLE)
    public PageResult<RoleVO> pagination(@ModelAttribute RoleQuery query) {
        return service.pagination(query);
    }

    @GetMapping("{id}")
    @Operation(summary = "查询指定角色详细信息")
    @OperationLog(operationType = OperationType.QUERY, businessType = BusinessType.Codes.ROLE)
    public RoleVO get(@PathVariable String id) {
        return service.get(id)
                .orElseThrow(() -> new ProblemDetailsException(
                        ErrorCode.NOT_FOUND,
                        "未找到ID为[%s]的角色信息".formatted(id)));

    }

    /** Creates a tenant role from the submitted fields and returns its representation. */
    @PostMapping
    @PreAuthorize("hasRole('TENANT_ADMIN')")
    public RoleVO create(@RequestBody @Valid SaveRoleRequest request) {
        return service.save(null, request);
    }

    /** Updates the specified tenant role and returns its representation. */
    @PutMapping("{id}")
    @PreAuthorize("hasRole('TENANT_ADMIN')")
    public RoleVO update(@PathVariable String id, @RequestBody @Valid SaveRoleRequest request) {
        return service.save(id, request);
    }

    /** Removes the specified tenant role and returns the affected count. */
    @DeleteMapping("{id}")
    @PreAuthorize("hasRole('TENANT_ADMIN')")
    public AffectedResult delete(@PathVariable String id) {
        return service.delete(id);
    }

    @GetMapping("{id}/menus")
    @Operation(summary = "查询角色已授权的菜单ID列表")
    @PreAuthorize("hasRole('TENANT_ADMIN')")
    public List<String> menuIds(@PathVariable String id) {
        return service.menuIds(id);
    }

    @PutMapping("{id}/menus")
    @Operation(summary = "分配角色菜单")
    @OperationLog(operationType = OperationType.UPDATE, businessType = BusinessType.Codes.ROLE)
    @PreAuthorize("hasRole('TENANT_ADMIN')")
    public List<String> replaceMenus(@PathVariable String id,
                                     @RequestBody UpdateRoleMenusRequest request) {
        return service.replaceMenus(id, request.getMenuIds());
    }

}
