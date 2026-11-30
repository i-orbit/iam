package com.inmaytide.orbit.iam.module.role.domain;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 角色与菜单关联。
 *
 * @author inmaytide
 * @since 2026/11/30
 */
@Data
@TableName("t_role_menu")
public class RoleMenu implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private String roleId;

    private String menuId;

}
