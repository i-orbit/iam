package com.inmaytide.orbit.iam.module.tenant.service;

import com.inmaytide.orbit.framework.core.enums.EnableStatus;
import com.inmaytide.orbit.framework.core.enums.UserStatus;
import com.inmaytide.orbit.framework.core.exception.ProblemDetailsException;
import com.inmaytide.orbit.iam.module.role.domain.Role;
import com.inmaytide.orbit.iam.module.role.repository.RoleRepository;
import com.inmaytide.orbit.iam.module.tenant.domain.Tenant;
import com.inmaytide.orbit.iam.module.user.domain.User;
import com.inmaytide.orbit.iam.module.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import com.inmaytide.orbit.iam.module.user.service.TemporaryPasswords;

import static com.inmaytide.orbit.framework.core.exception.ErrorCode.CONFLICT;
import static com.inmaytide.orbit.framework.core.exception.ErrorCode.NOT_FOUND;

@Service
@RequiredArgsConstructor
public class TenantAdministratorProvisioner {

    private final UserRepository users;
    private final RoleRepository roles;
    private final PasswordEncoder passwordEncoder;

    /** Holds the new user ID and the password used for the creation response and welcome email. */
    public record Administrator(String id, String initialPassword) {
        /** Returns only the account identifier to avoid logging credentials. */
        @Override
        public String toString() {
            return id;
        }
    }

    /** Creates the supplied tenant's administrator and returns the account ID and initial password. */
    public Administrator create(Tenant tenant) {
        if (users.lockConflictingLogin(tenant.getContactPhone(), tenant.getContactEmail()) != null) {
            throw new ProblemDetailsException(CONFLICT, "联系电话或联系邮箱已被其他账号用作登录标识");
        }

        String initialPassword = TemporaryPasswords.generate();

        User user = new User();
        user.setTenantId(tenant.getId());
        user.setUsername(tenant.getContactPhone());
        user.setName(tenant.getContactName());
        user.setPhone(tenant.getContactPhone());
        user.setEmail(tenant.getContactEmail());
        user.setPasswordChangeRequired(true);
        user.setPassword(passwordEncoder.encode(initialPassword));
        user.setStatus(UserStatus.NORMAL.getValue());
        users.insert(user);

        Role role = roles.selectById(Role.TENANT_ADMIN_ID);
        if (role == null || !role.isSharedTenantAdministrator()
                || !EnableStatus.ENABLED.getValue().equals(role.getStatus())) {
            throw new ProblemDetailsException(NOT_FOUND, "系统租户管理员角色未初始化或已停用");
        }

        users.insertRole(user.getId(), role.getId());
        return new Administrator(user.getId(), initialPassword);
    }
}
