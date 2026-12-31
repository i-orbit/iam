package com.inmaytide.orbit.iam.module.module.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.inmaytide.orbit.framework.core.domain.dto.AffectedResult;
import com.inmaytide.orbit.framework.core.exception.ProblemDetailsException;
import com.inmaytide.orbit.iam.constants.ErrorCode;
import com.inmaytide.orbit.iam.module.module.converter.ModuleConverter;
import com.inmaytide.orbit.iam.module.module.domain.CreateOrUpdateModuleRequest;
import com.inmaytide.orbit.iam.module.module.domain.Module;
import com.inmaytide.orbit.iam.module.module.domain.ModuleOptionVO;
import com.inmaytide.orbit.iam.module.module.domain.ModuleQuery;
import com.inmaytide.orbit.iam.module.module.domain.ModuleVO;
import com.inmaytide.orbit.iam.module.module.repository.ModuleRepository;
import com.inmaytide.orbit.iam.module.module.service.ModuleService;
import com.inmaytide.orbit.iam.module.menu.domain.Menu;
import com.inmaytide.orbit.iam.module.menu.domain.StandardMenu;
import com.inmaytide.orbit.iam.module.menu.repository.MenuRepository;
import com.inmaytide.orbit.iam.module.menu.repository.StandardMenuRepository;
import com.inmaytide.orbit.iam.module.menu.service.StandardMenuService;
import com.inmaytide.orbit.iam.module.tenant.domain.TenantModule;
import com.inmaytide.orbit.iam.module.tenant.domain.TenantOrderModule;
import com.inmaytide.orbit.iam.module.tenant.repository.TenantModuleRepository;
import com.inmaytide.orbit.iam.module.tenant.repository.TenantOrderModuleRepository;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * @author inmaytide
 * @since 2026/11/30
 */
@Service
@RequiredArgsConstructor
public class ModuleServiceImpl implements ModuleService {

    private final ModuleRepository repository;

    private final ModuleConverter converter;

    private final MenuRepository menuRepository;

    private final StandardMenuRepository standardMenuRepository;

    private final TenantModuleRepository tenantModuleRepository;

    private final TenantOrderModuleRepository tenantOrderModuleRepository;

    private final StandardMenuService standardMenuService;

    @Override
    public List<ModuleVO> list(ModuleQuery query) {
        LambdaQueryWrapper<Module> wrapper = Wrappers.lambdaQuery(Module.class)
                .eq(query.getStatus() != null, Module::getStatus, query.getStatus())
                .and(StringUtils.isNotBlank(query.getKeywords()), w -> w
                        .like(Module::getCode, query.getKeywords())
                        .or().like(Module::getName, query.getKeywords())
                        .or().like(Module::getDescription, query.getKeywords()))
                .orderByAsc(Module::getShowOrder)
                .orderByAsc(Module::getCreatedAt);
        return repository.selectList(wrapper).stream().map(converter::toVO).toList();
    }

    @Override
    public List<ModuleOptionVO> options() {
        return repository.selectList(Wrappers.<Module>lambdaQuery()
                        .eq(Module::getStatus, 1)
                        .orderByAsc(Module::getShowOrder)
                        .orderByAsc(Module::getCode))
                .stream()
                .map(module -> new ModuleOptionVO(module.getCode(), module.getName(), module.getSystemBasic()))
                .toList();
    }

    @Override
    public ModuleVO get(String id) {
        return converter.toVO(require(id));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ModuleVO create(CreateOrUpdateModuleRequest request) {
        validateCode(request.getCode(), null);
        Module module = converter.toEntity(request);
        module.setId(null);
        module.setCode(request.getCode().trim());
        module.setName(request.getName().trim());
        if (module.getStatus() == null) {
            module.setStatus(1);
        }
        if (module.getShowOrder() == null) {
            module.setShowOrder(0);
        }
        module.setSystemBasic(request.getSystemBasic() == null ? 0 : request.getSystemBasic());
        repository.insert(module);
        if (isActiveBasic(module)) {
            standardMenuService.ensureBasicModuleMenus(module.getCode());
        }
        return converter.toVO(module);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ModuleVO update(CreateOrUpdateModuleRequest request) {
        Module module = require(request.getId());
        validateCode(request.getCode(), module.getId());
        boolean wasActiveBasic = isActiveBasic(module);
        String previousCode = module.getCode();
        module.setCode(request.getCode().trim());
        module.setName(request.getName().trim());
        if (request.getSystemBasic() != null) {
            module.setSystemBasic(request.getSystemBasic());
        }
        module.setDescription(request.getDescription());
        module.setStatus(request.getStatus() == null ? module.getStatus() : request.getStatus());
        module.setShowOrder(request.getShowOrder() == null ? module.getShowOrder() : request.getShowOrder());
        repository.updateById(module);
        if (isActiveBasic(module) && (!wasActiveBasic || !previousCode.equals(module.getCode()))) {
            standardMenuService.ensureBasicModuleMenus(module.getCode());
        }
        return converter.toVO(module);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public AffectedResult delete(String id) {
        Module module = require(id);
        long menuCount = menuRepository.selectCount(Wrappers.<Menu>lambdaQuery()
                .eq(Menu::getModuleCode, module.getCode()));
        long standardMenuCount = standardMenuRepository.selectCount(Wrappers.<StandardMenu>lambdaQuery()
                .eq(StandardMenu::getModuleCode, module.getCode()));
        long tenantCount = tenantModuleRepository.selectCount(Wrappers.<TenantModule>lambdaQuery()
                .eq(TenantModule::getModuleCode, module.getCode()));
        long orderCount = tenantOrderModuleRepository.selectCount(Wrappers.<TenantOrderModule>lambdaQuery()
                .eq(TenantOrderModule::getModuleCode, module.getCode()));
        if (menuCount > 0 || standardMenuCount > 0 || tenantCount > 0 || orderCount > 0) {
            throw new ProblemDetailsException(ErrorCode.MODULE_IN_USE,
                    "功能模块[%s]仍被菜单、租户或订单使用，无法删除".formatted(module.getCode()));
        }
        repository.deleteById(id);
        return AffectedResult.of(1);
    }

    private boolean isActiveBasic(Module module) {
        return Integer.valueOf(1).equals(module.getSystemBasic()) && Integer.valueOf(1).equals(module.getStatus());
    }

    private Module require(String id) {
        Module module = repository.selectById(id);
        if (module == null) {
            throw new ProblemDetailsException(com.inmaytide.orbit.framework.core.exception.ErrorCode.NOT_FOUND,
                    "未找到ID为[%s]的功能模块".formatted(id));
        }
        return module;
    }

    private void validateCode(String code, String excludeId) {
        if (StringUtils.isBlank(code)) {
            throw new ProblemDetailsException(ErrorCode.MODULE_CODE_DUPLICATED, "功能模块编码不能为空");
        }
        LambdaQueryWrapper<Module> wrapper = Wrappers.<Module>lambdaQuery()
                .eq(Module::getCode, code.trim())
                .ne(StringUtils.isNotBlank(excludeId), Module::getId, excludeId);
        if (repository.selectCount(wrapper) > 0) {
            throw new ProblemDetailsException(ErrorCode.MODULE_CODE_DUPLICATED,
                    "功能模块编码[%s]已存在".formatted(code));
        }
    }

}
