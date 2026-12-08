package com.inmaytide.orbit.iam.module.usergroup.domain;

import com.baomidou.mybatisplus.annotation.TableName;
import com.inmaytide.orbit.framework.core.domain.Entity;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("t_user_group_member")
public class UserGroupMember extends Entity {
    private String groupId;
    private String userId;
}
