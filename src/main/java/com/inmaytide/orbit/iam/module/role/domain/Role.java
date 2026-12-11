package com.inmaytide.orbit.iam.module.role.domain;

import com.baomidou.mybatisplus.annotation.TableName;
import com.inmaytide.orbit.framework.core.domain.TombstoneEntity;
import com.inmaytide.orbit.framework.security.SecurityUtils;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * @author inmaytide
 * @since 2026/11/25
 */
@Data
@TableName("t_role")
@EqualsAndHashCode(callSuper = true)
public class Role extends TombstoneEntity {

    public static final String TENANT_ADMIN_ID = "019b019e7c407a3e9b62c4f817d05ea1";

    public boolean isSharedTenantAdministrator() {
        return getTenantId() == null && SecurityUtils.ROLE_TENANT_ADMIN.equals(getCode());
    }

    /** Tests whether a role code would grant a reserved system authority. */
    public static boolean isReservedCode(String code) {
        if (code == null) return false;
        String normalized = code.trim().toUpperCase(java.util.Locale.ROOT);
        if (normalized.startsWith("ROLE_")) normalized = normalized.substring(5);
        return java.util.Set.of(SecurityUtils.ROLE_TENANT_ADMIN, SecurityUtils.ROLE_SUPER_ADMIN,
                SecurityUtils.ROLE_ROBOT).contains(normalized);
    }

    @com.baomidou.mybatisplus.annotation.TableField(updateStrategy = com.baomidou.mybatisplus.annotation.FieldStrategy.ALWAYS)
    private String organizationId;

    private String tenantId;

    private String code;

    private String name;

    private String description;

    private Integer status;

    private Integer showOrder;

}
