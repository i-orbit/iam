package com.inmaytide.orbit.iam.module.menu.domain;

import com.inmaytide.orbit.framework.core.domain.ValidationGroups.Update;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.groups.Default;
import lombok.Data;

/**
 * @author inmaytide
 * @since 2026/11/30
 */
@Data
@Schema(name = "创建或修改菜单请求")
public class CreateOrUpdateMenuRequest {

    @NotBlank(groups = Update.class)
    @Schema(description = "主键标识")
    private String id;

    @Schema(description = "父级菜单ID")
    private String parentId;

    @Schema(description = "菜单类型: ADMIN/NORMAL/CUSTOM, 由服务端按当前用户范围校验")
    private MenuType type;

    @NotBlank(groups = {Default.class, Update.class})
    @Schema(description = "菜单编码")
    private String code;

    @NotBlank(groups = {Default.class, Update.class})
    @Schema(description = "菜单名称")
    private String name;

    @Schema(description = "前端路由地址, 自定义菜单为外部链接地址")
    private String path;

    @Schema(description = "打开方式: _blank=新窗口, _self=当前窗口")
    private String target;

    @Schema(description = "前端组件")
    private String component;

    @Schema(description = "菜单图标")
    private String icon;

    @Schema(description = "所属功能模块编码, 正常菜单必填")
    private String moduleCode;

    @Schema(description = "是否显示: 1显示, 0隐藏")
    private Integer visible = 1;

    @Schema(description = "状态: 1启用, 0禁用")
    private Integer status = 1;

    @Schema(description = "排序字段")
    private Integer showOrder = 0;

}
