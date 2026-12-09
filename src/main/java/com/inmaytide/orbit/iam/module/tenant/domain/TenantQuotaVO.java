package com.inmaytide.orbit.iam.module.tenant.domain;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * @author inmaytide
 * @since 2026/12/09
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(name = "租户配额")
public class TenantQuotaVO {

    @Schema(description = "配额编码")
    private String code;

    @Schema(description = "配额名称")
    private String name;

    @Schema(description = "计量单位")
    private String unit;

    @Schema(description = "配额值, 空表示不限")
    private Long value;

}
