package com.inmaytide.orbit.iam.module.tenant.domain;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * @author inmaytide
 * @since 2026/12/09
 */
@Data
@Schema(name = "租户配额定义")
public class TenantQuotaDefinitionVO {

    @Schema(description = "配额编码")
    private String code;

    @Schema(description = "配额名称")
    private String name;

    @Schema(description = "计量单位")
    private String unit;

    @Schema(description = "排序")
    private Integer showOrder;

}
