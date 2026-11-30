package com.inmaytide.orbit.iam.module.menu.domain;

import com.baomidou.mybatisplus.annotation.TableName;
import com.inmaytide.orbit.framework.core.domain.TombstoneEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 功能菜单。
 *
 * @author inmaytide
 * @since 2026/11/30
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("t_menu")
public class Menu extends TombstoneEntity {

    private String tenantId;

    private String parentId;

    private MenuType type;

    private String code;

    private String name;

    private String path;

    private String component;

    private String icon;

    private String moduleCode;

    private Integer visible = 1;

    private Integer status = 1;

    private Integer showOrder = 0;

}
