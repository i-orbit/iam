package com.inmaytide.orbit.iam.constants;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

/**
 * iam 服务业务错误码。
 *
 * @author inmaytide
 * @since 2026/11/26
 */
@Getter
@RequiredArgsConstructor
public enum ErrorCode implements com.inmaytide.orbit.framework.core.exception.ErrorCode {

    USER_NOT_FOUND(HttpStatus.NOT_FOUND, "user_not_found", "未找到指定的用户信息"),
    ROLE_NOT_FOUND(HttpStatus.NOT_FOUND, "role_notFound", "未找到指定的角色信息"),
    TENANT_NOT_FOUND(HttpStatus.NOT_FOUND, "tenant_not_found", "未找到指定的租户信息"),
    TENANT_ORDER_NOT_FOUND(HttpStatus.NOT_FOUND, "tenant_order_not_found", "未找到指定的租户订单"),
    MENU_NOT_FOUND(HttpStatus.NOT_FOUND, "menu_not_found", "未找到指定的菜单"),
    MENU_CODE_DUPLICATED(HttpStatus.BAD_REQUEST, "menu_code_duplicated", "同级菜单编码已存在"),
    MENU_PARENT_NOT_FOUND(HttpStatus.BAD_REQUEST, "menu_parent_not_found", "父级菜单不存在"),
    MENU_PARENT_INVALID(HttpStatus.BAD_REQUEST, "menu_parent_invalid", "父级菜单不合法"),
    MENU_HAS_CHILDREN(HttpStatus.BAD_REQUEST, "menu_has_children", "存在子菜单，无法删除"),
    MENU_BUILT_IN(HttpStatus.BAD_REQUEST, "menu_built_in", "内置菜单不允许删除"),
    MENU_MODULE_REQUIRED(HttpStatus.BAD_REQUEST, "menu_module_required", "正常菜单必须关联功能模块"),
    MODULE_NOT_FOUND(HttpStatus.NOT_FOUND, "module_not_found", "未找到指定的功能模块"),
    MODULE_CODE_DUPLICATED(HttpStatus.BAD_REQUEST, "module_code_duplicated", "功能模块编码已存在"),
    MODULE_IN_USE(HttpStatus.BAD_REQUEST, "module_in_use", "功能模块已被菜单或租户使用，无法删除"),
    MODULE_NOT_ENABLED_FOR_TENANT(HttpStatus.BAD_REQUEST, "module_not_enabled_for_tenant", "租户未开通该功能模块");

    private final HttpStatus httpStatus;

    private final String code;

    private final String description;

}
