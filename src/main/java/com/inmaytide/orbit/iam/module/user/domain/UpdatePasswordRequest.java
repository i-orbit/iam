package com.inmaytide.orbit.iam.module.user.domain;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * @author inmaytide
 * @since 2026/7/7
 */
@Data
@Schema(name = "修改密码请求实体")
public class UpdatePasswordRequest {

    @NotBlank
    @Schema(description = "原密码, RSA 加密")
    private String oldPassword;

    @NotBlank
    @Schema(description = "新密码, RSA 加密")
    private String newPassword;

}
