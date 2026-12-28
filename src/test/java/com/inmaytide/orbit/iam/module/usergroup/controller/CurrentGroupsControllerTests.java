package com.inmaytide.orbit.iam.module.usergroup.controller;

import com.inmaytide.orbit.framework.security.SecurityUtils;
import com.inmaytide.orbit.iam.module.usergroup.repository.UserGroupMemberRepository;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class CurrentGroupsControllerTests {
    /** Verifies that both identity dimensions are required and come from the same security context. */
    @Test
    void requiresTenantAndUser() {
        var members = mock(UserGroupMemberRepository.class);
        var controller = new CurrentGroupsController(members);
        try (var security = mockStatic(SecurityUtils.class)) {
            assertThrows(AccessDeniedException.class, controller::current);
            security.when(SecurityUtils::getCurrentAuthenticatedUserId).thenReturn(Optional.of("alice"));
            assertThrows(AccessDeniedException.class, controller::current);
            verifyNoInteractions(members);
            security.when(SecurityUtils::getCurrentTenantId).thenReturn(Optional.of("tenant"));
            when(members.groupIds("tenant", "alice")).thenReturn(List.of("reviewers"));
            assertEquals(List.of("reviewers"), controller.current());
        }
    }
}
