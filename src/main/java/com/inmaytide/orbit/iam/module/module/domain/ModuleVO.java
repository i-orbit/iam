package com.inmaytide.orbit.iam.module.module.domain;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.Instant;

/**
 * @author inmaytide
 * @since 2026/11/30
 */
@Data
@Schema(name = "功能模块信息")
public class ModuleVO {

    @Schema(description = "主键标识")
    private String id;

    @Schema(description = "模块编码")
    private String code;

    @Schema(description = "模块名称")
    private String name;

    @Schema(description = "模块描述")
    private String description;

    @Schema(description = "是否为系统基础功能: 1是, 0否")
    private Integer systemBasic;

    @Schema(description = "状态: 1启用, 0禁用")
    private Integer status;

    @Schema(description = "排序字段")
    private Integer showOrder;

    @Schema(description = "创建时间")
    private Instant createdAt;

}
