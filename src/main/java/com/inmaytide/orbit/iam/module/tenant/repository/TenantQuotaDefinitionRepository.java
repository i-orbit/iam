package com.inmaytide.orbit.iam.module.tenant.repository;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.inmaytide.orbit.iam.module.tenant.domain.TenantQuotaDefinition;
import org.apache.ibatis.annotations.Mapper;

/**
 * @author inmaytide
 * @since 2026/12/09
 */
@Mapper
public interface TenantQuotaDefinitionRepository extends BaseMapper<TenantQuotaDefinition> {
}
