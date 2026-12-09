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

    private String tenantId;

    private String code;

    private String name;

    private String description;

    private Integer status;

    private Integer showOrder;

}
