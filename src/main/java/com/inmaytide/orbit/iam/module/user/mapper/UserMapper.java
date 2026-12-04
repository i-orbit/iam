package com.inmaytide.orbit.iam.module.user.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.inmaytide.orbit.framework.core.domain.dto.EntityReference;
import com.inmaytide.orbit.iam.module.user.domain.User;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * @author inmaytide
 * @since 2026/7/7
 */
@Mapper
public interface UserMapper extends BaseMapper<User> {

    @Select("""
            select o.id, o.name
            from t_user_organization uo
            join t_organization o on o.id = uo.organization_id and o.deleted = 0 and o.status = 1
            where uo.user_id = #{userId}
            order by uo.defaulted desc, uo.show_order asc, o.name asc
            """)
    List<EntityReference> findOrganizationsByUserId(@Param("userId") String userId);

}
