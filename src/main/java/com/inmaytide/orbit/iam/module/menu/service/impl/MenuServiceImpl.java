package com.inmaytide.orbit.iam.module.menu.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.inmaytide.orbit.framework.core.domain.dto.AffectedResult;
import com.inmaytide.orbit.framework.core.exception.ProblemDetailsException;
import com.inmaytide.orbit.framework.security.SecurityUtils;
import com.inmaytide.orbit.iam.constants.ErrorCode;
import com.inmaytide.orbit.iam.module.module.domain.Module;
import com.inmaytide.orbit.iam.module.module.domain.ModuleOptionVO;
import com.inmaytide.orbit.iam.module.module.repository.ModuleRepository;
import com.inmaytide.orbit.iam.module.menu.converter.MenuConverter;
import com.inmaytide.orbit.iam.module.menu.domain.CreateOrUpdateMenuRequest;
import com.inmaytide.orbit.iam.module.menu.domain.Menu;
import com.inmaytide.orbit.iam.module.menu.domain.MenuQuery;
import com.inmaytide.orbit.iam.module.menu.domain.MenuScopeVO;
import com.inmaytide.orbit.iam.module.menu.domain.MenuType;
import com.inmaytide.orbit.iam.module.menu.domain.MenuVO;
import com.inmaytide.orbit.iam.module.menu.repository.MenuRepository;
import com.inmaytide.orbit.iam.module.menu.service.MenuService;
import com.inmaytide.orbit.iam.module.role.domain.RoleMenu;
import com.inmaytide.orbit.iam.module.role.repository.RoleMenuRepository;
import com.inmaytide.orbit.iam.module.tenant.service.TenantModuleService;
import com.inmaytide.orbit.iam.module.tenant.support.TenantScope;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * @author inmaytide
 * @since 2026/11/30
 */
@Service
@RequiredArgsConstructor
public class MenuServiceImpl implements MenuService {

    private static final String BUILT_IN_MENU_CODE = "ADMIN_MENU";

    private final MenuRepository menuRepository;

    private final ModuleRepository moduleRepository;

    private final TenantModuleService tenantModuleService;

    private final RoleMenuRepository roleMenuRepository;

    private final MenuConverter converter;

    @Override
    public MenuScopeVO managementScope() {
        if (SecurityUtils.isSuperAdministrator()) {
            return new MenuScopeVO(MenuType.ADMIN, null, List.of());
        }
        if (SecurityUtils.isTenantAdministrator()) {
            String tenantId = TenantScope.requireCurrentTenantId();
            return new MenuScopeVO(MenuType.NORMAL, tenantId, moduleOptions(tenantId));
        }
        throw new AccessDeniedException("当前用户无权管理菜单");
    }

    @Override
    public List<MenuVO> tree(MenuQuery query) {
        MenuType scope = resolveScope();
        if (query.getType() != null && query.getType() != scope) {
            throw new AccessDeniedException("无权访问该类型的菜单");
        }
        LambdaQueryWrapper<Menu> wrapper = Wrappers.lambdaQuery(Menu.class)
                .eq(Menu::getType, scope);
        if (scope == MenuType.NORMAL) {
            wrapper.eq(Menu::getTenantId, requireCurrentTenant());
        }
        wrapper.eq(StringUtils.isNotBlank(query.getModuleCode()), Menu::getModuleCode, query.getModuleCode())
                .and(StringUtils.isNotBlank(query.getKeywords()), w -> w
                        .like(Menu::getName, query.getKeywords())
                        .or().like(Menu::getCode, query.getKeywords())
                        .or().like(Menu::getPath, query.getKeywords()))
                .orderByAsc(Menu::getShowOrder)
                .orderByAsc(Menu::getCreatedAt);
        return buildTree(menuRepository.selectList(wrapper));
    }

