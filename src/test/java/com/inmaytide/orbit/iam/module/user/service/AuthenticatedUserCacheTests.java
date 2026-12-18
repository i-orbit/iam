package com.inmaytide.orbit.iam.module.user.service;

import com.inmaytide.orbit.framework.core.domain.AuthenticatedUser;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import tools.jackson.databind.ObjectMapper;

import java.time.Duration;
import java.util.Arrays;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AuthenticatedUserCacheTests {

    /**
     * Verifies that an invalid snapshot is rebuilt and the next request can use it.
     * @param oldJson The stale Redis value written by an older application version.
     */
    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"tenantAdministrator\":null}", "invalid JSON"})
    void rebuildsSnapshotsWithUnknownPrivileges(String oldJson) {
        var redis = mock(StringRedisTemplate.class);
        @SuppressWarnings("unchecked")
        ValueOperations<String, String> values = mock(ValueOperations.class);
        when(redis.opsForValue()).thenReturn(values);
        when(values.multiGet(org.mockito.ArgumentMatchers.anyList())).thenReturn(Arrays.asList(null, null));
        var storedJson = new AtomicReference<>(oldJson);
        when(values.get(anyString())).thenAnswer(invocation -> storedJson.get());
        doAnswer(invocation -> {
            storedJson.set(invocation.getArgument(1));
            return null;
        }).when(values).set(anyString(), anyString(), eq(Duration.ofDays(3)));

        var cache = new AuthenticatedUserCache(redis, new ObjectMapper());
        var user = new AuthenticatedUser();
        user.setId("user");
        user.setTenantId("tenant");
        user.setTenantAdministrator(true);

        assertThat(cache.get("tenant", "user", () -> Optional.of(user))).containsSame(user);
        assertThat(cache.get("tenant", "user", () -> {
            throw new AssertionError("The rebuilt snapshot should satisfy the next request");
        })).hasValueSatisfying(cached -> {
            assertThat(cached.isTenantAdministrator()).isTrue();
            assertThat(cached.getEffectiveDataScope().tenantAdministrator()).isTrue();
        });
    }
}
