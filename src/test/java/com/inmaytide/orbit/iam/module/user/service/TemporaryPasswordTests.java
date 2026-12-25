package com.inmaytide.orbit.iam.module.user.service;

import com.inmaytide.orbit.iam.module.tenant.support.TenantScope;
import com.inmaytide.orbit.iam.module.user.domain.User;
import com.inmaytide.orbit.iam.module.user.repository.UserRepository;
import com.inmaytide.orbit.iam.module.user.service.impl.UserServiceImpl;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

class TemporaryPasswordTests {

    /** Verifies that a reset preserves disabled status and requires a new password on login. */
    @Test
    void resetsWithoutEnablingAccount() {
        var users = mock(UserRepository.class);
        var encoder = mock(PasswordEncoder.class);
        var cache = mock(AuthenticatedUserCache.class);
        var service = new UserServiceImpl(users, null, null, null, null, null, encoder, null, cache);
        var user = new User();
        user.setId("user");
        user.setStatus(99);
        when(users.selectOne(any())).thenReturn(user);
        when(users.updateById(user)).thenReturn(1);
        when(encoder.encode(anyString())).thenReturn("hash");
        try (var scope = mockStatic(TenantScope.class)) {
            scope.when(TenantScope::requireCurrentTenantId).thenReturn("tenant");
            String first = service.resetPassword("user");
            String second = service.resetPassword("user");
            assertThat(first).matches("[A-Za-z0-9_-]{32}");
            assertThat(second).matches("[A-Za-z0-9_-]{32}").isNotEqualTo(first);
            verify(encoder).encode(first);
            verify(encoder).encode(second);
        }
        assertThat(user.isPasswordChangeRequired()).isTrue();
        assertThat(user.getPassword()).isEqualTo("hash");
        assertThat(user.getStatus()).isEqualTo(99);
        verify(cache, times(2)).invalidateUserAfterCommit("user");
    }
}
