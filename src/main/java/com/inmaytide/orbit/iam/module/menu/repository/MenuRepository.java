package com.inmaytide.orbit.iam.module.menu.repository;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.inmaytide.orbit.iam.module.menu.domain.Menu;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * @author inmaytide
 * @since 2026/11/30
 */
@Mapper
public interface MenuRepository extends BaseMapper<Menu> {

    @Select("""
            select distinct rm.menu_id
            from t_user_role ur
            join t_role r on r.id = ur.role_id and r.status = 1 and r.deleted = 0
            join t_user u on u.id = ur.user_id and u.tenant_id = r.tenant_id and u.deleted = 0
            join t_role_menu rm on rm.role_id = ur.role_id
            join t_menu m on m.id = rm.menu_id and m.tenant_id = u.tenant_id and m.deleted = 0
            where ur.user_id = #{userId}
            """)
    List<String> findMenuIdsByUserId(@Param("userId") String userId);

}
