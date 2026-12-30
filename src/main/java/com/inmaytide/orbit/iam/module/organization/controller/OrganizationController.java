package com.inmaytide.orbit.iam.module.organization.controller;

import com.inmaytide.orbit.iam.constants.BusinessType;
import com.inmaytide.orbit.framework.core.domain.dto.AffectedResult;
import com.inmaytide.orbit.framework.core.domain.dto.TreeNode;
import com.inmaytide.orbit.framework.log.OperationType;
import com.inmaytide.orbit.framework.log.annotation.OperationLog;
import com.inmaytide.orbit.framework.security.SecurityUtils;
import com.inmaytide.orbit.iam.module.organization.domain.OrganizationSaveRequest;
import com.inmaytide.orbit.iam.module.organization.domain.OrganizationVO;
import com.inmaytide.orbit.iam.module.organization.service.OrganizationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/organizations")
@Tag(name = "组织管理")
public class OrganizationController {

    private final OrganizationService service;

    @GetMapping("/tree")
    @Operation(summary = "查询当前用户有权限的组织树")
    @OperationLog(operationType = OperationType.QUERY, businessType = BusinessType.Codes.ORGANIZATION)
    public List<TreeNode<OrganizationVO>> tree() {
        return service.tree();
    }

    @GetMapping("/{id}")
    @Operation(summary = "根据ID查询指定组织信息")
    @OperationLog(operationType = OperationType.QUERY, businessType = BusinessType.Codes.ORGANIZATION)
    public OrganizationVO get(@PathVariable String id) {
        return service.get(id);
    }

    @PostMapping
    @Operation(summary = "创建组织信息")
    @OperationLog(operationType = OperationType.CREATE, businessType = BusinessType.Codes.ORGANIZATION, retainRequestBody = true, retainResponseBody = true)
    @PreAuthorize("hasAuthority('ORG_MANAGE') or hasRole('" + SecurityUtils.ROLE_TENANT_ADMIN + "')")
    public OrganizationVO create(@RequestBody @Valid OrganizationSaveRequest request) {
        return service.create(request);
    }

    @PutMapping("/{id}")
    @Operation(summary = "修改组织信息")
    @OperationLog(operationType = OperationType.UPDATE, businessType = BusinessType.Codes.ORGANIZATION, retainRequestBody = true, retainResponseBody = true)
    @PreAuthorize("hasAuthority('ORG_MANAGE') or hasRole('" + SecurityUtils.ROLE_TENANT_ADMIN + "')")
    public OrganizationVO update(@PathVariable String id, @RequestBody @Valid OrganizationSaveRequest request) {
        return service.update(id, request);
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "根据ID删除指定组织信息")
    @OperationLog(operationType = OperationType.DELETE, businessType = BusinessType.Codes.ORGANIZATION)
    @PreAuthorize("hasAuthority('ORG_MANAGE') or hasRole('" + SecurityUtils.ROLE_TENANT_ADMIN + "')")
    public AffectedResult delete(@PathVariable String id) {
        return service.delete(id);
    }

}
