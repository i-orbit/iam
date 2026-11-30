package com.inmaytide.orbit.iam.module.module.service;

import com.inmaytide.orbit.framework.core.domain.dto.AffectedResult;
import com.inmaytide.orbit.iam.module.module.domain.CreateOrUpdateModuleRequest;
import com.inmaytide.orbit.iam.module.module.domain.ModuleOptionVO;
import com.inmaytide.orbit.iam.module.module.domain.ModuleQuery;
import com.inmaytide.orbit.iam.module.module.domain.ModuleVO;

import java.util.List;

/**
 * @author inmaytide
 * @since 2026/11/30
 */
public interface ModuleService {

    String RESOURCE_TYPE = "Module";

    List<ModuleVO> list(ModuleQuery query);

    List<ModuleOptionVO> options();

    ModuleVO get(String id);

    ModuleVO create(CreateOrUpdateModuleRequest request);

    ModuleVO update(CreateOrUpdateModuleRequest request);

    AffectedResult delete(String id);

}
