package com.inmaytide.orbit.iam.module.tenant.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.inmaytide.orbit.framework.core.exception.ProblemDetailsException;
import com.inmaytide.orbit.iam.constants.ErrorCode;
import com.inmaytide.orbit.iam.module.menu.service.StandardMenuService;
import com.inmaytide.orbit.iam.module.module.domain.Module;
import com.inmaytide.orbit.iam.module.module.repository.ModuleRepository;
import com.inmaytide.orbit.iam.module.tenant.domain.TenantModule;
import com.inmaytide.orbit.iam.module.tenant.repository.TenantModuleRepository;
import com.inmaytide.orbit.iam.module.tenant.repository.TenantRepository;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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

    private final TenantRepository tenantRepository;

    private final StandardMenuService standardMenuService;

    private final ModuleRepository moduleRepository;

    public List<String> listEnabled(String tenantId) {
        Set<String> codes = new TreeSet<>(listExplicitlyEnabled(tenantId));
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
        return count != null && count > 0;
    }

    @Transactional(rollbackFor = Exception.class)
    public void replaceModules(String tenantId, List<String> moduleCodes) {
        if (StringUtils.isBlank(tenantId)) {
            throw new IllegalArgumentException("租户ID不能为空");
        }
        if (tenantRepository.selectById(tenantId) == null) {
            throw new ProblemDetailsException(ErrorCode.TENANT_NOT_FOUND,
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
