package com.inmaytide.orbit.iam.module.role.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.inmaytide.orbit.framework.core.exception.ErrorCode;
import com.inmaytide.orbit.iam.module.organization.domain.Organization;
import com.inmaytide.orbit.iam.module.organization.repository.OrganizationRepository;
import java.util.Map;
import java.util.stream.Collectors;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.PageDTO;
import com.inmaytide.orbit.framework.core.domain.dto.PageResult;
import com.inmaytide.orbit.framework.core.domain.dto.AffectedResult;
import com.inmaytide.orbit.iam.module.role.domain.SaveRoleRequest;
import java.util.Locale;
import com.inmaytide.orbit.framework.core.exception.ProblemDetailsException;
import com.inmaytide.orbit.framework.security.SecurityUtils;
import com.inmaytide.orbit.iam.module.menu.domain.Menu;
import com.inmaytide.orbit.iam.module.menu.domain.MenuType;
import com.inmaytide.orbit.iam.module.menu.repository.MenuRepository;
import com.inmaytide.orbit.iam.module.role.converter.RoleConverter;
import com.inmaytide.orbit.iam.module.role.domain.Role;
import com.inmaytide.orbit.iam.module.role.domain.RoleMenu;
import com.inmaytide.orbit.iam.module.role.domain.RoleQuery;
import com.inmaytide.orbit.iam.module.role.domain.RoleVO;
import com.inmaytide.orbit.iam.module.role.repository.RoleMenuRepository;
import com.inmaytide.orbit.iam.module.role.repository.RoleRepository;
import com.inmaytide.orbit.iam.module.role.service.RoleDataPermissionService;
import com.inmaytide.orbit.iam.module.role.service.RoleService;
import com.inmaytide.orbit.iam.module.tenant.support.TenantScope;
import com.inmaytide.orbit.iam.module.user.service.AuthenticatedUserCache;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Isolation;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

import static com.inmaytide.orbit.framework.core.exception.ErrorCode.CONFLICT;

/**
 * @author inmaytide
 * @since 2026/11/25
 */
@Service
@RequiredArgsConstructor
public class RoleServiceImpl implements RoleService {

    private final RoleRepository roleRepository;

    private final OrganizationRepository organizations;

    private final RoleMenuRepository roleMenuRepository;

    private final MenuRepository menuRepository;

    private final RoleConverter converter;

    private final RoleDataPermissionService dataPermissionService;

    private final AuthenticatedUserCache authenticatedUserCache;

    @Override
    public PageResult<RoleVO> pagination(RoleQuery query) {
        LambdaQueryWrapper<Role> wrapper = Wrappers.lambdaQuery(Role.class)
                .eq(Objects.nonNull(query.getEnableStatus()), Role::getStatus, query.getEnableStatus())
                .and(StringUtils.isNotBlank(query.getKeywords()), w -> {
                    w.like(Role::getName, query.getKeywords())
                            .or().like(Role::getCode, query.getKeywords())
                            .or().like(Role::getDescription, query.getKeywords());
                })
                .orderByAsc(Role::getShowOrder, Role::getId);
        String tenantId = TenantScope.isPlatformOperator() ? query.getTenantId() : TenantScope.requireCurrentTenantId();
        if (StringUtils.isNotBlank(tenantId)) {
            wrapper.and(scope -> scope.eq(Role::getTenantId, tenantId)
                    .or(shared -> shared.isNull(Role::getTenantId).eq(Role::getCode, SecurityUtils.ROLE_TENANT_ADMIN)));
        }
        PageDTO<Role> pi = roleRepository.selectPage(new PageDTO<>(query.getPageNumber(), query.getPageSize()), wrapper);
        return PageResult.<RoleVO>withQuery(query)
                .total(pi.getTotal())
                .elements(withOrganizations(pi.getRecords()))
                .build();
    }

    @Override
    public Optional<RoleVO> get(String id) {
        Role role = roleRepository.selectById(id);
        if (role == null) {
            return Optional.empty();
        }
        if (role.isSharedTenantAdministrator()) {
            return Optional.of(converter.toVO(role));
        }
        TenantScope.checkOwnership(role.getTenantId());
        RoleVO vo = withOrganizations(List.of(role)).getFirst();
        vo.setMenuIds(findMenuIds(id));
        vo.setDataPermissions(dataPermissionService.get(id));
        return Optional.of(vo);
    }

