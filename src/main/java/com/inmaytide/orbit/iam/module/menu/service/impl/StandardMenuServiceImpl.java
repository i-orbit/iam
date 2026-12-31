package com.inmaytide.orbit.iam.module.menu.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.inmaytide.orbit.framework.core.domain.dto.AffectedResult;
import com.inmaytide.orbit.framework.core.domain.dto.TreeNode;
import com.inmaytide.orbit.framework.core.exception.ProblemDetailsException;
import com.inmaytide.orbit.iam.constants.ErrorCode;
import com.inmaytide.orbit.iam.module.menu.converter.StandardMenuConverter;
import com.inmaytide.orbit.iam.module.menu.domain.CreateOrUpdateStandardMenuRequest;
import com.inmaytide.orbit.iam.module.menu.domain.Menu;
import com.inmaytide.orbit.iam.module.menu.domain.MenuType;
import com.inmaytide.orbit.iam.module.menu.domain.StandardMenu;
import com.inmaytide.orbit.iam.module.menu.domain.StandardMenuVO;
import com.inmaytide.orbit.iam.module.menu.repository.MenuRepository;
import com.inmaytide.orbit.iam.module.menu.repository.StandardMenuRepository;
import com.inmaytide.orbit.iam.module.menu.service.StandardMenuService;
import com.inmaytide.orbit.iam.module.module.domain.Module;
import com.inmaytide.orbit.iam.module.module.repository.ModuleRepository;
import com.inmaytide.orbit.iam.module.tenant.domain.Tenant;
import com.inmaytide.orbit.iam.module.tenant.domain.TenantModule;
import com.inmaytide.orbit.iam.module.tenant.domain.TenantOrder;
import com.inmaytide.orbit.iam.module.tenant.domain.TenantOrderModule;
import com.inmaytide.orbit.iam.module.tenant.domain.TenantOrderStatus;
import com.inmaytide.orbit.iam.module.tenant.repository.TenantModuleRepository;
import com.inmaytide.orbit.iam.module.tenant.repository.TenantOrderModuleRepository;
import com.inmaytide.orbit.iam.module.tenant.repository.TenantOrderRepository;
import com.inmaytide.orbit.iam.module.tenant.repository.TenantRepository;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * @author inmaytide
 * @since 2026/12/03
 */
@Service
@RequiredArgsConstructor
public class StandardMenuServiceImpl implements StandardMenuService {

    private static final Logger log = LoggerFactory.getLogger(StandardMenuServiceImpl.class);

    private static final String TARGET_BLANK = "_blank";

    private static final String TARGET_SELF = "_self";

    private final StandardMenuRepository repository;

    private final MenuRepository menuRepository;

    private final ModuleRepository moduleRepository;

    private final TenantModuleRepository tenantModuleRepository;

    private final TenantOrderRepository tenantOrderRepository;

    private final TenantOrderModuleRepository tenantOrderModuleRepository;

    private final TenantRepository tenantRepository;

    private final StandardMenuConverter converter;

    @Override
    public List<TreeNode<StandardMenuVO>> tree(String moduleCode) {
        String code = requireModule(moduleCode).getCode();
        return buildTree(selectByModules(List.of(code)));
    }

