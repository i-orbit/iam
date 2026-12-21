package com.inmaytide.orbit.iam.module.user.repository;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.inmaytide.orbit.framework.core.domain.dto.EntitySummary;
import com.inmaytide.orbit.iam.module.user.domain.User;
import org.apache.ibatis.annotations.*;

import java.util.List;
import java.util.Set;

/**
 * @author inmaytide
 * @since 2026/7/7
 */
@Mapper
public interface UserRepository extends BaseMapper<User> {

    record Assignment(String id, String name, Integer defaulted) {}

    /** Returns the user's non-deleted positions in the requested tenant, default first. */
    @Select("""
            select p.id, p.name, up.defaulted from t_user_position up
            join t_position p on p.id = up.position_id and p.deleted = 0
            where up.user_id = #{userId} and p.tenant_id = #{tenantId}
            order by up.defaulted desc, p.name, p.id
            """)
    List<Assignment> findPositions(@Param("userId") String userId, @Param("tenantId") String tenantId);

    /** Clears assignments for the deleted user and returns the affected count. */
    @Delete("delete from t_user_position where user_id = #{userId}")
    int deletePositions(@Param("userId") String userId);

    @Select("""
            SELECT id FROM t_user
            WHERE deleted = 0 AND (username IN (#{phone}, #{email}) OR employee_number IN (#{phone}, #{email})
                OR phone IN (#{phone}, #{email}) OR email IN (#{phone}, #{email}))
            LIMIT 1 FOR UPDATE
            """)
    String lockConflictingLogin(@Param("phone") String phone, @Param("email") String email);

    @Insert("INSERT INTO t_user_role (user_id, role_id) VALUES (#{userId}, #{roleId})")
    int insertRole(@Param("userId") String userId, @Param("roleId") String roleId);

    /**
     * Returns roles currently assigned to the supplied user in the supplied tenant.
     */
    @Select("""
            select r.id, r.name from t_user_role ur
            join t_role r on r.id = ur.role_id and r.deleted = 0
            where ur.user_id = #{userId} and (r.tenant_id = #{tenantId}
                or (r.tenant_id is null and r.code = 'TENANT_ADMIN'))
            order by r.name, r.id
            """)
    List<EntitySummary> findRoles(@Param("userId") String userId, @Param("tenantId") String tenantId);

    /**
     * Deletes the supplied user's role links and returns the affected count.
     */
    @Delete("delete from t_user_role where user_id = #{userId}")
    int deleteRoles(@Param("userId") String userId);

    /**
     * Counts active groups led by the supplied user.
     */
    @Select("select count(*) from t_user_group where leader_id = #{userId} and deleted = 0")
    long countLedUserGroups(@Param("userId") String userId);

    /**
     * Removes group memberships for the supplied user and returns the affected count.
     */
    @Delete("delete from t_user_group_member where user_id = #{userId}")
    int deleteGroupMemberships(@Param("userId") String userId);

    String ACTIVE_USER_ROLES = """
            from t_user_role ur
            join t_role r on r.id = ur.role_id and r.deleted = 0 and r.status = 1
            join t_user u on u.id = ur.user_id and u.deleted = 0 and u.status in (0, 1, 2, 3)
                and (u.tenant_id = r.tenant_id
                    or (u.tenant_id is not null and r.tenant_id is null and r.code = 'TENANT_ADMIN'))
            """;

    @Select("select distinct r.code " + ACTIVE_USER_ROLES + """
            where u.id = #{userId} and u.tenant_id = #{tenantId}
                and r.code is not null and r.code <> ''
            order by r.code
            """)
    Set<String> findRoleCodes(@Param("userId") String userId, @Param("tenantId") String tenantId);

    @Select("select distinct p.code " + ACTIVE_USER_ROLES + """
            join t_role_permission rp on rp.role_id = r.id
            join t_permission p on p.id = rp.permission_id and p.deleted = 0 and p.status = 1
            where u.id = #{userId} and u.tenant_id = #{tenantId}
                and r.tenant_id = u.tenant_id and p.code is not null and p.code <> ''
            order by p.code
            """)
    Set<String> findPermissionCodes(@Param("userId") String userId, @Param("tenantId") String tenantId);

    @Select("""
            select o.id, o.name
            from t_user_organization uo
            join t_organization o on o.id = uo.organization_id and o.deleted = 0 and o.status = 1
            where uo.user_id = #{userId}
            order by uo.defaulted desc, uo.show_order asc, o.name asc
            """)
    List<EntitySummary> findOrganizationsByUserId(@Param("userId") String userId);

}
