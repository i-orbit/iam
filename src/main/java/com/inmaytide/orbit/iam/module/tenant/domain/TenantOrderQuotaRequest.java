package com.inmaytide.orbit.iam.module.tenant.domain;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * @author inmaytide
 * @since 2026/12/09
 */
@Data
@Schema(name = "租户订单配额请求实体")
public class TenantOrderQuotaRequest {

    @NotBlank
    @Schema(description = "配额编码")
    private String quotaCode;

    @Min(0)
    @Schema(description = "配额值, 空表示不限")
    private Long quotaValue;

}
