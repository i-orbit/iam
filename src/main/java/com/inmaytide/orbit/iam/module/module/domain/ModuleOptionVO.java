package com.inmaytide.orbit.iam.module.module.domain;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * @author inmaytide
 * @since 2026/11/30
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(name = "功能模块选项")
public class ModuleOptionVO {

    @Schema(description = "模块编码")
    private String code;

    @Schema(description = "模块名称")
    private String name;

}
