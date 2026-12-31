package com.inmaytide.orbit.iam.module.usergroup.domain;

import com.baomidou.mybatisplus.annotation.TableName;
import com.inmaytide.orbit.framework.core.domain.Entity;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@TableName("t_user_group_member")
@EqualsAndHashCode(callSuper = true)
public class UserGroupMember extends Entity {

    private String groupId;

    private String userId;

}
