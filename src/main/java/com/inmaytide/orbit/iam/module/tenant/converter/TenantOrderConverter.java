package com.inmaytide.orbit.iam.module.tenant.converter;

import com.inmaytide.orbit.iam.module.tenant.domain.CreateOrUpdateTenantOrderRequest;
import com.inmaytide.orbit.iam.module.tenant.domain.TenantOrder;
import com.inmaytide.orbit.iam.module.tenant.domain.TenantOrderVO;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

/**
 * @author inmaytide
 * @since 2026/11/25
 */
@Mapper(componentModel = "spring")
public interface TenantOrderConverter {

    @Mapping(target = "quotas", ignore = true)
    @Mapping(target = "modules", ignore = true)
    TenantOrderVO toVO(TenantOrder order);

    TenantOrder toEntity(CreateOrUpdateTenantOrderRequest request);

}
