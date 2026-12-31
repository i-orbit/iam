package com.inmaytide.orbit.iam.module.tenant.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.inmaytide.orbit.framework.core.exception.ErrorCode;
import com.inmaytide.orbit.framework.core.exception.ProblemDetailsException;
import com.inmaytide.orbit.iam.module.menu.service.StandardMenuService;
import com.inmaytide.orbit.iam.module.module.domain.Module;
import com.inmaytide.orbit.iam.module.module.repository.ModuleRepository;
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
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

/**
 * @author inmaytide
 * @since 2026/11/25
 */
@Service
@RequiredArgsConstructor
public class TenantModuleService {

    private final TenantModuleRepository repository;

    private final TenantOrderRepository orderRepository;

    private final TenantOrderModuleRepository orderModuleRepository;

    private final TenantRepository tenantRepository;

    private final StandardMenuService standardMenuService;

    private final ModuleRepository moduleRepository;

    public List<String> listEnabled(String tenantId) {
        Set<String> codes = new TreeSet<>(listExplicitlyEnabled(tenantId));
        codes.addAll(listActiveOrderModules(tenantId));
        for (Module module : listBasicModules()) {
            if (Integer.valueOf(1).equals(module.getStatus())) {
                codes.add(module.getCode());
            } else {
                codes.remove(module.getCode());
            }
        }
        return List.copyOf(codes);
    }

    private List<String> listExplicitlyEnabled(String tenantId) {
        return repository.selectList(Wrappers.<TenantModule>lambdaQuery()
                        .eq(TenantModule::getTenantId, tenantId)
                        .eq(TenantModule::getEnabled, 1))
                .stream()
                .map(TenantModule::getModuleCode)
                .toList();
    }

    /**
     * 已支付且处于服务有效期内的订单所授权的模块。
     */
    private List<String> listActiveOrderModules(String tenantId) {
        List<String> orderIds = listActiveOrderIds(tenantId);
        if (orderIds.isEmpty()) {
            return List.of();
        }
        return orderModuleRepository.selectList(Wrappers.<TenantOrderModule>lambdaQuery()
                        .in(TenantOrderModule::getOrderId, orderIds))
                .stream()
                .map(TenantOrderModule::getModuleCode)
                .toList();
    }

    private List<String> listActiveOrderIds(String tenantId) {
        Instant now = Instant.now();
        return orderRepository.selectList(Wrappers.<TenantOrder>lambdaQuery()
                        .select(TenantOrder::getId)
                        .eq(TenantOrder::getTenantId, tenantId)
                        .eq(TenantOrder::getStatus, TenantOrderStatus.PAID.name())
                        .isNotNull(TenantOrder::getStartAt)
                        .le(TenantOrder::getStartAt, now)
                        .isNotNull(TenantOrder::getEndAt)
                        .gt(TenantOrder::getEndAt, now))
                .stream()
                .map(TenantOrder::getId)
                .toList();
    }

    private List<Module> listBasicModules() {
        return moduleRepository.selectList(Wrappers.<Module>lambdaQuery()
                .eq(Module::getSystemBasic, 1));
    }

    public void ensureBasicMenus(String tenantId) {
        List<String> codes = listBasicModules().stream()
                .filter(module -> Integer.valueOf(1).equals(module.getStatus()))
                .map(Module::getCode)
                .toList();
        standardMenuService.ensureTenantMenus(tenantId, codes);
    }

    /**
     * 订单开通模块后补齐租户菜单。
     */
    public void ensureMenusForModules(String tenantId, Collection<String> moduleCodes) {
        if (StringUtils.isBlank(tenantId) || moduleCodes == null || moduleCodes.isEmpty()) {
            return;
        }
        standardMenuService.ensureTenantMenus(tenantId, moduleCodes);
    }

