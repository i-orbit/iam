package com.inmaytide.orbit.iam.module.role.repository;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.inmaytide.orbit.iam.module.role.domain.RoleMenu;
import org.apache.ibatis.annotations.Mapper;

/**
 * @author inmaytide
 * @since 2026/11/30
 */
@Mapper
public interface RoleMenuRepository extends BaseMapper<RoleMenu> {
}
