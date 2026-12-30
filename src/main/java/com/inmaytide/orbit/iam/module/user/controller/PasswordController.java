package com.inmaytide.orbit.iam.module.user.controller;

import com.inmaytide.orbit.iam.constants.BusinessType;
import com.inmaytide.orbit.framework.core.domain.dto.AffectedResult;
import com.inmaytide.orbit.framework.log.OperationType;
import com.inmaytide.orbit.framework.log.annotation.OperationLog;
import com.inmaytide.orbit.iam.module.user.domain.UpdatePasswordRequest;
import com.inmaytide.orbit.iam.module.user.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PathVariable;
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

    /** Holds the temporary password only for the reset response. */
    public record ResetResult(String temporaryPassword) {
        /** Returns a redacted description for diagnostic output. */
        @Override
        public String toString() {
            return "ResetResult[REDACTED]";
        }
    }

    /** Returns a non-cacheable generated password for the selected managed account ID. */
    @PutMapping("{id}/reset")
    @PreAuthorize("hasRole('TENANT_ADMIN')")
    @OperationLog(operationType = OperationType.UPDATE, businessType = BusinessType.Codes.USER)
    public ResponseEntity<ResetResult> reset(@PathVariable String id) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(new ResetResult(userService.resetPassword(id)));
    }

    @PutMapping("current")
    @Operation(summary = "修改当前用户密码")
    @OperationLog(operationType = OperationType.UPDATE, businessType = BusinessType.Codes.USER)
    public AffectedResult updateCurrentPassword(@RequestBody @Validated UpdatePasswordRequest request) {
        return userService.updateCurrentPassword(request);
    }

}
