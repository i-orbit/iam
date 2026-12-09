package com.inmaytide.orbit.iam.module.role.repository;

import com.inmaytide.orbit.framework.core.domain.dto.EntityReference;
import org.apache.ibatis.annotations.*;

import java.util.List;

@Mapper
public interface RoleDataPermissionRepository {

    record Grant(String roleId, String dimension, String targetId) {
    }

    @Select("""
            SELECT EXISTS (
                SELECT 1
                FROM t_user_role ur
                JOIN t_user u ON u.id = ur.user_id AND u.deleted = 0 AND u.status IN (0, 1, 2, 3)
                JOIN t_role r ON r.id = ur.role_id AND r.deleted = 0 AND r.status = 1
                WHERE u.id = #{userId} AND u.tenant_id = #{tenantId}
                  AND r.tenant_id IS NULL AND r.code = 'TENANT_ADMIN'
            )
            """)
    boolean isSharedTenantAdministrator(@Param("userId") String userId, @Param("tenantId") String tenantId);

    @Select("""
            select role_id as roleId, 'ORGANIZATION' as dimension, organization_id as targetId
            from t_role_organization where role_id = #{roleId}
            union all
            select role_id, 'AREA', area_id from t_role_area where role_id = #{roleId}
            order by dimension, targetId
            """)
    List<Grant> findByRoleId(@Param("roleId") String roleId);

    @Select("""
            with active_roles as (
                select r.id, r.tenant_id
                from t_user_role ur
                join t_role r on r.id = ur.role_id and r.status = 1 and r.deleted = 0
                join t_user u on u.id = ur.user_id and u.deleted = 0 and u.status in (0, 1, 2, 3)
                    and u.tenant_id = r.tenant_id
                where u.id = #{userId} and u.tenant_id = #{tenantId}
            )
            select r.id as roleId, 'ORGANIZATION' as dimension, o.id as targetId
            from active_roles r
            join t_role_organization p on p.role_id = r.id
            left join t_organization o on o.id = p.organization_id and o.tenant_id = r.tenant_id
                and o.deleted = 0 and o.status = 1
            union all
            select r.id, 'AREA', a.id
            from active_roles r
            join t_role_area p on p.role_id = r.id
            left join t_area a on a.id = p.area_id and a.tenant_id = r.tenant_id and a.deleted = 0
            """)
    List<Grant> findEffectiveGrants(@Param("userId") String userId, @Param("tenantId") String tenantId);

    @Select("""
            select id, name from t_organization
            where tenant_id = #{tenantId} and deleted = 0 and status = 1
            order by name, id
            """)
    List<EntityReference> findOrganizationOptions(@Param("tenantId") String tenantId);

    @Select("""
            select id, name from t_area
            where tenant_id = #{tenantId} and deleted = 0
            order by name, id
            """)
    List<EntityReference> findAreaOptions(@Param("tenantId") String tenantId);

    @Delete("delete from t_role_organization where role_id = #{roleId}")
    void deleteOrganizations(@Param("roleId") String roleId);

    @Delete("delete from t_role_area where role_id = #{roleId}")
    void deleteAreas(@Param("roleId") String roleId);

    @Insert("""
            <script>
            insert into t_role_organization (role_id, organization_id) values
            <foreach collection="ids" item="id" separator=",">(#{roleId}, #{id})</foreach>
            </script>
            """)
    void insertOrganizations(@Param("roleId") String roleId, @Param("ids") List<String> ids);

    @Insert("""
            <script>
            insert into t_role_area (role_id, area_id) values
            <foreach collection="ids" item="id" separator=",">(#{roleId}, #{id})</foreach>
            </script>
            """)
    void insertAreas(@Param("roleId") String roleId, @Param("ids") List<String> ids);
}
