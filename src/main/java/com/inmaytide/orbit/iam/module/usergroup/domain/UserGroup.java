package com.inmaytide.orbit.iam.module.usergroup.domain;

import com.baomidou.mybatisplus.annotation.TableName;
import com.inmaytide.orbit.framework.core.domain.TombstoneEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("t_user_group")
public class UserGroup extends TombstoneEntity {
    private String tenantId;
    private String name;
    private String description;
    private String purpose;
    private String leaderId;
}
