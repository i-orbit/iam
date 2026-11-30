package com.inmaytide.orbit.iam.module.module.repository;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.inmaytide.orbit.iam.module.module.domain.Module;
import org.apache.ibatis.annotations.Mapper;

/**
 * @author inmaytide
 * @since 2026/11/30
 */
@Mapper
public interface ModuleRepository extends BaseMapper<Module> {
}