    @Override
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.SERIALIZABLE)
    public RoleVO save(String id, SaveRoleRequest request) {
        String tenantId = TenantScope.requireCurrentTenantId();
        Role role = id == null ? new Role() : lockManagedRole(id, tenantId);
        String code = request.code().toUpperCase(Locale.ROOT);
        if (Role.isReservedCode(code)) {
            throw new AccessDeniedException("不能使用系统保留的角色编码");
        }
        if (roleRepository.exists(Wrappers.<Role>lambdaQuery().eq(Role::getTenantId, tenantId)
                .eq(Role::getCode, code).ne(id != null, Role::getId, id))) {
            throw new ProblemDetailsException(CONFLICT, "角色编码已存在");
        }
        if (request.organizationId() != null) {
            String organizationId = StringUtils.trimToNull(request.organizationId());
            if (organizationId != null && organizations.selectOne(Wrappers.<Organization>lambdaQuery()
                    .select(Organization::getId).eq(Organization::getId, organizationId)
                    .eq(Organization::getTenantId, tenantId).last("FOR UPDATE")) == null) {
                throw new ProblemDetailsException(com.inmaytide.orbit.framework.core.exception.ErrorCode.NOT_FOUND);
            }
            role.setOrganizationId(organizationId);
        }
        role.setTenantId(tenantId);
        role.setCode(code);
        role.setName(request.name().trim());
        role.setDescription(Objects.toString(request.description(), "").trim());
        role.setStatus(request.status());
        role.setShowOrder(request.showOrder());
        int affected = id == null ? roleRepository.insert(role) : roleRepository.updateById(role);
        if (affected != 1) {
            throw new ProblemDetailsException(CONFLICT, "角色信息已变更，请重试");
        }
        authenticatedUserCache.invalidateTenantAfterCommit(tenantId);
        return withOrganizations(List.of(role)).getFirst();
    }

    /** Maps roles and resolves their organization names in one query. */
    private List<RoleVO> withOrganizations(List<Role> roles) {
        List<String> ids = roles.stream().map(Role::getOrganizationId).filter(Objects::nonNull).distinct().toList();
        Map<String, Organization> byId = ids.isEmpty() ? Map.of() : organizations.selectList(
                Wrappers.<Organization>lambdaQuery().select(Organization::getId, Organization::getName,
                        Organization::getTenantId).in(Organization::getId, ids)).stream()
                .collect(Collectors.toMap(Organization::getId, org -> org));
        return roles.stream().map(role -> {
            RoleVO result = converter.toVO(role);
            Organization org = role.getOrganizationId() == null ? null : byId.get(role.getOrganizationId());
            if (org != null && Objects.equals(role.getTenantId(), org.getTenantId())) {
                result.setOrganizationName(org.getName());
            }
            return result;
        }).toList();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public AffectedResult delete(String id) {
        String tenantId = TenantScope.requireCurrentTenantId();
        Role role = lockManagedRole(id, tenantId);
        if (roleRepository.countAssignedUsers(id) > 0) {
            throw new ProblemDetailsException(CONFLICT, "请先解除用户与该角色的关联");
        }
        if (roleRepository.deleteById(role) != 1) {
            throw new ProblemDetailsException(CONFLICT, "角色信息已变更，请重试");
        }
        authenticatedUserCache.invalidateTenantAfterCommit(tenantId);
        return AffectedResult.of(1);
    }

    /** Locks a mutable role for the given tenant and rejects shared roles. */
    private Role lockManagedRole(String id, String tenantId) {
        Role role = roleRepository.selectOne(Wrappers.<Role>lambdaQuery()
                .eq(Role::getId, id).eq(Role::getTenantId, tenantId).last("FOR UPDATE"));
        if (role == null) {
            throw new ProblemDetailsException(com.inmaytide.orbit.framework.core.exception.ErrorCode.NOT_FOUND, "未找到可管理的角色");
        }
        return role;
    }

    @Override
    public List<String> menuIds(String roleId) {
        requireOwnedRole(roleId);
        return findMenuIds(roleId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public List<String> replaceMenus(String roleId, List<String> menuIds) {
        Role role = requireOwnedRole(roleId);
        List<String> ids = menuIds == null ? List.of() : menuIds.stream()
                .filter(StringUtils::isNotBlank)
                .map(String::trim)
                .distinct()
                .toList();
        if (!ids.isEmpty()) {
            List<Menu> menus = menuRepository.selectBatchIds(ids);
            if (menus.size() != ids.size()) {
                throw new ProblemDetailsException(com.inmaytide.orbit.framework.core.exception.ErrorCode.NOT_FOUND, "存在无效的菜单");
            }
            for (Menu menu : menus) {
                if (menu.getType() == MenuType.ADMIN
                        || !Objects.equals(menu.getTenantId(), role.getTenantId())) {
                    throw new AccessDeniedException("只能为角色分配当前租户的正常或自定义菜单");
                }
            }
        }
        roleMenuRepository.delete(Wrappers.<RoleMenu>lambdaQuery().eq(RoleMenu::getRoleId, roleId));
        for (String menuId : ids) {
            RoleMenu relation = new RoleMenu();
            relation.setRoleId(roleId);
            relation.setMenuId(menuId);
            roleMenuRepository.insert(relation);
        }
        authenticatedUserCache.invalidateTenantAfterCommit(role.getTenantId());
        return ids;
    }

    private Role requireOwnedRole(String roleId) {
        Role role = roleRepository.selectById(roleId);
        if (role == null) {
            throw new ProblemDetailsException(ErrorCode.NOT_FOUND, "未找到指定角色信息, [ID: %s]".formatted(roleId));
        }
        if (role.isSharedTenantAdministrator()) {
            throw new AccessDeniedException("系统租户管理员角色的菜单由租户范围决定");
        }
        TenantScope.checkOwnership(role.getTenantId());
        return role;
    }

    private List<String> findMenuIds(String roleId) {
        return roleMenuRepository.selectList(Wrappers.<RoleMenu>lambdaQuery()
                        .eq(RoleMenu::getRoleId, roleId))
                .stream()
                .map(RoleMenu::getMenuId)
                .toList();
    }

}
