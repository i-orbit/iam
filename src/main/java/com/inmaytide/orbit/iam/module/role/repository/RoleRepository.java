package com.inmaytide.orbit.iam.module.role.repository;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.inmaytide.orbit.iam.module.role.domain.Role;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

/**
 * @author inmaytide
 * @since 2026/11/25
 */
@Mapper
public interface RoleRepository extends BaseMapper<Role> {

    /** Counts live users assigned to the supplied role. */
    @Select("select count(*) from t_user_role ur join t_user u on u.id = ur.user_id and u.deleted = 0 where ur.role_id = #{id}")
    long countAssignedUsers(String id);

}
