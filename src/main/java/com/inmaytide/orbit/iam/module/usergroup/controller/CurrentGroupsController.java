package com.inmaytide.orbit.iam.module.usergroup.controller;

import com.inmaytide.orbit.framework.security.SecurityUtils;
import com.inmaytide.orbit.iam.module.tenant.support.TenantScope;
import com.inmaytide.orbit.iam.module.usergroup.repository.UserGroupMemberRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequiredArgsConstructor
public class CurrentGroupsController {
    private final UserGroupMemberRepository members;

    /** Returns only the authenticated caller's memberships in the active tenant. */
    @GetMapping("/api/user-groups/current/ids")
    public List<String> current() {
        String user = SecurityUtils.getCurrentAuthenticatedUserId()
                .orElseThrow(() -> new AccessDeniedException("Missing user identity"));
        return members.groupIds(TenantScope.requireCurrentTenantId(), user);
    }
}
