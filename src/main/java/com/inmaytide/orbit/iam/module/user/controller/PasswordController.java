package com.inmaytide.orbit.iam.module.user.controller;

import com.inmaytide.orbit.framework.core.domain.dto.AffectedResult;
import com.inmaytide.orbit.framework.log.OperationType;
import com.inmaytide.orbit.framework.log.annotation.OperationLog;
import com.inmaytide.orbit.iam.module.user.domain.UpdatePasswordRequest;
import com.inmaytide.orbit.iam.module.user.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * @author inmaytide
 * @since 2026/7/7
 */
@RestController
@Tag(name = "用户密码管理")
@RequestMapping("/api/users/passwords")
@RequiredArgsConstructor
public class PasswordController {

    private final UserService userService;

    @PutMapping("current")
    @Operation(summary = "修改当前用户密码")
    @OperationLog(operationType = OperationType.UPDATE, resourceType = UserService.RESOURCE_TYPE)
    public AffectedResult updateCurrentPassword(
            @RequestBody @Validated UpdatePasswordRequest request) {
        return userService.updateCurrentPassword(request);
    }

}
