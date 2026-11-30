package com.inmaytide.orbit.iam.module.module.converter;

import com.inmaytide.orbit.iam.module.module.domain.CreateOrUpdateModuleRequest;
import com.inmaytide.orbit.iam.module.module.domain.Module;
import com.inmaytide.orbit.iam.module.module.domain.ModuleVO;
import org.mapstruct.Mapper;

/**
 * @author inmaytide
 * @since 2026/11/30
 */
@Mapper(componentModel = "spring")
public interface ModuleConverter {

    ModuleVO toVO(Module module);

    Module toEntity(CreateOrUpdateModuleRequest request);

}
