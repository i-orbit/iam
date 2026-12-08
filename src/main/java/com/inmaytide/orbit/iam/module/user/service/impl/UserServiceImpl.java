package com.inmaytide.orbit.iam.module.user.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.inmaytide.orbit.framework.clients.module.core.api.DictionaryService;
import com.inmaytide.orbit.framework.core.domain.AuthenticatedUser;
import com.inmaytide.orbit.framework.core.domain.AuthenticatedUserAuthorization;
import com.inmaytide.orbit.framework.core.domain.dto.AffectedResult;
import com.inmaytide.orbit.framework.core.domain.dto.EntityReference;
import com.inmaytide.orbit.framework.core.exception.CommonErrorCode;
import com.inmaytide.orbit.framework.core.exception.ProblemDetailsException;
import com.inmaytide.orbit.framework.core.utils.CodecUtils;
import com.inmaytide.orbit.framework.security.SecurityUtils;
import com.inmaytide.orbit.framework.security.configuration.SecurityErrorCode;
import com.inmaytide.orbit.iam.constants.ErrorCode;
import com.inmaytide.orbit.iam.module.role.domain.RoleDataPermissions;
import com.inmaytide.orbit.iam.module.role.service.RoleDataPermissionService;
import com.inmaytide.orbit.iam.module.tenant.support.TenantScope;
import com.inmaytide.orbit.iam.module.user.converter.UserConverter;
import com.inmaytide.orbit.iam.module.user.domain.CreateOrUpdateUserRequest;
import com.inmaytide.orbit.iam.module.user.domain.UpdatePasswordRequest;
import com.inmaytide.orbit.iam.module.user.domain.User;
import com.inmaytide.orbit.iam.module.user.domain.UserVO;
import com.inmaytide.orbit.iam.module.user.repository.UserRepository;
import com.inmaytide.orbit.iam.module.user.service.AuthenticatedUserCache;
import com.inmaytide.orbit.iam.module.user.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Primary;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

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
            throw new ProblemDetailsException(ErrorCode.USER_NOT_FOUND, "未找到ID为[%s]的用户信息".formatted(id));
        }
        TenantScope.checkOwnership(user.getTenantId());
        UserVO res = converter.toVO(user);
        Map<String, String> dictionaryShowValues = dictionaryService.findShowValueByIds(Arrays.asList(user.getGender(), user.getEmploymentStatus()));
        res.setGenderShowValue(dictionaryShowValues.get(user.getGender()));
        res.setEmploymentStatusShowValue(dictionaryShowValues.get(user.getEmploymentStatus()));
        List<EntityReference> organizations = repository.findOrganizationsByUserId(id);
        res.setOrganizations(organizations);
        if (!organizations.isEmpty()) {
            res.setPrimaryOrganization(organizations.getFirst());
        }
        return res;
    }

    @Override
    public UserVO create(CreateOrUpdateUserRequest request) {
        return null;
    }

    @Override
    public UserVO update(CreateOrUpdateUserRequest request) {
        return null;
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
                    var organizationIds = dataPermissions.stream().map(RoleDataPermissions::organizationIds).flatMap(Collection::stream).distinct().sorted().toList();
                    var areaIds = dataPermissions.stream().map(RoleDataPermissions::areaIds).flatMap(Collection::stream).distinct().sorted().toList();

                    var authenticatedUser = new AuthenticatedUser();
                    authenticatedUser.setId(user.getId());
                    authenticatedUser.setTenantId(user.getTenantId());
                    authenticatedUser.setUsername(user.getUsername());
                    authenticatedUser.setName(user.getName());
                    authenticatedUser.setAvatar(user.getAvatar());
                    authenticatedUser.setPhone(user.getPhone());
                    authenticatedUser.setEmail(user.getEmail());
                    authenticatedUser.setStatus(user.getStatus());
                    var authorization = AuthenticatedUserAuthorization.builder()
                            .roleCodes(repository.findRoleCodes(user.getId(), user.getTenantId()))
                            .permissionCodes(repository.findPermissionCodes(user.getId(), user.getTenantId()))
                            .organizationIds(organizationIds)
                            .areaIds(areaIds)
                            .build();
                    authenticatedUser.setAuthorization(authorization);
                    return authenticatedUser;
                });
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public AffectedResult updateCurrentPassword(UpdatePasswordRequest request) {
        String userId = SecurityUtils.getCurrentAuthenticatedUserId().orElseThrow(() -> new ProblemDetailsException(SecurityErrorCode.AUTHENTICATION_REQUIRED));
        User user = repository.selectById(userId);
        if (user == null) {
            throw new ProblemDetailsException(ErrorCode.USER_NOT_FOUND, "未找到ID为[%s]的用户信息".formatted(userId));
        }
        String oldPassword = decryptPassword(request.getOldPassword());
        String newPassword = decryptPassword(request.getNewPassword());
        if (!passwordEncoder.matches(oldPassword, user.getPassword())) {
            throw new ProblemDetailsException(ErrorCode.USER_PASSWORD_INCORRECT, "原密码不正确");
        }
        if (newPassword.length() < 8) {
            throw new ProblemDetailsException(ErrorCode.USER_PASSWORD_INVALID, "新密码长度不能少于8位");
        }
        if (passwordEncoder.matches(newPassword, user.getPassword())) {
            throw new ProblemDetailsException(ErrorCode.USER_PASSWORD_INVALID, "新密码不能与原密码相同");
        }
        user.setPassword(passwordEncoder.encode(newPassword));
        if (repository.updateById(user) == 1) {
            authenticatedUserCache.invalidateUserAfterCommit(userId);
        } else {
            throw new ProblemDetailsException(CommonErrorCode.CONFLICT,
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
}
