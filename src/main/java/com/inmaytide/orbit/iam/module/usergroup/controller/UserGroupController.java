package com.inmaytide.orbit.iam.module.usergroup.controller;

import com.inmaytide.orbit.framework.core.domain.dto.AffectedResult;
import com.inmaytide.orbit.framework.core.domain.dto.PageQuery;
import com.inmaytide.orbit.framework.core.domain.dto.PageResult;
import com.inmaytide.orbit.framework.core.exception.ProblemDetailsException;
import com.inmaytide.orbit.framework.log.OperationType;
import com.inmaytide.orbit.framework.log.annotation.OperationLog;
import com.inmaytide.orbit.framework.security.SecurityUtils;
import com.inmaytide.orbit.framework.security.configuration.SecurityErrorCode;
import com.inmaytide.orbit.iam.constants.BusinessType;
import com.inmaytide.orbit.iam.module.tenant.support.TenantScope;
import com.inmaytide.orbit.iam.module.usergroup.domain.UserGroupSaveRequest;
import com.inmaytide.orbit.iam.module.usergroup.domain.UserGroupVO;
import com.inmaytide.orbit.iam.module.usergroup.service.UserGroupService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@Tag(name = "用户组管理")
@RequiredArgsConstructor
@RequestMapping("/api/user-groups")
public class UserGroupController {

    private final UserGroupService service;

    @GetMapping
    @Operation(summary = "查询用户组列表")
    public PageResult<UserGroupVO> list(@ModelAttribute PageQuery query) {
        return service.pagination(query);
    }

    @PostMapping
    @Operation(summary = "创建用户组")
    @OperationLog(operationType = OperationType.CREATE, businessType = BusinessType.Codes.USER_GROUP)
    @PreAuthorize("hasAuthority('USR_G_MANAGE') or hasRole('" + SecurityUtils.ROLE_TENANT_ADMIN + "')")
    public UserGroupVO create(@Valid @RequestBody UserGroupSaveRequest request) {
        return service.create(request);
    }

    @PutMapping("/{id}")
    @Operation(summary = "修改用户组")
    @OperationLog(operationType = OperationType.UPDATE, businessType = BusinessType.Codes.USER_GROUP)
    @PreAuthorize("hasAuthority('USR_G_MANAGE') or hasRole('" + SecurityUtils.ROLE_TENANT_ADMIN + "')")
    public UserGroupVO update(@PathVariable String id, @Valid @RequestBody UserGroupSaveRequest request) {
        return service.update(id, request);
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "删除指定用户组")
    @OperationLog(operationType = OperationType.DELETE, businessType = BusinessType.Codes.USER_GROUP)
    @PreAuthorize("hasAuthority('USR_G_MANAGE') or hasRole('" + SecurityUtils.ROLE_TENANT_ADMIN + "')")
    public AffectedResult delete(@PathVariable String id) {
        return service.delete(id);
    }

    @GetMapping("/{id}")
    @Operation(summary = "查询指定用户组详情")
    @OperationLog(operationType = OperationType.QUERY, businessType = BusinessType.Codes.USER_GROUP)
    public UserGroupVO get(@PathVariable String id) {
        return service.get(id);
    }

    /**
     * Returns only the authenticated caller's memberships in the active tenant.
     */
    @GetMapping("/current/ids")
    @Operation(summary = "查询当前用户所属用户组ID列表")
    @OperationLog(operationType = OperationType.QUERY, businessType = BusinessType.Codes.USER_GROUP)
    public List<String> listGroupIdsForCurrentUser() {
        String currentUserId = SecurityUtils.getCurrentAuthenticatedUserId().orElseThrow(() -> new ProblemDetailsException(SecurityErrorCode.AUTHENTICATION_REQUIRED));
        return service.listGroupIdsByUserId(TenantScope.requireCurrentTenantId(), currentUserId);
    }

}
