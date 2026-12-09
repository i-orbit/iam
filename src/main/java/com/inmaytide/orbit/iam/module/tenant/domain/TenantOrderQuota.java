package com.inmaytide.orbit.iam.module.tenant.domain;

import com.baomidou.mybatisplus.annotation.TableName;
import com.inmaytide.orbit.framework.core.domain.AuditableEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 租户订单配额, 空值表示不限。
 *
 * @author inmaytide
 * @since 2026/12/09
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("t_tenant_order_quota")
public class TenantOrderQuota extends AuditableEntity {

    private String orderId;

    private String quotaCode;

    private Long quotaValue;

}
