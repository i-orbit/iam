package com.inmaytide.orbit.iam.module.tenant.domain;

import com.baomidou.mybatisplus.annotation.TableName;
import com.inmaytide.orbit.framework.core.domain.AuditableEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 租户订单功能模块授权。
 *
 * @author inmaytide
 * @since 2026/12/09
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("t_tenant_order_module")
public class TenantOrderModule extends AuditableEntity {

    private String orderId;

    private String moduleCode;

}
