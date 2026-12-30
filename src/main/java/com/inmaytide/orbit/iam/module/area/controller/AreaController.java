package com.inmaytide.orbit.iam.module.area.controller;

import com.inmaytide.orbit.iam.constants.BusinessType;
import com.inmaytide.orbit.framework.core.domain.dto.AffectedResult;
import com.inmaytide.orbit.framework.core.domain.dto.PageQuery;
import com.inmaytide.orbit.framework.core.domain.dto.PageResult;
import com.inmaytide.orbit.framework.log.OperationType;
import com.inmaytide.orbit.framework.log.annotation.OperationLog;
import com.inmaytide.orbit.iam.module.area.domain.AreaType;
import com.inmaytide.orbit.iam.module.area.domain.AreaVO;
import com.inmaytide.orbit.iam.module.area.domain.SaveAreaRequest;
import com.inmaytide.orbit.iam.module.area.service.AreaService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

@RestController
@Tag(name = "区域管理")
@PreAuthorize("hasAnyRole('SUPER_ADMIN','TENANT_ADMIN')")
@RequiredArgsConstructor
public class AreaController {

    private final AreaService service;

    @GetMapping("/api/areas")
    @Operation(summary = "分页查询区域")
    public PageResult<AreaVO> pagination(@ModelAttribute PageQuery query,
                                         @RequestParam(required = false) String tenantId,
                                         @RequestParam(required = false) String organizationId,
                                         @RequestParam(required = false) String parentId,
                                         @RequestParam(required = false) AreaType type) {
        return service.pagination(query, tenantId, organizationId, parentId, type);
    }

    @GetMapping("/api/organizations/{id}/managed-areas")
    @Operation(summary = "分页查询组织管理的区域")
    public PageResult<AreaVO> managedAreas(@PathVariable String id, @ModelAttribute PageQuery query) {
        return service.pagination(query, null, id, null, null);
    }

    @GetMapping("/api/areas/{id}")
    @Operation(summary = "查询区域详情")
    public AreaVO get(@PathVariable String id) {
        return service.get(id);
    }

    @PostMapping("/api/areas")
    @Operation(summary = "创建区域")
    @OperationLog(operationType = OperationType.CREATE, businessType = BusinessType.Codes.AREA)
    public AreaVO create(@RequestBody @Validated SaveAreaRequest request) {
        return service.create(request);
    }

    @PutMapping("/api/areas/{id}")
    @Operation(summary = "更新区域信息、父级区域及所属组织")
    @OperationLog(operationType = OperationType.UPDATE, businessType = BusinessType.Codes.AREA)
    public AreaVO update(@PathVariable String id, @RequestBody @Validated SaveAreaRequest request) {
        return service.update(id, request);
    }

    @DeleteMapping("/api/areas/{id}")
    @Operation(summary = "删除区域")
    @OperationLog(operationType = OperationType.DELETE, businessType = BusinessType.Codes.AREA)
    public AffectedResult delete(@PathVariable String id) {
        return service.delete(id);
    }
}
