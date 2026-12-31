package com.inmaytide.orbit.iam.module.user.service;

import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.inmaytide.orbit.framework.core.domain.dto.AffectedResult;
import com.inmaytide.orbit.framework.core.domain.dto.EntitySummary;
import com.inmaytide.orbit.framework.core.domain.dto.PageResult;
import com.inmaytide.orbit.framework.core.service.AuthenticatedUserService;
import com.inmaytide.orbit.iam.module.user.domain.CreateOrUpdateUserRequest;
import com.inmaytide.orbit.iam.module.user.domain.UpdatePasswordRequest;
import com.inmaytide.orbit.iam.module.user.domain.User;
import com.inmaytide.orbit.iam.module.user.domain.UserVO;
import com.inmaytide.orbit.iam.module.user.domain.UserQuery;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * @author inmaytide
 * @since 2026/7/7
 */
public interface UserService extends AuthenticatedUserService {

    /** Returns the generated temporary password for the managed account ID. */
    String resetPassword(String id);

    Map<String, String> findFieldValues(List<String> ids, SFunction<User, String> valueColumn);

    UserVO get(String id);

    /** Returns users in the current tenant matching the supplied page query. */
    PageResult<UserVO> pagination(UserQuery query);

    /** Deletes the supplied users atomically and returns the affected count. */
    AffectedResult delete(List<String> ids);

    UserVO create(CreateOrUpdateUserRequest request);

    UserVO update(CreateOrUpdateUserRequest request);

    AffectedResult updateCurrentPassword(UpdatePasswordRequest request);

    Map<String, EntitySummary> findSummariesByIds(Set<String> ids);
}
