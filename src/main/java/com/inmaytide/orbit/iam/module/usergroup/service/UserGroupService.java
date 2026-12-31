package com.inmaytide.orbit.iam.module.usergroup.service;

import com.inmaytide.orbit.framework.core.domain.dto.AffectedResult;
import com.inmaytide.orbit.framework.core.domain.dto.PageQuery;
import com.inmaytide.orbit.framework.core.domain.dto.PageResult;
import com.inmaytide.orbit.iam.module.usergroup.domain.UserGroupSaveRequest;
import com.inmaytide.orbit.iam.module.usergroup.domain.UserGroupVO;

import java.util.List;

public interface UserGroupService {

    PageResult<UserGroupVO> pagination(PageQuery query);

    List<String> listGroupIdsByUserId(String tenantId, String userId);

    UserGroupVO get(String id);

    UserGroupVO create(UserGroupSaveRequest request);

    UserGroupVO update(String id, UserGroupSaveRequest request);

    AffectedResult delete(String id);

}
