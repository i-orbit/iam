package com.inmaytide.orbit.iam.module.organization.repository;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.inmaytide.orbit.iam.module.organization.domain.Organization;
import com.inmaytide.orbit.iam.module.file.service.FileReferenceUsageSource;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * @author inmaytide
 * @since 2026/7/7
 */
@Mapper
public interface OrganizationRepository extends BaseMapper<Organization>, FileReferenceUsageSource {

    /** Reports whether active users, roles, or areas reference the supplied organization. */
    @Select("""
            select exists(select 1 from t_user_organization relation
                join t_user u on u.id = relation.user_id and u.deleted = 0 and u.tenant_id = #{tenantId}
                where relation.organization_id = #{id})
            or exists(select 1 from t_role_organization relation
                join t_role r on r.id = relation.role_id and r.deleted = 0 and r.tenant_id = #{tenantId}
                where relation.organization_id = #{id})
            or exists(select 1 from t_role r where r.organization_id = #{id}
                and r.deleted = 0 and r.tenant_id = #{tenantId})
            or exists(select 1 from t_area a where a.organization_id = #{id}
                and a.deleted = 0 and a.tenant_id = #{tenantId})
            """)
    boolean hasReferences(@Param("id") String id, @Param("tenantId") String tenantId);

    /**
     * Checks the committed organization field while reference events are delivered to Core.
     *
     * @param id file identifier
     * @return whether a live organization currently uses the file
     */
    @Override
    @Select("SELECT EXISTS(SELECT 1 FROM t_organization WHERE cover = #{id} AND deleted = 0)")
    boolean isInUse(String id);
}
