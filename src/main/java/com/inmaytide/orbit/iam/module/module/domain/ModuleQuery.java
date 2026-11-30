package com.inmaytide.orbit.iam.module.module.domain;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * @author inmaytide
 * @since 2026/11/30
 */
@Data
@Schema(name = "功能模块查询参数")
public class ModuleQuery {

    @Schema(description = "关键字")
    private String keywords;

    @Schema(description = "状态: 1启用, 0禁用")
    private Integer status;

}
