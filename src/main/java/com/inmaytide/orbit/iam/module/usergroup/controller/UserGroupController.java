package com.inmaytide.orbit.iam.module.usergroup.controller;

import com.inmaytide.orbit.iam.constants.BusinessType;
import com.inmaytide.orbit.framework.core.domain.dto.AffectedResult;
import com.inmaytide.orbit.framework.core.domain.dto.PageQuery;
import com.inmaytide.orbit.framework.core.domain.dto.PageResult;
import com.inmaytide.orbit.framework.log.OperationType;
import com.inmaytide.orbit.framework.log.annotation.OperationLog;
import com.inmaytide.orbit.iam.module.usergroup.domain.SaveUserGroupRequest;
import com.inmaytide.orbit.iam.module.usergroup.domain.UserGroupVO;
import com.inmaytide.orbit.iam.module.usergroup.domain.UserGroupVO.UserOption;
import com.inmaytide.orbit.iam.module.usergroup.service.UserGroupService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/user-groups")
@Tag(name = "用户组管理")
@PreAuthorize("hasRole('TENANT_ADMIN')")
@RequiredArgsConstructor
public class UserGroupController {
    private final UserGroupService service;

    @GetMapping
    public PageResult<UserGroupVO> list(@ModelAttribute PageQuery query,
                                        @RequestParam(required = false) String keywords) {
        return service.pagination(query, keywords);
    }

    @GetMapping("/user-options")
    public PageResult<UserOption> users(@ModelAttribute PageQuery query,
                                        @RequestParam(required = false) String keywords) {
        return service.userOptions(query, keywords);
    }

    @GetMapping("/{id}")
    public UserGroupVO get(@PathVariable String id) {
        return service.get(id);
    }

    @PostMapping
    @OperationLog(operationType = OperationType.CREATE, businessType = BusinessType.Codes.USER_GROUP)
    public UserGroupVO create(@Valid @RequestBody SaveUserGroupRequest request) {
        return service.create(request);
    }

    @PutMapping("/{id}")
    @OperationLog(operationType = OperationType.UPDATE, businessType = BusinessType.Codes.USER_GROUP)
    public UserGroupVO update(@PathVariable String id, @Valid @RequestBody SaveUserGroupRequest request) {
        return service.update(id, request);
    }

    @DeleteMapping("/{id}")
    @OperationLog(operationType = OperationType.DELETE, businessType = BusinessType.Codes.USER_GROUP)
    public AffectedResult delete(@PathVariable String id) {
        return service.delete(id);
    }
}
