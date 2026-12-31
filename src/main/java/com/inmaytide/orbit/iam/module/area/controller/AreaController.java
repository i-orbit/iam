package com.inmaytide.orbit.iam.module.area.controller;

import com.inmaytide.orbit.framework.core.domain.dto.TreeNode;
import com.inmaytide.orbit.framework.security.SecurityUtils;
import com.inmaytide.orbit.iam.constants.BusinessType;
import com.inmaytide.orbit.framework.core.domain.dto.AffectedResult;
import com.inmaytide.orbit.framework.core.domain.dto.PageQuery;
import com.inmaytide.orbit.framework.core.domain.dto.PageResult;
import com.inmaytide.orbit.framework.log.OperationType;
import com.inmaytide.orbit.framework.log.annotation.OperationLog;
import com.inmaytide.orbit.iam.constants.AreaType;
import com.inmaytide.orbit.iam.module.area.domain.AreaVO;
import com.inmaytide.orbit.iam.module.area.domain.AreaSaveRequest;
import com.inmaytide.orbit.iam.module.area.service.AreaService;
import com.inmaytide.orbit.iam.module.organization.domain.OrganizationVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@Tag(name = "区域管理")
@PreAuthorize("hasAnyRole('SUPER_ADMIN','TENANT_ADMIN')")
@RequiredArgsConstructor
public class AreaController {

    private final AreaService service;

    @GetMapping("/api/areas/tree")
    @Operation(summary = "查询当前用户有权限的区域位置树")
    @OperationLog(operationType = OperationType.QUERY, businessType = BusinessType.Codes.ORGANIZATION)
    public List<TreeNode<AreaVO>> tree() {
        return service.tree();
    }

    @GetMapping("/api/areas/{id}")
    @Operation(summary = "查询区域详情")
    public AreaVO get(@PathVariable String id) {
        return service.get(id);
    }

    @PostMapping("/api/areas")
    @Operation(summary = "创建区域")
    @OperationLog(operationType = OperationType.CREATE, businessType = BusinessType.Codes.AREA)
    @PreAuthorize("hasAuthority('AREA_MANAGE') or hasRole('" + SecurityUtils.ROLE_TENANT_ADMIN + "')")
    public AreaVO create(@RequestBody @Validated AreaSaveRequest request) {
        return service.create(request);
    }

    @PutMapping("/api/areas/{id}")
    @Operation(summary = "更新区域信息、父级区域及所属组织")
    @PreAuthorize("hasAuthority('AREA_MANAGE') or hasRole('" + SecurityUtils.ROLE_TENANT_ADMIN + "')")
    @OperationLog(operationType = OperationType.UPDATE, businessType = BusinessType.Codes.AREA)
    public AreaVO update(@PathVariable String id, @RequestBody @Validated AreaSaveRequest request) {
        return service.update(id, request);
    }

    @DeleteMapping("/api/areas/{id}")
    @Operation(summary = "删除区域")
    @PreAuthorize("hasAuthority('AREA_MANAGE') or hasRole('" + SecurityUtils.ROLE_TENANT_ADMIN + "')")
    @OperationLog(operationType = OperationType.DELETE, businessType = BusinessType.Codes.AREA)
    public AffectedResult delete(@PathVariable String id) {
        return service.delete(id);
    }
}
