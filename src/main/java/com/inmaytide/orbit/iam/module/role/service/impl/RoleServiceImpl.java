package com.inmaytide.orbit.iam.module.role.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.PageDTO;
import com.inmaytide.orbit.framework.core.domain.dto.PageResult;
import com.inmaytide.orbit.framework.core.exception.ProblemDetailsException;
import com.inmaytide.orbit.framework.security.SecurityUtils;
import com.inmaytide.orbit.iam.constants.ErrorCode;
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

import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * @author inmaytide
 * @since 2026/11/25
 */
@Service
@RequiredArgsConstructor
public class RoleServiceImpl implements RoleService {

    private final RoleRepository roleRepository;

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
                .orderByAsc(Role::getShowOrder);
        String tenantId = TenantScope.isPlatformOperator() ? query.getTenantId() : TenantScope.requireCurrentTenantId();
        if (StringUtils.isNotBlank(tenantId)) {
            wrapper.and(scope -> scope.eq(Role::getTenantId, tenantId)
                    .or(shared -> shared.isNull(Role::getTenantId).eq(Role::getCode, SecurityUtils.ROLE_TENANT_ADMIN)));
        }
        PageDTO<Role> pi = roleRepository.selectPage(new PageDTO<>(query.getPageNumber(), query.getPageSize()), wrapper);
        return PageResult.<RoleVO>withQuery(query)
                .total(pi.getTotal())
                .elements(pi.getRecords().stream().map(converter::toVO).toList())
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
        RoleVO vo = converter.toVO(role);
        vo.setMenuIds(findMenuIds(id));
        vo.setDataPermissions(dataPermissionService.get(id));
        return Optional.of(vo);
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
                throw new ProblemDetailsException(ErrorCode.MENU_NOT_FOUND, "存在无效的菜单");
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
            throw new ProblemDetailsException(ErrorCode.ROLE_NOT_FOUND,
                    "未找到ID为[%s]的角色信息".formatted(roleId));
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
