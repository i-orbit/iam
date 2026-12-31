package com.inmaytide.orbit.iam.module.area.domain;

import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import com.inmaytide.orbit.framework.core.domain.TombstoneEntity;
import com.inmaytide.orbit.iam.constants.AreaType;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@TableName("t_area")
@EqualsAndHashCode(callSuper = true)
public class Area extends TombstoneEntity {

    @TableField(updateStrategy = FieldStrategy.NEVER)
    private String tenantId;

    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String organizationId;

    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String parentId;

    private AreaType type;

    private String code;

    private String name;

    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String address;

    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String description;

    private Integer showOrder;

}
