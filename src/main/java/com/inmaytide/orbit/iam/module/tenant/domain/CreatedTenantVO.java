package com.inmaytide.orbit.iam.module.tenant.domain;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.ToString;

@Data
@EqualsAndHashCode(callSuper = true)
@Schema(description = "新建租户及租户管理员初始凭据")
public class CreatedTenantVO extends TenantVO {

    @Schema(description = "租户管理员登录名")
    private String administratorUsername;

    @Schema(description = "租户管理员初始密码，仅创建时返回")
    @ToString.Exclude
    private String administratorInitialPassword;
}
