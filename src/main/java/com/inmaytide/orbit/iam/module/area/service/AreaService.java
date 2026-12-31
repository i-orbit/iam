package com.inmaytide.orbit.iam.module.area.service;

import com.inmaytide.orbit.framework.core.domain.dto.AffectedResult;
import com.inmaytide.orbit.framework.core.domain.dto.TreeNode;
import com.inmaytide.orbit.iam.module.area.domain.Area;
import com.inmaytide.orbit.iam.module.area.domain.AreaSaveRequest;
import com.inmaytide.orbit.iam.module.area.domain.AreaVO;

import java.util.List;

public interface AreaService {

    List<Area> allOfTenant(String tenantId);

    List<TreeNode<AreaVO>> tree();

    AreaVO get(String id);

    AreaVO create(AreaSaveRequest request);

    AreaVO update(String id, AreaSaveRequest request);

    AffectedResult delete(String id);

}
