package com.inmaytide.orbit.iam.module.menu.domain;

import com.baomidou.mybatisplus.annotation.TableName;
import com.inmaytide.orbit.framework.core.domain.TombstoneEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 系统级标准功能菜单，用于租户开通功能模块时派生普通业务菜单。
 *
 * @author inmaytide
 * @since 2026/12/03
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("t_standard_menu")
public class StandardMenu extends TombstoneEntity {

    private String moduleCode;

    private String parentId;

    private String code;

    private String name;

    private String path;

    /**
     * 打开方式: _blank=新窗口, _self=当前窗口。
     */
    private String target;

    private String component;

    private String icon;

    private Integer visible = 1;

    private Integer status = 1;

    private Integer showOrder = 0;

}
