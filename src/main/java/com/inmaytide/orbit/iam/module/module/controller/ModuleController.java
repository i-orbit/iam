package com.inmaytide.orbit.iam.module.module.controller;

import com.inmaytide.orbit.iam.constants.BusinessType;
import com.inmaytide.orbit.framework.core.domain.ValidationGroups;
import com.inmaytide.orbit.framework.core.domain.dto.AffectedResult;
import com.inmaytide.orbit.framework.log.OperationType;
import com.inmaytide.orbit.framework.log.annotation.OperationLog;
import com.inmaytide.orbit.iam.module.module.domain.CreateOrUpdateModuleRequest;
import com.inmaytide.orbit.iam.module.module.domain.ModuleOptionVO;
import com.inmaytide.orbit.iam.module.module.domain.ModuleQuery;
import com.inmaytide.orbit.iam.module.module.domain.ModuleVO;
import com.inmaytide.orbit.iam.module.module.service.ModuleService;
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
@Tag(name = "功能模块管理")
@RequestMapping("/api/modules")
@RequiredArgsConstructor
@PreAuthorize("hasRole('SUPER_ADMIN')")
public class ModuleController {

    private final ModuleService service;

    @GetMapping
    @Operation(summary = "查询功能模块列表")
    @OperationLog(operationType = OperationType.QUERY, businessType = BusinessType.Codes.MODULE)
    public List<ModuleVO> list(@ModelAttribute ModuleQuery query) {
        return service.list(query);
    }

    @GetMapping("options")
    @Operation(summary = "查询启用的功能模块选项")
    public List<ModuleOptionVO> options() {
        return service.options();
    }

    @GetMapping("{id}")
    @Operation(summary = "查询指定功能模块详细信息")
    public ModuleVO get(@PathVariable String id) {
        return service.get(id);
    }

    @PostMapping
    @Operation(summary = "创建功能模块")
    @OperationLog(operationType = OperationType.CREATE, businessType = BusinessType.Codes.MODULE)
    public ModuleVO create(@RequestBody @Validated CreateOrUpdateModuleRequest request) {
        return service.create(request);
    }

    @PutMapping
    @Operation(summary = "修改功能模块")
    @OperationLog(operationType = OperationType.UPDATE, businessType = BusinessType.Codes.MODULE)
    public ModuleVO update(@RequestBody @Validated(ValidationGroups.Update.class) CreateOrUpdateModuleRequest request) {
        return service.update(request);
    }

    @DeleteMapping("{id}")
    @Operation(summary = "删除功能模块")
    @OperationLog(operationType = OperationType.DELETE, businessType = BusinessType.Codes.MODULE)
    public AffectedResult delete(@PathVariable String id) {
        return service.delete(id);
    }

}
