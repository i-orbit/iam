package com.inmaytide.orbit.iam.module.module.domain;

import com.inmaytide.orbit.framework.core.domain.ValidationGroups.Update;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.groups.Default;
import lombok.Data;

/**
 * @author inmaytide
 * @since 2026/11/30
 */
@Data
@Schema(name = "创建或修改功能模块请求")
public class CreateOrUpdateModuleRequest {

    @NotBlank(groups = Update.class)
    @Schema(description = "主键标识")
    private String id;

    @NotBlank(groups = {Default.class, Update.class})
    @Schema(description = "模块编码")
    private String code;

    @NotBlank(groups = {Default.class, Update.class})
    @Schema(description = "模块名称")
    private String name;

    @Schema(description = "模块描述")
    private String description;

    @Min(value = 0, groups = {Default.class, Update.class})
    @Max(value = 1, groups = {Default.class, Update.class})
    @Schema(description = "是否为系统基础功能: 1是, 0否")
    private Integer systemBasic;

    @Schema(description = "状态: 1启用, 0禁用")
    private Integer status = 1;

    @Schema(description = "排序字段")
    private Integer showOrder = 0;

}