    @Override
    public StandardMenuVO get(String id) {
        return converter.toVO(require(id));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public StandardMenuVO create(CreateOrUpdateStandardMenuRequest request) {
        String moduleCode = requireModule(request.getModuleCode()).getCode();
        StandardMenu menu = converter.toEntity(request);
        menu.setId(null);
        menu.setModuleCode(moduleCode);
        menu.setParentId(normalizeParentId(request.getParentId()));
        menu.setCode(request.getCode().trim());
        menu.setName(request.getName().trim());
        menu.setTarget(normalizeTarget(request.getTarget()));
        applyDefaults(menu);
        validateCode(menu, null);
        validateParent(menu, null);
        repository.insert(menu);
        return converter.toVO(menu);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public StandardMenuVO update(CreateOrUpdateStandardMenuRequest request) {
        StandardMenu menu = require(request.getId());
        if (!Objects.equals(StringUtils.trimToEmpty(request.getModuleCode()), menu.getModuleCode())) {
            throw new ProblemDetailsException(ErrorCode.STANDARD_MENU_MODULE_IMMUTABLE,
                    "标准菜单所属功能模块不允许修改");
        }
        menu.setParentId(normalizeParentId(request.getParentId()));
        menu.setCode(request.getCode().trim());
        menu.setName(request.getName().trim());
        menu.setPath(request.getPath());
        menu.setTarget(normalizeTarget(request.getTarget()));
        menu.setComponent(request.getComponent());
        menu.setIcon(request.getIcon());
        menu.setVisible(request.getVisible() == null ? menu.getVisible() : request.getVisible());
        menu.setStatus(request.getStatus() == null ? menu.getStatus() : request.getStatus());
        menu.setShowOrder(request.getShowOrder() == null ? menu.getShowOrder() : request.getShowOrder());
        validateCode(menu, menu.getId());
        validateParent(menu, menu.getId());
        repository.updateById(menu);
        return converter.toVO(menu);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public AffectedResult delete(String id) {
        require(id);
        long children = repository.selectCount(Wrappers.<StandardMenu>lambdaQuery()
                .eq(StandardMenu::getParentId, id));
        if (children > 0) {
            throw new ProblemDetailsException(ErrorCode.STANDARD_MENU_HAS_CHILDREN, "请先删除子菜单");
        }
        repository.deleteById(id);
        return AffectedResult.of(1);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public AffectedResult syncToTenants(String moduleCode) {
        Module module = requireModule(moduleCode);
        String code = module.getCode();
        List<String> tenantIds = Integer.valueOf(1).equals(module.getSystemBasic())
                ? listTenantIds()
                : listTenantIdsByModule(code);
        List<StandardMenu> templates = selectByModules(List.of(code));
        int affected = 0;
        for (String tenantId : tenantIds) {
            affected += syncTenant(tenantId, templates, true);
        }
        log.info("【标准菜单-同步】{moduleCode: {}, tenants: {}, affected: {}}", code, tenantIds.size(), affected);
        return AffectedResult.of(affected);
    }

    @Override
    public void ensureBasicModuleMenus(String moduleCode) {
        List<StandardMenu> templates = selectByModules(List.of(moduleCode));
        if (templates.isEmpty()) {
            return;
        }
        for (String tenantId : listTenantIds()) {
            syncTenant(tenantId, templates, false);
        }
    }

    private List<String> listTenantIds() {
        return tenantRepository.selectList(Wrappers.<Tenant>lambdaQuery().select(Tenant::getId))
                .stream()
                .map(Tenant::getId)
                .toList();
    }

    /**
     * 模块实际开通的租户: License 显式授权 + 处于有效期内的已支付订单授权。
     */
    private List<String> listTenantIdsByModule(String moduleCode) {
        Set<String> tenantIds = tenantModuleRepository.selectList(Wrappers.<TenantModule>lambdaQuery()
                        .eq(TenantModule::getModuleCode, moduleCode)
                        .eq(TenantModule::getEnabled, 1))
                .stream()
                .map(TenantModule::getTenantId)
                .filter(StringUtils::isNotBlank)
                .collect(Collectors.toCollection(LinkedHashSet::new));
        List<String> orderIds = tenantOrderModuleRepository.selectList(Wrappers.<TenantOrderModule>lambdaQuery()
                        .eq(TenantOrderModule::getModuleCode, moduleCode))
                .stream()
                .map(TenantOrderModule::getOrderId)
                .filter(StringUtils::isNotBlank)
                .distinct()
                .toList();
        if (!orderIds.isEmpty()) {
            Instant now = Instant.now();
            tenantOrderRepository.selectList(Wrappers.<TenantOrder>lambdaQuery()
                            .in(TenantOrder::getId, orderIds)
                            .eq(TenantOrder::getStatus, TenantOrderStatus.PAID.name())
                            .isNotNull(TenantOrder::getStartAt)
                            .le(TenantOrder::getStartAt, now)
                            .isNotNull(TenantOrder::getEndAt)
                            .gt(TenantOrder::getEndAt, now))
                    .stream()
                    .map(TenantOrder::getTenantId)
                    .filter(StringUtils::isNotBlank)
                    .forEach(tenantIds::add);
        }
        return List.copyOf(tenantIds);
    }

    @Override
    public void ensureTenantMenus(String tenantId, Collection<String> moduleCodes) {
        if (StringUtils.isBlank(tenantId) || moduleCodes == null || moduleCodes.isEmpty()) {
            return;
        }
        List<String> codes = moduleCodes.stream()
                .filter(StringUtils::isNotBlank)
                .map(String::trim)
                .distinct()
                .toList();
        if (codes.isEmpty()) {
            return;
        }
        int affected = syncTenant(tenantId, selectByModules(codes), false);
        log.info("【标准菜单-派生】{tenantId: {}, modules: {}, affected: {}}", tenantId, codes, affected);
    }

    private int syncTenant(String tenantId, List<StandardMenu> templates, boolean overwrite) {
        if (templates.isEmpty()) {
            return 0;
        }
        Map<String, StandardMenu> templateById = new HashMap<>();
        Map<String, List<StandardMenu>> childrenByParent = new LinkedHashMap<>();
        List<StandardMenu> roots = new ArrayList<>();
        for (StandardMenu template : templates) {
            templateById.put(template.getId(), template);
        }
        for (StandardMenu template : templates) {
            if (template.getParentId() == null || !templateById.containsKey(template.getParentId())) {
                roots.add(template);
            } else {
                childrenByParent.computeIfAbsent(template.getParentId(), key -> new ArrayList<>())
                        .add(template);
            }
        }
        List<Menu> tenantMenus = menuRepository.selectList(Wrappers.<Menu>lambdaQuery()
                .eq(Menu::getTenantId, tenantId));
        Map<String, Menu> byStandardId = new HashMap<>();
        Map<String, Menu> byCode = new HashMap<>();
        for (Menu menu : tenantMenus) {
            if (StringUtils.isNotBlank(menu.getStandardMenuId())) {
                byStandardId.putIfAbsent(menu.getStandardMenuId(), menu);
            }
            byCode.putIfAbsent(menu.getCode(), menu);
        }
        Map<String, String> tenantMenuIds = new HashMap<>();
        int affected = 0;
        for (StandardMenu root : roots) {
            affected += copyTemplate(root, null, childrenByParent, byStandardId, byCode, tenantMenuIds,
                    tenantId, overwrite);
        }
        return affected;
    }

    private int copyTemplate(StandardMenu template, String parentTenantMenuId,
                             Map<String, List<StandardMenu>> childrenByParent,
                             Map<String, Menu> byStandardId, Map<String, Menu> byCode,
                             Map<String, String> tenantMenuIds, String tenantId, boolean overwrite) {
        int affected = 0;
        Menu existing = byStandardId.get(template.getId());
        if (existing == null) {
            Menu sameCode = byCode.get(template.getCode());
            if (sameCode != null) {
                tenantMenuIds.put(template.getId(), sameCode.getId());
                log.warn("【标准菜单-派生】菜单编码已存在，跳过 {tenantId: {}, code: {}, type: {}}",
                        tenantId, template.getCode(), sameCode.getType());
            } else {
                Menu menu = new Menu();
                menu.setType(MenuType.NORMAL);
                menu.setTenantId(tenantId);
                menu.setModuleCode(template.getModuleCode());
                menu.setStandardMenuId(template.getId());
                menu.setParentId(parentTenantMenuId);
                menu.setCode(template.getCode());
                menu.setName(template.getName());
                menu.setPath(template.getPath());
                menu.setTarget(template.getTarget());
                menu.setComponent(template.getComponent());
                menu.setIcon(template.getIcon());
                menu.setVisible(template.getVisible());
                menu.setStatus(template.getStatus());
                menu.setShowOrder(template.getShowOrder());
                menuRepository.insert(menu);
                tenantMenuIds.put(template.getId(), menu.getId());
                byCode.putIfAbsent(menu.getCode(), menu);
                affected++;
            }
        } else {
            tenantMenuIds.put(template.getId(), existing.getId());
            if (overwrite) {
                existing.setParentId(parentTenantMenuId);
                existing.setName(template.getName());
                existing.setPath(template.getPath());
                existing.setTarget(template.getTarget());
                existing.setComponent(template.getComponent());
                existing.setIcon(template.getIcon());
                existing.setVisible(template.getVisible());
                existing.setStatus(template.getStatus());
                existing.setShowOrder(template.getShowOrder());
                menuRepository.updateById(existing);
                affected++;
            }
        }
        List<StandardMenu> children = childrenByParent.get(template.getId());
        if (children != null) {
            String tenantParentId = tenantMenuIds.get(template.getId());
            for (StandardMenu child : children) {
                affected += copyTemplate(child, tenantParentId, childrenByParent, byStandardId, byCode,
                        tenantMenuIds, tenantId, overwrite);
            }
        }
        return affected;
    }

    private List<StandardMenu> selectByModules(Collection<String> moduleCodes) {
        return repository.selectList(Wrappers.<StandardMenu>lambdaQuery()
                .in(StandardMenu::getModuleCode, moduleCodes)
                .orderByAsc(StandardMenu::getShowOrder)
                .orderByAsc(StandardMenu::getCreatedAt));
    }

    private List<TreeNode<StandardMenuVO>> buildTree(List<StandardMenu> menus) {
        Map<String, TreeNode<StandardMenuVO>> nodes = new LinkedHashMap<>();
        for (StandardMenu menu : menus) {
            nodes.put(menu.getId(), converter.toTreeNode(converter.toVO(menu)));
        }
        List<TreeNode<StandardMenuVO>> roots = new ArrayList<>();
        for (StandardMenu menu : menus) {
            TreeNode<StandardMenuVO> parent = menu.getParentId() == null
                    ? null : nodes.get(menu.getParentId());
            if (parent == null) {
                roots.add(nodes.get(menu.getId()));
            } else {
                parent.getChildren().add(nodes.get(menu.getId()));
            }
        }
        return roots;
    }

    private StandardMenu require(String id) {
        StandardMenu menu = repository.selectById(id);
        if (menu == null) {
            throw new ProblemDetailsException(com.inmaytide.orbit.framework.core.exception.ErrorCode.NOT_FOUND,
                    "未找到ID为[%s]的标准菜单".formatted(id));
        }
        return menu;
    }

    private Module requireModule(String moduleCode) {
        if (StringUtils.isBlank(moduleCode)) {
            throw new ProblemDetailsException(com.inmaytide.orbit.framework.core.exception.ErrorCode.NOT_FOUND, "功能模块编码不能为空");
        }
        String code = moduleCode.trim();
        Module module = moduleRepository.selectOne(Wrappers.<Module>lambdaQuery()
                .eq(Module::getCode, code));
        if (module == null) {
            throw new ProblemDetailsException(com.inmaytide.orbit.framework.core.exception.ErrorCode.NOT_FOUND,
                    "功能模块[%s]不存在".formatted(code));
        }
        return module;
    }

    private void validateCode(StandardMenu menu, String excludeId) {
        LambdaQueryWrapper<StandardMenu> wrapper = Wrappers.<StandardMenu>lambdaQuery()
                .eq(StandardMenu::getCode, menu.getCode())
                .ne(StringUtils.isNotBlank(excludeId), StandardMenu::getId, excludeId);
        if (repository.selectCount(wrapper) > 0) {
            throw new ProblemDetailsException(ErrorCode.STANDARD_MENU_CODE_DUPLICATED,
                    "标准菜单编码[%s]已存在".formatted(menu.getCode()));
        }
    }

    private void validateParent(StandardMenu menu, String currentId) {
        if (StringUtils.isBlank(menu.getParentId())) {
            menu.setParentId(null);
            return;
        }
        StandardMenu parent = repository.selectById(menu.getParentId());
        if (parent == null) {
            throw new ProblemDetailsException(ErrorCode.STANDARD_MENU_PARENT_INVALID, "父级标准菜单不存在");
        }
        if (!Objects.equals(parent.getModuleCode(), menu.getModuleCode())) {
            throw new ProblemDetailsException(ErrorCode.STANDARD_MENU_PARENT_INVALID,
                    "父级标准菜单不属于同一功能模块");
        }
        if (StringUtils.isNotBlank(currentId) && Objects.equals(parent.getId(), currentId)) {
            throw new ProblemDetailsException(ErrorCode.STANDARD_MENU_PARENT_INVALID, "父级菜单不能是自身");
        }
        String cursor = parent.getParentId();
        int guard = 0;
        while (StringUtils.isNotBlank(cursor) && guard++ < 100) {
            if (StringUtils.isNotBlank(currentId) && Objects.equals(cursor, currentId)) {
                throw new ProblemDetailsException(ErrorCode.STANDARD_MENU_PARENT_INVALID,
                        "父级菜单不能是自身的子菜单");
            }
            StandardMenu ancestor = repository.selectById(cursor);
            if (ancestor == null) {
                break;
            }
            cursor = ancestor.getParentId();
        }
    }

    private String normalizeParentId(String parentId) {
        return StringUtils.isBlank(parentId) ? null : parentId.trim();
    }

    private String normalizeTarget(String target) {
        if (StringUtils.isBlank(target)) {
            return null;
        }
        String value = target.trim();
        if (!TARGET_BLANK.equals(value) && !TARGET_SELF.equals(value)) {
            throw new ProblemDetailsException(ErrorCode.MENU_TARGET_INVALID,
                    "打开方式仅支持 _blank 或 _self");
        }
        return value;
    }

    private void applyDefaults(StandardMenu menu) {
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

}
