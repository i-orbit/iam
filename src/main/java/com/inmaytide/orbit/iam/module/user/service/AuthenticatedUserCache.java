package com.inmaytide.orbit.iam.module.user.service;

import com.inmaytide.orbit.framework.core.domain.AuthenticatedUser;
import com.inmaytide.orbit.framework.core.domain.EffectiveDataScope;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import tools.jackson.databind.ObjectMapper;

import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;

@Component
@RequiredArgsConstructor
@Slf4j
public class AuthenticatedUserCache {

    private static final String PREFIX = "orbit:authenticated-user:v2:";

    private static final Duration TTL = Duration.ofDays(3);

    private static final Duration GENERATION_TTL = Duration.ofDays(4);

    private final StringRedisTemplate redis;

    private final ObjectMapper objectMapper;

    public Optional<AuthenticatedUser> get(String tenantId, String userId, Supplier<Optional<AuthenticatedUser>> loader) {
        // An existing transaction may hold an old database snapshot or uncommitted changes.
        if (TransactionSynchronizationManager.isActualTransactionActive()) {
            return loader.get();
        }

        String key;
        String json;
        try {
            var generations = redis.opsForValue().multiGet(List.of(tenantGeneration(tenantId), userGeneration(userId)));
            key = PREFIX + "value:" + tenantId + ":" + userId + ":" + generation(generations.get(0)) + ":" + generation(generations.get(1));
            json = redis.opsForValue().get(key);
        } catch (RuntimeException error) {
            log.warn("读取当前用户缓存失败，回源数据库", error);
            return loader.get();
        }

        if (json != null) {
            try {
                Snapshot snapshot = objectMapper.readValue(json, Snapshot.class);
                // Only the authoritative loader can recover a missing privilege flag.
                if (snapshot != null && snapshot.tenantAdministrator() != null) {
                    return Optional.of(snapshot.toUser());
                }
            } catch (RuntimeException error) {
                log.debug("Invalid authenticated user cache entry; reloading from the source", error);
            }
        }

        Optional<AuthenticatedUser> user = loader.get();
        user.ifPresent(value -> {
            try {
                redis.opsForValue().set(key, objectMapper.writeValueAsString(Snapshot.from(value)), TTL);
            } catch (RuntimeException error) {
                log.warn("写入当前用户缓存失败", error);
            }
        });
        return user;
    }

    public void invalidateUserAfterCommit(String userId) {
        invalidateAfterCommit(userGeneration(userId));
    }

    public void invalidateTenantAfterCommit(String tenantId) {
        invalidateAfterCommit(tenantGeneration(tenantId == null ? "" : tenantId));
    }

    private void invalidateAfterCommit(String key) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    advanceGeneration(key);
                }
            });
        } else {
            advanceGeneration(key);
        }
    }

    private void advanceGeneration(String key) {
        try {
            redis.opsForValue().set(key, UUID.randomUUID().toString(), GENERATION_TTL);
        } catch (RuntimeException error) {
            log.error("当前用户缓存失效失败，缓存键为 {}", key, error);
        }
    }

    private static String generation(String value) {
        return value == null ? "initial" : value;
    }

    private static String tenantGeneration(String tenantId) {
        return PREFIX + "tenant-generation:" + tenantId;
    }

    private static String userGeneration(String userId) {
        return PREFIX + "user-generation:" + userId;
    }

    private record Snapshot(
            String id,
            String tenantId,
            String username,
            String name,
            String avatar,
            String phone,
            String email,
            Integer status,
            Boolean tenantAdministrator,
            Set<String> roleCodes,
            Set<String> permissionCodes,
            Set<String> organizationIds,
            Set<String> areaIds
    ) {

        private static Snapshot from(AuthenticatedUser user) {
            return new Snapshot(
                    user.getId(),
                    user.getTenantId(),
                    user.getUsername(),
                    user.getName(),
                    user.getAvatar(),
                    user.getPhone(),
                    user.getEmail(),
                    user.getStatus(),
                    user.isTenantAdministrator(),
                    user.getRoleCodes(),
                    user.getPermissionCodes(),
                    user.getEffectiveDataScope().organizationIds(),
                    user.getEffectiveDataScope().areaIds()
            );
        }

        private AuthenticatedUser toUser() {
            var user = new AuthenticatedUser();
            user.setId(id);
            user.setTenantId(tenantId);
            user.setUsername(username);
            user.setName(name);
            user.setAvatar(avatar);
            user.setPhone(phone);
            user.setEmail(email);
            user.setStatus(status);
            user.setRoleCodes(roleCodes);
            user.setPermissionCodes(permissionCodes);
            user.setTenantAdministrator(tenantAdministrator);
            user.setEffectiveDataScope(
                    EffectiveDataScope.builder()
                            .organizationIds(organizationIds)
                            .areaIds(areaIds)
                            .tenantAdministrator(tenantAdministrator)
                            .tenantId(tenantId)
                            .build()
            );
            return user;
        }
    }
}
