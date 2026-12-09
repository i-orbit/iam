package com.inmaytide.orbit.iam.module.tenant.domain;

import com.baomidou.mybatisplus.annotation.TableName;
import com.inmaytide.orbit.framework.core.domain.TombstoneEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 租户配额定义, 新增配额类型只需追加定义数据。
 *
 * @author inmaytide
 * @since 2026/12/09
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("t_tenant_quota_definition")
public class TenantQuotaDefinition extends TombstoneEntity {

    private String code;

    private String name;

    private String unit;

    private Integer status;

    private Integer showOrder;

}
