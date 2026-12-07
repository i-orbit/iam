package com.inmaytide.orbit.iam.module.role.controller;

import com.inmaytide.orbit.framework.log.OperationType;
import com.inmaytide.orbit.framework.log.annotation.OperationLog;
import com.inmaytide.orbit.iam.module.role.domain.RoleDataPermissions;
import com.inmaytide.orbit.iam.module.role.service.RoleDataPermissionService;
import com.inmaytide.orbit.iam.module.role.service.RoleService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@Tag(name = "角色数据权限")
@RequiredArgsConstructor
public class RoleDataPermissionController {

    private static final String MANAGE = "hasAnyRole('SUPER_ADMIN','TENANT_ADMIN')";

    private final RoleDataPermissionService service;

    @GetMapping("/api/roles/{id}/data-permissions")
    @Operation(summary = "查询角色已配置的组织和区域权限")
    @PreAuthorize(MANAGE)
    public RoleDataPermissions get(@PathVariable String id) {
        return service.get(id);
    }

    @GetMapping("/api/roles/{id}/data-permissions/options")
    @Operation(summary = "查询角色所属租户中可授权的组织和区域")
    @PreAuthorize(MANAGE)
    public RoleDataPermissionService.Options options(@PathVariable String id) {
        return service.options(id);
    }

    @PutMapping("/api/roles/{id}/data-permissions")
    @Operation(summary = "替换角色的组织和区域权限")
    @OperationLog(operationType = OperationType.UPDATE, resourceType = RoleService.RESOURCE_TYPE)
    @PreAuthorize(MANAGE)
    public RoleDataPermissions replace(@PathVariable String id, @Valid @RequestBody RoleDataPermissions request) {
        return service.replace(id, request);
    }

    @GetMapping("/api/data-permissions/current")
    @Operation(summary = "查询当前登录用户按角色生效的数据权限")
    public RoleDataPermissionService.EffectiveScope current() {
        return service.current();
    }
}