    public boolean isEnabled(String tenantId, String moduleCode) {
        if (StringUtils.isAnyBlank(tenantId, moduleCode)) {
            return false;
        }
        Module basic = moduleRepository.selectOne(Wrappers.<Module>lambdaQuery()
                .eq(Module::getCode, moduleCode)
                .eq(Module::getSystemBasic, 1));
        if (basic != null) {
            return Integer.valueOf(1).equals(basic.getStatus());
        }
        Long count = repository.selectCount(Wrappers.<TenantModule>lambdaQuery()
                .eq(TenantModule::getTenantId, tenantId)
                .eq(TenantModule::getModuleCode, moduleCode)
                .eq(TenantModule::getEnabled, 1));
        if (count != null && count > 0) {
            return true;
        }
        List<String> orderIds = listActiveOrderIds(tenantId);
        if (orderIds.isEmpty()) {
            return false;
        }
        Long orderCount = orderModuleRepository.selectCount(Wrappers.<TenantOrderModule>lambdaQuery()
                .in(TenantOrderModule::getOrderId, orderIds)
                .eq(TenantOrderModule::getModuleCode, moduleCode));
        return orderCount != null && orderCount > 0;
    }

    /**
     * 查询当前实际拥有指定模块的租户, 包含 License 显式授权与有效订单授权。
     */
    public List<String> listTenantIdsByModule(String moduleCode) {
        if (StringUtils.isBlank(moduleCode)) {
            return List.of();
        }
        Set<String> tenantIds = repository.selectList(Wrappers.<TenantModule>lambdaQuery()
                        .eq(TenantModule::getModuleCode, moduleCode)
                        .eq(TenantModule::getEnabled, 1))
                .stream()
                .map(TenantModule::getTenantId)
                .filter(StringUtils::isNotBlank)
                .collect(Collectors.toCollection(LinkedHashSet::new));
        List<String> orderIds = orderModuleRepository.selectList(Wrappers.<TenantOrderModule>lambdaQuery()
                        .eq(TenantOrderModule::getModuleCode, moduleCode))
                .stream()
                .map(TenantOrderModule::getOrderId)
                .filter(StringUtils::isNotBlank)
                .distinct()
                .toList();
        if (!orderIds.isEmpty()) {
            Instant now = Instant.now();
            orderRepository.selectList(Wrappers.<TenantOrder>lambdaQuery()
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

    @Transactional(rollbackFor = Exception.class)
    public void replaceModules(String tenantId, List<String> moduleCodes) {
        if (StringUtils.isBlank(tenantId)) {
            throw new IllegalArgumentException("租户ID不能为空");
        }
        if (tenantRepository.selectById(tenantId) == null) {
            throw new ProblemDetailsException(ErrorCode.NOT_FOUND,
                    "租户不存在: " + tenantId);
        }
        List<Module> basicModules = listBasicModules();
        Set<String> basicCodes = basicModules.stream().map(Module::getCode).collect(Collectors.toSet());
        List<String> existing = listExplicitlyEnabled(tenantId);
        repository.delete(Wrappers.<TenantModule>lambdaQuery()
                .eq(TenantModule::getTenantId, tenantId)
                .notIn(!basicCodes.isEmpty(), TenantModule::getModuleCode, basicCodes));
        Set<String> codes = moduleCodes == null ? new LinkedHashSet<>() : moduleCodes.stream()
                .filter(StringUtils::isNotBlank)
                .map(String::trim)
                .filter(code -> !basicCodes.contains(code))
                .collect(Collectors.toCollection(LinkedHashSet::new));
        for (String code : codes) {
            TenantModule module = new TenantModule();
            module.setTenantId(tenantId);
            module.setModuleCode(code);
            module.setEnabled(1);
            repository.insert(module);
        }
        Set<String> added = new LinkedHashSet<>(codes);
        added.removeAll(existing);
        basicModules.stream()
                .filter(module -> Integer.valueOf(1).equals(module.getStatus()))
                .map(Module::getCode)
                .forEach(added::add);
        standardMenuService.ensureTenantMenus(tenantId, added);
    }

}
