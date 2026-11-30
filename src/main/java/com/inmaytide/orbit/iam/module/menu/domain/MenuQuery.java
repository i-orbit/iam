package com.inmaytide.orbit.iam.module.menu.domain;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * @author inmaytide
 * @since 2026/11/30
 */
@Data
@Schema(name = "菜单查询参数")
public class MenuQuery {

    @Schema(description = "关键字")
    private String keywords;

    @Schema(description = "功能模块编码")
    private String moduleCode;

    @Schema(description = "菜单类型")
    private MenuType type;

}
