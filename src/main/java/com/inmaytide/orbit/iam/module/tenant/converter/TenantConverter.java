package com.inmaytide.orbit.iam.module.tenant.converter;

import com.inmaytide.orbit.iam.module.tenant.domain.CreateOrUpdateTenantRequest;
import com.inmaytide.orbit.iam.module.tenant.domain.CreatedTenantVO;
import com.inmaytide.orbit.iam.module.tenant.domain.Tenant;
import com.inmaytide.orbit.iam.module.tenant.domain.TenantVO;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

/**
 * @author inmaytide
 * @since 2026/11/25
 */
@Mapper(componentModel = "spring")
public interface TenantConverter {

    @Mapping(target = "quotas", ignore = true)
    TenantVO toVO(Tenant tenant);

    @Mapping(target = "quotas", ignore = true)
    @Mapping(target = "administratorUsername", ignore = true)
    @Mapping(target = "administratorInitialPassword", ignore = true)
    CreatedTenantVO toCreatedVO(Tenant tenant);

    Tenant toEntity(CreateOrUpdateTenantRequest request);

}
