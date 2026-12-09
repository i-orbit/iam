package com.inmaytide.orbit.iam.module.tenant.service;

import com.inmaytide.orbit.framework.core.enums.EnableStatus;
import com.inmaytide.orbit.framework.core.enums.UserStatus;
import com.inmaytide.orbit.framework.core.exception.CommonErrorCode;
import com.inmaytide.orbit.framework.core.exception.ProblemDetailsException;
import com.inmaytide.orbit.framework.security.SecurityUtils;
import com.inmaytide.orbit.iam.module.role.domain.Role;
import com.inmaytide.orbit.iam.module.role.repository.RoleRepository;
import com.inmaytide.orbit.iam.module.tenant.domain.Tenant;
import com.inmaytide.orbit.iam.module.user.domain.User;
import com.inmaytide.orbit.iam.module.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.util.Base64;

@Service
@RequiredArgsConstructor
public class TenantAdministratorProvisioner {

    private static final SecureRandom RANDOM = new SecureRandom();

    private final UserRepository users;
    private final RoleRepository roles;
    private final PasswordEncoder passwordEncoder;

    public String create(Tenant tenant) {
        if (users.lockConflictingLogin(tenant.getContactPhone(), tenant.getContactEmail()) != null) {
            throw new ProblemDetailsException(CommonErrorCode.CONFLICT, "联系电话或联系邮箱已被其他账号用作登录标识");
        }

        byte[] secret = new byte[24];
        RANDOM.nextBytes(secret);
        String initialPassword = Base64.getUrlEncoder().withoutPadding().encodeToString(secret);

        User user = new User();
        user.setTenantId(tenant.getId());
        user.setUsername(tenant.getContactPhone());
        user.setName(tenant.getContactName());
        user.setPhone(tenant.getContactPhone());
        user.setEmail(tenant.getContactEmail());
        user.setPassword(passwordEncoder.encode(initialPassword));
        user.setStatus(UserStatus.NORMAL.getValue());
        users.insert(user);

        Role role = new Role();
        role.setTenantId(tenant.getId());
        role.setCode(SecurityUtils.ROLE_TENANT_ADMIN);
        role.setName("租户管理员");
        role.setStatus(EnableStatus.ENABLED.getValue());
        role.setShowOrder(0);
        roles.insert(role);

        users.insertRole(user.getId(), role.getId());
        return initialPassword;
    }
}
