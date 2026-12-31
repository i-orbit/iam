package com.inmaytide.orbit.iam.module.user.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.PageDTO;
import com.inmaytide.orbit.framework.clients.module.core.api.DictionaryService;
import com.inmaytide.orbit.framework.core.domain.AuthenticatedUser;
import com.inmaytide.orbit.framework.core.domain.EffectiveDataScope;
import com.inmaytide.orbit.framework.core.domain.dto.AffectedResult;
import com.inmaytide.orbit.framework.core.domain.dto.EntitySummary;
import com.inmaytide.orbit.framework.core.domain.dto.PageResult;
import com.inmaytide.orbit.framework.core.enums.UserStatus;
import com.inmaytide.orbit.framework.core.exception.ProblemDetailsException;
import com.inmaytide.orbit.framework.core.utils.CodecUtils;
import com.inmaytide.orbit.framework.security.SecurityUtils;
import com.inmaytide.orbit.framework.security.configuration.SecurityErrorCode;
import com.inmaytide.orbit.iam.constants.ErrorCode;
import com.inmaytide.orbit.iam.module.role.domain.Role;
import com.inmaytide.orbit.iam.module.role.domain.RoleDataPermissions;
import com.inmaytide.orbit.iam.module.role.repository.RoleRepository;
import com.inmaytide.orbit.iam.module.role.service.RoleDataPermissionService;
import com.inmaytide.orbit.iam.module.tenant.domain.Tenant;
import com.inmaytide.orbit.iam.module.tenant.repository.TenantRepository;
import com.inmaytide.orbit.iam.module.tenant.service.TenantEntitlementService;
import com.inmaytide.orbit.iam.module.tenant.support.TenantScope;
import com.inmaytide.orbit.iam.module.user.converter.UserConverter;
import com.inmaytide.orbit.iam.module.user.domain.*;
import com.inmaytide.orbit.iam.module.user.repository.UserRepository;
import com.inmaytide.orbit.iam.module.user.service.AuthenticatedUserCache;
import com.inmaytide.orbit.iam.module.user.service.UserService;
import com.inmaytide.orbit.iam.module.user.service.TemporaryPasswords;
import lombok.RequiredArgsConstructor;
import org.apache.commons.collections4.CollectionUtils;
import org.springframework.context.annotation.Primary;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.*;
import java.util.stream.Collectors;

import static com.inmaytide.orbit.framework.core.exception.ErrorCode.CONFLICT;
import static com.inmaytide.orbit.framework.core.exception.ErrorCode.INVALID_PARAMETER;

/**
 * @author inmaytide
 * @since 2026/7/7
 */
@Primary
@Service
@RequiredArgsConstructor
public class UserServiceImpl implements UserService {

    private final UserRepository repository;

    private final UserConverter converter;

    private final RoleRepository roles;

    private final TenantRepository tenants;

    private final TenantEntitlementService entitlements;

    private final DictionaryService dictionaryService;

    private final PasswordEncoder passwordEncoder;

    private final RoleDataPermissionService dataPermissionService;

    private final AuthenticatedUserCache authenticatedUserCache;


    @Override
    public Map<String, String> findFieldValues(List<String> ids, SFunction<User, String> valueColumn) {
        if (ids == null || ids.isEmpty()) {
            return Collections.emptyMap();
        }
        LambdaQueryWrapper<User> wrapper = new LambdaQueryWrapper<>();
        wrapper.select(User::getId, valueColumn);
        wrapper.in(User::getId, ids);
        TenantScope.applyTenantFilter(wrapper, User::getTenantId, null);
        return repository.selectList(wrapper)
                .stream()
                .collect(Collectors.toMap(User::getId, valueColumn));
    }

    @Override
    public UserVO get(String id) {
        User user = repository.selectById(id);
        if (user == null) {
            throw new ProblemDetailsException(com.inmaytide.orbit.framework.core.exception.ErrorCode.NOT_FOUND, "未找到ID为[%s]的用户信息".formatted(id));
        }
        TenantScope.checkOwnership(user.getTenantId());
        UserVO res = converter.toVO(user);
        Map<String, String> dictionaryShowValues = dictionaryService.findShowValueByIds(Arrays.asList(user.getGender(), user.getEmploymentStatus()));
        res.setGenderShowValue(dictionaryShowValues.get(user.getGender()));
        res.setEmploymentStatusShowValue(dictionaryShowValues.get(user.getEmploymentStatus()));
        List<EntitySummary> organizations = repository.findOrganizationsByUserId(id);
        res.setOrganizations(organizations);
        var assignments = repository.findPositions(id, user.getTenantId());
        res.setPositions(assignments.stream()
                .map(item -> new EntitySummary(item.id(), user.getTenantId(), null, item.name())).toList());
        if (!assignments.isEmpty() && Integer.valueOf(1).equals(assignments.getFirst().defaulted())) {
            res.setPrimaryPosition(res.getPositions().getFirst());
        }
        List<EntitySummary> roles = repository.findRoles(id, user.getTenantId());
        res.setRoles(roles);
        res.setManaged(roles.stream().noneMatch(role -> Role.TENANT_ADMIN_ID.equals(role.getId()))
                && SecurityUtils.getCurrentAuthenticatedUserId().filter(id::equals).isEmpty());
        if (!organizations.isEmpty()) {
            res.setPrimaryOrganization(organizations.getFirst());
        }
        return res;
    }

