package com.inmaytide.orbit.iam.module.position.domain;

import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import com.inmaytide.orbit.framework.core.domain.TombstoneEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("t_position")
public class Position extends TombstoneEntity {

    @TableField(updateStrategy = FieldStrategy.NEVER)
    private String tenantId;

    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String organizationId;
    private String code;

    private String name;

    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String responsibilities;

    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String description;

}
