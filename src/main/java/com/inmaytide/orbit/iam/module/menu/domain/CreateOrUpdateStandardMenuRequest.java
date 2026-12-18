package com.inmaytide.orbit.iam.module.menu.domain;

import com.inmaytide.orbit.framework.core.domain.ValidationGroups.Update;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.groups.Default;
import lombok.Data;

/**
 * @author inmaytide
 * @since 2026/12/03
 */
@Data
@Schema(name = "创建或修改标准菜单请求")
public class CreateOrUpdateStandardMenuRequest {

    @NotBlank(groups = Update.class)
    @Schema(description = "主键标识")
    private String id;

    @NotBlank(groups = {Default.class, Update.class})
    @Schema(description = "所属功能模块编码")
    private String moduleCode;

    @Schema(description = "父级标准菜单ID")
    private String parentId;

    @NotBlank(groups = {Default.class, Update.class})
    @Schema(description = "菜单编码, 全局唯一")
    private String code;

    @NotBlank(groups = {Default.class, Update.class})
    @Schema(description = "菜单名称")
    private String name;

    @Schema(description = "前端路由地址")
    private String path;

    @Schema(description = "打开方式: _blank=新窗口, _self=当前窗口")
    private String target;

    @Schema(description = "前端组件")
    private String component;

    @Schema(description = "菜单图标")
    private String icon;

    @Schema(description = "是否显示: 1显示, 0隐藏")
    private Integer visible = 1;

    @Schema(description = "状态: 1启用, 0禁用")
    private Integer status = 1;

    @Schema(description = "排序字段")
    private Integer showOrder = 0;

}
