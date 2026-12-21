package com.inmaytide.orbit.iam.module.position.repository;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.inmaytide.orbit.iam.module.position.domain.Position;
import org.apache.ibatis.annotations.*;

import java.util.List;

@Mapper
public interface PositionRepository extends BaseMapper<Position> {

    record Details(String id, String organizationId, String name, String code, String description,
                   String responsibilities, long memberCount) {}

    record Member(String id, String username, String name, String employeeNumber) {}

    String MEMBERS = """
            from t_user_position up join t_user u on u.id = up.user_id
            where u.tenant_id = #{tenantId} and u.deleted = 0 and up.position_id =
            """;

    /** Returns the tenant's positions with counts of visible members. */
    @Select("""
            select p.id, p.organization_id, p.name, p.code, p.description, p.responsibilities,
                   (select count(*)
            """ + MEMBERS + """
                    p.id) as member_count
            from t_position p where p.tenant_id = #{tenantId} and p.deleted = 0 order by p.name, p.id
            """)
    List<Details> list(@Param("tenantId") String tenantId);

    /** Returns active records for the specified tenant and position. */
    @Select("select u.id, u.username, u.name, u.employee_number " + MEMBERS + "#{id} order by u.name, u.id")
    List<Member> members(@Param("tenantId") String tenantId, @Param("id") String id);

    /** Returns the number of new assignments for this position and tenant user. */
    @Insert("""
            insert into t_user_position(position_id, user_id, defaulted)
            select #{id}, u.id, 0 from t_user u
            left join t_user_position up on up.user_id = u.id and up.position_id = #{id}
            where u.id = #{userId} and u.tenant_id = #{tenantId} and u.deleted = 0 and up.user_id is null
            """)
    int assign(@Param("tenantId") String tenantId, @Param("id") String id, @Param("userId") String userId);

    /** Returns how many assignments were removed for the validated position and optional user. */
    @Delete("""
            <script>
            delete from t_user_position where position_id = #{id}
            <if test="userId != null">and user_id = #{userId}</if>
            </script>
            """)
    int remove(@Param("id") String id, @Param("userId") String userId);
}
