package com.inmaytide.orbit.iam.module.menu.domain;

/**
 * 菜单类型。
 *
 * @author inmaytide
 * @since 2026/11/30
 */
public enum MenuType {

    /**
     * 后台管理菜单，仅超级管理员可见，用于基础配置。
     */
    ADMIN,

    /**
     * 正常业务菜单，按租户隔离，由租户管理员维护。
     */
    NORMAL,

    /**
     * 自定义菜单，按租户隔离，由租户管理员维护，通常用于嵌入第三方系统入口。
     */
    CUSTOM

}
