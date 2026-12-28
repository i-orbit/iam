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
public enum ErrorCode implements com.inmaytide.orbit.framework.core.exception.ErrorCodeDescriptor {

    USER_NOT_FOUND(HttpStatus.NOT_FOUND, "user_not_found", "未找到指定的用户信息"),
    USER_PASSWORD_INCORRECT(HttpStatus.BAD_REQUEST, "user_password_incorrect", "原密码不正确"),
    USER_PASSWORD_INVALID(HttpStatus.BAD_REQUEST, "user_password_invalid", "新密码不符合要求"),
    ORGANIZATION_NOT_FOUND(HttpStatus.NOT_FOUND, "organization_not_found", "未找到指定的组织"),
    AREA_NOT_FOUND(HttpStatus.NOT_FOUND, "area_not_found", "未找到指定的区域"),
    AREA_ORGANIZATION_TENANT_MISMATCH(HttpStatus.BAD_REQUEST, "area_organization_tenant_mismatch", "区域与组织必须属于同一租户"),
    AREA_TENANT_IMMUTABLE(HttpStatus.BAD_REQUEST, "area_tenant_immutable", "区域所属租户不允许修改"),
    AREA_PARENT_INVALID(HttpStatus.BAD_REQUEST, "area_parent_invalid", "父级区域不存在、属于其他租户或会形成循环"),
    AREA_HAS_CHILDREN(HttpStatus.CONFLICT, "area_has_children", "存在下级区域，无法删除"),
    AREA_VERSION_CONFLICT(HttpStatus.CONFLICT, "area_version_conflict", "区域已变更，请刷新后重试"),
    ROLE_DATA_PERMISSION_INVALID(HttpStatus.BAD_REQUEST, "role_data_permission_invalid", "存在无效、已停用或不属于该租户的组织或区域"),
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
    MENU_URL_REQUIRED(HttpStatus.BAD_REQUEST, "menu_url_required", "自定义菜单必须配置外部链接地址"),
    MENU_TARGET_INVALID(HttpStatus.BAD_REQUEST, "menu_target_invalid", "打开方式仅支持 _blank 或 _self"),
    STANDARD_MENU_NOT_FOUND(HttpStatus.NOT_FOUND, "standard_menu_not_found", "未找到指定的标准菜单"),
    STANDARD_MENU_CODE_DUPLICATED(HttpStatus.BAD_REQUEST, "standard_menu_code_duplicated", "标准菜单编码已存在"),
    STANDARD_MENU_PARENT_INVALID(HttpStatus.BAD_REQUEST, "standard_menu_parent_invalid", "父级标准菜单不合法"),
    STANDARD_MENU_HAS_CHILDREN(HttpStatus.BAD_REQUEST, "standard_menu_has_children", "存在子菜单，无法删除"),
    STANDARD_MENU_MODULE_IMMUTABLE(HttpStatus.BAD_REQUEST, "standard_menu_module_immutable", "标准菜单所属功能模块不允许修改"),
    MODULE_NOT_FOUND(HttpStatus.NOT_FOUND, "module_not_found", "未找到指定的功能模块"),
    MODULE_CODE_DUPLICATED(HttpStatus.BAD_REQUEST, "module_code_duplicated", "功能模块编码已存在"),
    MODULE_IN_USE(HttpStatus.BAD_REQUEST, "module_in_use", "功能模块已被菜单或租户使用，无法删除"),
    MODULE_NOT_ENABLED_FOR_TENANT(HttpStatus.BAD_REQUEST, "module_not_enabled_for_tenant", "租户未开通该功能模块");

    private final HttpStatus httpStatus;

    private final String code;

    private final String description;

}
