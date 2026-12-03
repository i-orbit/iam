package com.inmaytide.orbit.iam.module.menu.domain;

import com.inmaytide.orbit.framework.core.domain.Entity;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.util.ArrayList;
import java.util.List;

/**
 * @author inmaytide
 * @since 2026/11/30
 */
@Data
@Schema(name = "菜单信息")
@EqualsAndHashCode(callSuper = true)
public class MenuVO extends Entity {

    @Schema(description = "所属租户ID, 后台管理菜单为空")
    private String tenantId;

    @Schema(description = "父级菜单ID")
    private String parentId;

    @Schema(description = "菜单类型: ADMIN/NORMAL/CUSTOM")
    private MenuType type;

    @Schema(description = "菜单编码")
    private String code;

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

    @Schema(description = "所属功能模块编码")
    private String moduleCode;

    @Schema(description = "是否显示: 1显示, 0隐藏")
    private Integer visible;

    @Schema(description = "状态: 1启用, 0禁用")
    private Integer status;

    @Schema(description = "排序字段")
    private Integer showOrder;

}