    @Override
    public PageResult<UserVO> pagination(UserQuery query) {
        String tenantId = TenantScope.requireCurrentTenantId();
        String keywords = query.getKeywords();
        var wrapper = new LambdaQueryWrapper<User>()
                .eq(User::getTenantId, tenantId)
                .eq(query.getStatus() != null, User::getStatus, query.getStatus())
                .and(StringUtils.hasText(keywords), conditions -> conditions.like(User::getUsername, keywords)
                        .or().like(User::getName, keywords).or().like(User::getEmail, keywords)
                        .or().like(User::getPhone, keywords))
                .orderByAsc(User::getUsername, User::getId);
        var page = repository.selectPage(new PageDTO<>(query.getPageNumber(), query.getPageSize()), wrapper);
        return PageResult.<UserVO>withQuery(query).total(page.getTotal())
                .elements(page.getRecords().stream().map(converter::toVO).toList()).build();
    }

    @Override
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.SERIALIZABLE)
    public UserVO create(CreateOrUpdateUserRequest request) {
        String tenantId = TenantScope.requireCurrentTenantId();
        Tenant tenant = tenants.selectOne(new LambdaQueryWrapper<Tenant>()
                .eq(Tenant::getId, tenantId).last("FOR UPDATE"));
        if (tenant == null) {
            throw new AccessDeniedException("当前租户不可用");
        }
        Long quota = TenantEntitlementService.findQuotaValue(
                entitlements.resolveQuotas(tenant), TenantEntitlementService.QUOTA_MAX_USERS);
        if (quota != null && quota >= 0
                && repository.selectCount(new LambdaQueryWrapper<User>().eq(User::getTenantId, tenantId)) >= quota) {
            throw new ProblemDetailsException(CONFLICT, "租户用户数已达到配额上限");
        }
        User user = converter.toEntity(request);
        user.setId(null);
        user.setTenantId(tenantId);
        user.setStatus(UserStatus.NORMAL.getValue());
        applyChanges(user, request);
        repository.insert(user);
        replaceRoles(user, request.getRoleIds());
        return converter.toVO(user);
    }

    @Override
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.SERIALIZABLE)
    public UserVO update(CreateOrUpdateUserRequest request) {
        User user = requireManagedUser(request.getId());
        applyChanges(user, request);
        if (repository.updateById(user) != 1) {
            throw new ProblemDetailsException(CONFLICT, "用户信息已变更，请重试");
        }
        replaceRoles(user, request.getRoleIds());
        authenticatedUserCache.invalidateUserAfterCommit(user.getId());
        return converter.toVO(user);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public AffectedResult delete(List<String> ids) {
        if (ids == null || ids.isEmpty()) return AffectedResult.of(0);
        if (ids.stream().anyMatch(id -> !StringUtils.hasText(id))) {
            throw new ProblemDetailsException(INVALID_PARAMETER, "用户ID不能为空");
        }
        int count = 0;
        for (String id : ids.stream().distinct().sorted().toList()) {
            User user = requireManagedUser(id);
            if (repository.countLedUserGroups(id) > 0) {
                throw new ProblemDetailsException(CONFLICT, "请先为该用户负责的用户组更换组长");
            }
            if (repository.deleteById(user) != 1) {
                throw new ProblemDetailsException(CONFLICT, "用户信息已变更，请重试");
            }
            repository.deleteRoles(id);
            repository.deleteGroupMemberships(id);
            repository.deletePositions(id);
            authenticatedUserCache.invalidateUserAfterCommit(id);
            count++;
        }
        return AffectedResult.of(count);
    }

    /**
     * Loads a managed account and rejects changes to protected administrator accounts.
     */
    private User requireManagedUser(String id) {
        String tenantId = TenantScope.requireCurrentTenantId();
        User user = repository.selectOne(new LambdaQueryWrapper<User>()
                .eq(User::getId, id).eq(User::getTenantId, tenantId).last("FOR UPDATE"));
        if (user == null) {
            throw new ProblemDetailsException(com.inmaytide.orbit.framework.core.exception.ErrorCode.NOT_FOUND, "未找到该用户");
        }
        if (SecurityUtils.getCurrentAuthenticatedUserId().filter(id::equals).isPresent()
                || repository.findRoles(id, tenantId).stream().anyMatch(role -> Role.TENANT_ADMIN_ID.equals(role.getId()))) {
            throw new AccessDeniedException("无法通过用户管理修改当前账号或默认租户管理员");
        }
        return user;
    }

    /**
     * Applies the submitted account fields and validates login identifiers and password.
     */
    private void applyChanges(User user, CreateOrUpdateUserRequest request) {
        user.setUsername(request.getUsername().trim());
        user.setName(request.getName().trim());
        if (request.getEmail() != null) user.setEmail(request.getEmail().trim());
        if (request.getPhone() != null) user.setPhone(request.getPhone().trim());
        var identifiers = java.util.stream.Stream.of(user.getUsername(), user.getPhone(), user.getEmail())
                .filter(StringUtils::hasText).distinct().toList();
        if (repository.exists(new LambdaQueryWrapper<User>()
                .ne(user.getId() != null, User::getId, user.getId())
                .and(q -> q.in(User::getUsername, identifiers).or().in(User::getEmployeeNumber, identifiers)
                        .or().in(User::getPhone, identifiers).or().in(User::getEmail, identifiers)))) {
            throw new ProblemDetailsException(CONFLICT, "登录标识已被其他账号使用");
        }
        if (request.getStatus() != null && !Objects.equals(user.getStatus(), request.getStatus())) {
            if (!List.of(UserStatus.NORMAL.getValue(), UserStatus.DISABLED.getValue()).contains(request.getStatus())) {
                throw new ProblemDetailsException(CONFLICT, "无效的用户状态");
            }
            user.setStatus(request.getStatus());
        }
        if (user.getId() == null) {
            assignInitialPassword(user, request.getEncryptedPassword());
        } else if (StringUtils.hasText(request.getEncryptedPassword())) {
            throw new ProblemDetailsException(INVALID_PARAMETER, "请通过重置密码功能生成临时密码");
        }
    }

    /**
     * Sets a temporary password on the supplied account and requires initialization.
     */
    private void assignInitialPassword(User user, String encryptedPassword) {
        if (!StringUtils.hasText(encryptedPassword)) {
            throw new ProblemDetailsException(ErrorCode.USER_PASSWORD_INVALID, "初始密码不能为空");
        }
        String password = decryptPassword(encryptedPassword);
        if (password.isBlank() || password.length() < 8 || password.getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 72) {
            throw new ProblemDetailsException(ErrorCode.USER_PASSWORD_INVALID, "密码至少8位且最多72字节");
        }
        user.setPassword(passwordEncoder.encode(password));
        user.setPasswordChangeRequired(true);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String resetPassword(String id) {
        User user = requireManagedUser(id);
        String password = TemporaryPasswords.generate();
        user.setPassword(passwordEncoder.encode(password));
        user.setPasswordChangeRequired(true);
        if (repository.updateById(user) != 1) {
            throw new ProblemDetailsException(CONFLICT, "用户信息已变更，请重试");
        }
        authenticatedUserCache.invalidateUserAfterCommit(id);
        return password;
    }

    /**
     * Replaces the supplied account's role links when role IDs are provided.
     */
    private void replaceRoles(User user, List<String> ids) {
        if (ids == null) return;
        if (ids.stream().anyMatch(id -> !StringUtils.hasText(id))) {
            throw new ProblemDetailsException(INVALID_PARAMETER, "角色ID不能为空");
        }
        List<String> distinct = ids.stream().distinct().sorted().toList();
        if (!distinct.isEmpty()) {
            var selected = roles.selectList(new LambdaQueryWrapper<Role>()
                    .eq(Role::getTenantId, user.getTenantId()).in(Role::getId, distinct)
                    .orderByAsc(Role::getId).last("FOR UPDATE"));
            if (selected.size() != distinct.size() || selected.stream().anyMatch(role -> Role.isReservedCode(role.getCode()))) {
                throw new AccessDeniedException("只能分配当前租户的自定义角色");
            }
        }
        repository.deleteRoles(user.getId());
        distinct.forEach(roleId -> repository.insertRole(user.getId(), roleId));
    }

    @Override
    public Optional<AuthenticatedUser> getCurrentAuthenticatedUser() {
        String tenantId = SecurityUtils.getCurrentTenantId().orElse("");
        return SecurityUtils.getCurrentAuthenticatedUserId()
                .flatMap(userId -> authenticatedUserCache.get(tenantId, userId, () -> loadCurrentAuthenticatedUser(userId, tenantId)));
    }

    private Optional<AuthenticatedUser> loadCurrentAuthenticatedUser(String userId, String tenantId) {
        return Optional.ofNullable(repository.selectById(userId))
                .filter(user -> Objects.equals(tenantId, Objects.toString(user.getTenantId(), "")))
                .map(user -> {
                    var dataPermissions = dataPermissionService.effectiveDataPermissions(user.getId(), user.getTenantId());
                    var organizationIds = dataPermissions.stream().map(RoleDataPermissions::organizationIds).flatMap(Collection::stream).collect(Collectors.toSet());
                    var areaIds = dataPermissions.stream().map(RoleDataPermissions::areaIds).flatMap(Collection::stream).collect(Collectors.toSet());

                    var authenticatedUser = new AuthenticatedUser();
                    authenticatedUser.setId(user.getId());
                    authenticatedUser.setTenantId(user.getTenantId());
                    authenticatedUser.setUsername(user.getUsername());
                    authenticatedUser.setName(user.getName());
                    authenticatedUser.setAvatar(user.getAvatar());
                    authenticatedUser.setPhone(user.getPhone());
                    authenticatedUser.setEmail(user.getEmail());
                    authenticatedUser.setStatus(user.getStatus());
                    authenticatedUser.setRoleCodes(repository.findRoleCodes(user.getId(), user.getTenantId()));
                    authenticatedUser.setPermissionCodes((repository.findPermissionCodes(user.getId(), user.getTenantId())));
                    authenticatedUser.setTenantAdministrator(CollectionUtils.containsAny(authenticatedUser.getRoleCodes(), SecurityUtils.ROLE_TENANT_ADMIN));

                    var effectiveDataScope = EffectiveDataScope.builder()
                            .organizationIds(organizationIds)
                            .areaIds(areaIds)
                            .tenantId(user.getTenantId())
                            .tenantAdministrator(authenticatedUser.isTenantAdministrator())
                            .build();
                    authenticatedUser.setEffectiveDataScope(effectiveDataScope);
                    return authenticatedUser;
                });
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public AffectedResult updateCurrentPassword(UpdatePasswordRequest request) {
        String userId = SecurityUtils.getCurrentAuthenticatedUserId().orElseThrow(() -> new ProblemDetailsException(SecurityErrorCode.AUTHENTICATION_REQUIRED));
        User user = repository.selectById(userId);
        if (user == null) {
            throw new ProblemDetailsException(com.inmaytide.orbit.framework.core.exception.ErrorCode.NOT_FOUND, "未找到ID为[%s]的用户信息".formatted(userId));
        }
        String oldPassword = decryptPassword(request.getOldPassword());
        String newPassword = decryptPassword(request.getNewPassword());
        if (!passwordEncoder.matches(oldPassword, user.getPassword())) {
            throw new ProblemDetailsException(ErrorCode.USER_PASSWORD_INCORRECT, "原密码不正确");
        }
        if (newPassword.length() < 8 || newPassword.getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 72) {
            throw new ProblemDetailsException(ErrorCode.USER_PASSWORD_INVALID, "新密码至少8位且最多72字节");
        }
        if (passwordEncoder.matches(newPassword, user.getPassword())) {
            throw new ProblemDetailsException(ErrorCode.USER_PASSWORD_INVALID, "新密码不能与原密码相同");
        }
        user.setPassword(passwordEncoder.encode(newPassword));
        user.setPasswordChangeRequired(false);
        if (repository.updateById(user) == 1) {
            authenticatedUserCache.invalidateUserAfterCommit(userId);
        } else {
            throw new ProblemDetailsException(CONFLICT,
                    "用户信息已变更，请重试");
        }
        return AffectedResult.of(1);
    }

    private String decryptPassword(String encryptedPassword) {
        try {
            return CodecUtils.decrypt(encryptedPassword);
        } catch (RuntimeException e) {
            throw new ProblemDetailsException(ErrorCode.USER_PASSWORD_INVALID, "密码格式不正确");
        }
    }

    @Override
    public Map<String, EntitySummary> findSummariesByIds(Set<String> ids) {
        return Map.of();
    }
}
