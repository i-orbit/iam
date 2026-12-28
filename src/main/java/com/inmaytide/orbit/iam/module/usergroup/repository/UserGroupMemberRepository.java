package com.inmaytide.orbit.iam.module.usergroup.repository;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.inmaytide.orbit.iam.module.usergroup.domain.UserGroupMember;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface UserGroupMemberRepository extends BaseMapper<UserGroupMember> {
    /** Returns live groups containing the supplied user within the specified tenant. */
    @Select("""
            SELECT g.id FROM t_user_group g JOIN t_user_group_member m ON m.group_id=g.id
            WHERE g.tenant_id=#{tenant} AND g.deleted=0 AND m.user_id=#{user}
            """)
    List<String> groupIds(@Param("tenant") String tenant, @Param("user") String user);
}