    @Override
    public MenuVO get(String id) {
        return converter.toVO(requireScoped(id));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public MenuVO create(CreateOrUpdateMenuRequest request) {
        MenuType scope = resolveScope();
        if (request.getType() != null && request.getType() != scope) {
            throw new AccessDeniedException("无权创建该类型的菜单");
        }
        Menu menu = converter.toEntity(request);
        menu.setId(null);
        menu.setType(scope);
        menu.setParentId(normalizeParentId(request.getParentId()));
        menu.setCode(request.getCode().trim());
        menu.setName(request.getName().trim());
        applyScope(menu, scope);
        applyDefaults(menu);
        validateCode(menu, null);
        validateParent(menu, null);
        menuRepository.insert(menu);
        return converter.toVO(menu);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public MenuVO update(CreateOrUpdateMenuRequest request) {
        Menu menu = requireScoped(request.getId());
        if (request.getType() != null && request.getType() != menu.getType()) {
            throw new AccessDeniedException("菜单类型不允许修改");
        }
        menu.setParentId(normalizeParentId(request.getParentId()));
        menu.setCode(request.getCode().trim());
        menu.setName(request.getName().trim());
        menu.setPath(request.getPath());
        menu.setComponent(request.getComponent());
        menu.setIcon(request.getIcon());
        menu.setVisible(request.getVisible() == null ? menu.getVisible() : request.getVisible());
        menu.setStatus(request.getStatus() == null ? menu.getStatus() : request.getStatus());
        menu.setShowOrder(request.getShowOrder() == null ? menu.getShowOrder() : request.getShowOrder());
        if (menu.getType() == MenuType.NORMAL) {
            menu.setModuleCode(request.getModuleCode());
        }
        applyScope(menu, menu.getType());
        validateCode(menu, menu.getId());
        validateParent(menu, menu.getId());
        menuRepository.updateById(menu);
        return converter.toVO(menu);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public AffectedResult delete(String id) {
        Menu menu = requireScoped(id);
        if (menu.getType() == MenuType.ADMIN && BUILT_IN_MENU_CODE.equals(menu.getCode())) {
            throw new ProblemDetailsException(ErrorCode.MENU_BUILT_IN, "内置菜单不允许删除");
        }
        long children = menuRepository.selectCount(Wrappers.<Menu>lambdaQuery().eq(Menu::getParentId, id));
        if (children > 0) {
            throw new ProblemDetailsException(ErrorCode.MENU_HAS_CHILDREN, "请先删除子菜单");
        }
        roleMenuRepository.delete(Wrappers.<RoleMenu>lambdaQuery().eq(RoleMenu::getMenuId, id));
        menuRepository.deleteById(id);
        return AffectedResult.of(1);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public MenuVO updateStatus(String id, Integer status) {
        Menu menu = requireScoped(id);
        menu.setStatus(status != null && status == 1 ? 1 : 0);
        menuRepository.updateById(menu);
        return converter.toVO(menu);
    }

    @Override
    public List<MenuVO> current() {
        if (SecurityUtils.isSuperAdministrator()) {
            return buildTree(menuRepository.selectList(Wrappers.<Menu>lambdaQuery()
                    .eq(Menu::getType, MenuType.ADMIN)
                    .eq(Menu::getStatus, 1)
                    .eq(Menu::getVisible, 1)
                    .orderByAsc(Menu::getShowOrder)
                    .orderByAsc(Menu::getCreatedAt)));
        }
        Optional<String> tenantId = TenantScope.getCurrentTenantId();
        if (tenantId.isEmpty()) {
            return List.of();
        }
        List<String> modules = tenantModuleService.listEnabled(tenantId.get());
        if (modules.isEmpty()) {
            return List.of();
        }
        String userId = SecurityUtils.getCurrentAuthenticatedUserId().orElse(null);
        if (StringUtils.isBlank(userId)) {
            return List.of();
        }
        List<String> menuIds = menuRepository.findMenuIdsByUserId(userId);
        if (menuIds.isEmpty()) {
            return List.of();
        }
        return buildTree(menuRepository.selectList(Wrappers.<Menu>lambdaQuery()
                .eq(Menu::getType, MenuType.NORMAL)
                .eq(Menu::getTenantId, tenantId.get())
                .in(Menu::getModuleCode, modules)
                .in(Menu::getId, menuIds)
                .eq(Menu::getStatus, 1)
                .eq(Menu::getVisible, 1)
                .orderByAsc(Menu::getShowOrder)
                .orderByAsc(Menu::getCreatedAt)));
    }

    private void applyScope(Menu menu, MenuType scope) {
        if (scope == MenuType.ADMIN) {
            menu.setTenantId(null);
            menu.setModuleCode(null);
            return;
        }
        String tenantId = requireCurrentTenant();
        menu.setTenantId(tenantId);
        validateModule(tenantId, menu.getModuleCode());
        menu.setModuleCode(menu.getModuleCode().trim());
    }

    private void applyDefaults(Menu menu) {
        if (menu.getVisible() == null) {
            menu.setVisible(1);
        }
        if (menu.getStatus() == null) {
            menu.setStatus(1);
        }
        if (menu.getShowOrder() == null) {
            menu.setShowOrder(0);
        }
    }

    private Menu requireScoped(String id) {
        Menu menu = menuRepository.selectById(id);
        if (menu == null) {
            throw new ProblemDetailsException(ErrorCode.MENU_NOT_FOUND, "未找到ID为[%s]的菜单".formatted(id));
        }
        MenuType scope = resolveScope();
        if (menu.getType() != scope) {
            throw new AccessDeniedException("无权访问该菜单");
        }
        if (scope == MenuType.NORMAL && !Objects.equals(menu.getTenantId(), requireCurrentTenant())) {
            throw new AccessDeniedException("无权访问其他租户的菜单");
        }
        return menu;
    }

    private MenuType resolveScope() {
        if (SecurityUtils.isSuperAdministrator()) {
            return MenuType.ADMIN;
        }
        if (SecurityUtils.isTenantAdministrator()) {
            return MenuType.NORMAL;
        }
        throw new AccessDeniedException("当前用户无权管理菜单");
    }

    private String requireCurrentTenant() {
        return TenantScope.requireCurrentTenantId();
    }

    private void validateModule(String tenantId, String moduleCode) {
        if (StringUtils.isBlank(moduleCode)) {
            throw new ProblemDetailsException(ErrorCode.MENU_MODULE_REQUIRED, "正常菜单必须关联功能模块");
        }
        String code = moduleCode.trim();
        Module module = moduleRepository.selectOne(Wrappers.<Module>lambdaQuery()
                .eq(Module::getCode, code)
                .eq(Module::getStatus, 1));
        if (module == null) {
            throw new ProblemDetailsException(ErrorCode.MODULE_NOT_FOUND, "功能模块[%s]不存在或已禁用".formatted(code));
        }
        if (!tenantModuleService.isEnabled(tenantId, code)) {
            throw new ProblemDetailsException(ErrorCode.MODULE_NOT_ENABLED_FOR_TENANT,
                    "租户未开通功能模块[%s]".formatted(code));
        }
    }

    private void validateCode(Menu menu, String excludeId) {
        LambdaQueryWrapper<Menu> wrapper = Wrappers.<Menu>lambdaQuery()
                .eq(Menu::getType, menu.getType())
                .eq(Menu::getCode, menu.getCode())
                .ne(StringUtils.isNotBlank(excludeId), Menu::getId, excludeId);
        if (menu.getType() == MenuType.ADMIN) {
            wrapper.isNull(Menu::getTenantId);
        } else {
            wrapper.eq(Menu::getTenantId, menu.getTenantId());
        }
        if (menuRepository.selectCount(wrapper) > 0) {
            throw new ProblemDetailsException(ErrorCode.MENU_CODE_DUPLICATED,
                    "菜单编码[%s]已存在".formatted(menu.getCode()));
        }
    }

    private void validateParent(Menu menu, String currentId) {
        if (StringUtils.isBlank(menu.getParentId())) {
            menu.setParentId(null);
            return;
        }
        Menu parent = menuRepository.selectById(menu.getParentId());
        if (parent == null) {
            throw new ProblemDetailsException(ErrorCode.MENU_PARENT_NOT_FOUND, "父级菜单不存在");
        }
        if (parent.getType() != menu.getType()) {
            throw new ProblemDetailsException(ErrorCode.MENU_PARENT_INVALID, "父级菜单类型不一致");
        }
        if (menu.getType() == MenuType.NORMAL && !Objects.equals(parent.getTenantId(), menu.getTenantId())) {
            throw new ProblemDetailsException(ErrorCode.MENU_PARENT_INVALID, "父级菜单不属于当前租户");
        }
        if (StringUtils.isNotBlank(currentId) && Objects.equals(parent.getId(), currentId)) {
            throw new ProblemDetailsException(ErrorCode.MENU_PARENT_INVALID, "父级菜单不能是自身");
        }
        String cursor = parent.getParentId();
        int guard = 0;
        while (StringUtils.isNotBlank(cursor) && guard++ < 100) {
            if (StringUtils.isNotBlank(currentId) && Objects.equals(cursor, currentId)) {
                throw new ProblemDetailsException(ErrorCode.MENU_PARENT_INVALID, "父级菜单不能是自身的子菜单");
            }
            Menu ancestor = menuRepository.selectById(cursor);
            if (ancestor == null) {
                break;
            }
            cursor = ancestor.getParentId();
        }
    }

    private String normalizeParentId(String parentId) {
        return StringUtils.isBlank(parentId) ? null : parentId.trim();
    }

    private List<MenuVO> buildTree(List<Menu> menus) {
        Map<String, MenuVO> nodes = new LinkedHashMap<>();
        for (Menu menu : menus) {
            nodes.put(menu.getId(), converter.toVO(menu));
        }
        List<MenuVO> roots = new ArrayList<>();
        for (MenuVO node : nodes.values()) {
            MenuVO parent = node.getParentId() == null ? null : nodes.get(node.getParentId());
            if (parent == null) {
                roots.add(node);
            } else {
                parent.getChildren().add(node);
            }
        }
        return roots;
    }

    private List<ModuleOptionVO> moduleOptions(String tenantId) {
        List<String> codes = tenantModuleService.listEnabled(tenantId);
        if (codes.isEmpty()) {
            return List.of();
        }
        Map<String, String> names = moduleRepository.selectList(Wrappers.<Module>lambdaQuery()
                        .in(Module::getCode, codes)
                        .eq(Module::getStatus, 1))
                .stream()
                .collect(Collectors.toMap(Module::getCode, Module::getName, (a, b) -> a));
        return codes.stream()
                .filter(names::containsKey)
                .map(code -> new ModuleOptionVO(code, names.get(code)))
                .toList();
    }

}
