package com.inmaytide.orbit.iam.module.tenant.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.PageDTO;
import com.inmaytide.orbit.framework.core.domain.dto.PageResult;
import com.inmaytide.orbit.framework.core.exception.ErrorCode;
import com.inmaytide.orbit.framework.core.exception.ProblemDetailsException;
import com.inmaytide.orbit.framework.security.SecurityUtils;
import com.inmaytide.orbit.iam.module.tenant.converter.TenantConverter;
import com.inmaytide.orbit.iam.module.tenant.domain.CreateOrUpdateTenantRequest;
import com.inmaytide.orbit.iam.module.tenant.domain.CreatedTenantVO;
import com.inmaytide.orbit.iam.module.tenant.domain.DeploymentMode;
import com.inmaytide.orbit.iam.module.tenant.domain.Tenant;
import com.inmaytide.orbit.iam.module.tenant.domain.TenantQuery;
import com.inmaytide.orbit.iam.module.tenant.domain.TenantQuotaDefinitionVO;
import com.inmaytide.orbit.iam.module.tenant.domain.TenantQuotaVO;
import com.inmaytide.orbit.iam.module.tenant.domain.TenantVO;
import com.inmaytide.orbit.iam.module.tenant.repository.TenantRepository;
import com.inmaytide.orbit.iam.module.tenant.service.TenantAdministratorProvisioner;
import com.inmaytide.orbit.iam.module.tenant.service.TenantEntitlementService;
import com.inmaytide.orbit.iam.module.tenant.service.TenantModuleService;
import com.inmaytide.orbit.iam.module.tenant.service.TenantService;
import com.inmaytide.orbit.iam.module.tenant.support.TenantNames;
import com.inmaytide.orbit.iam.module.tenant.service.TenantWelcomeOutbox;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static com.inmaytide.orbit.framework.core.exception.ErrorCode.CONFLICT;

/**
 * @author inmaytide
 * @since 2026/11/25
 */
@Service
@RequiredArgsConstructor
public class TenantServiceImpl implements TenantService {

    private final TenantRepository repository;

    private final TenantConverter converter;

    private final TenantModuleService tenantModuleService;

    private final TenantAdministratorProvisioner administratorProvisioner;

    private final TenantEntitlementService entitlementService;

    private final TenantWelcomeOutbox welcomes;

    @Override
    public PageResult<TenantVO> pagination(TenantQuery query) {
        LambdaQueryWrapper<Tenant> wrapper = Wrappers.lambdaQuery(Tenant.class)
                .eq(query.getStatus() != null, Tenant::getStatus, query.getStatus())
                .eq(StringUtils.isNotBlank(query.getDeploymentMode()),
                        Tenant::getDeploymentMode, query.getDeploymentMode())
                .and(StringUtils.isNotBlank(query.getKeywords()), w -> w
                        .like(Tenant::getCode, query.getKeywords())
                        .or().like(Tenant::getName, query.getKeywords())
                        .or().like(Tenant::getShortName, query.getKeywords()))
                .orderByAsc(Tenant::getCode);
        PageDTO<Tenant> page = repository.selectPage(
                new PageDTO<>(query.getPageNumber(), query.getPageSize()), wrapper);
        List<TenantVO> elements = page.getRecords().stream().map(converter::toVO).toList();
        applyQuotas(elements, page.getRecords());
        return PageResult.<TenantVO>withQuery(query)
                .total(page.getTotal())
                .elements(elements)
                .build();
    }

    @Override
    public Optional<TenantVO> get(String id) {
        Tenant tenant = repository.selectById(id);
        if (tenant == null) {
            return Optional.empty();
        }
        TenantVO vo = converter.toVO(tenant);
        applyQuotas(List.of(vo), List.of(tenant));
        return Optional.of(vo);
    }

    @Override
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.REPEATABLE_READ)
    public CreatedTenantVO create(CreateOrUpdateTenantRequest request) {
        validate(request, null);
        Tenant tenant = converter.toEntity(request);
        tenant.setId(null);
        tenant.setCode(request.getCode().trim());
        tenant.setName(request.getName().trim());
        tenant.setShortName(TenantNames.normalizeShortName(request.getShortName(), tenant.getName()));
        tenant.setContactName(request.getContactName().trim());
        tenant.setContactPhone(request.getContactPhone().trim());
        tenant.setContactEmail(request.getContactEmail().trim());
        if (tenant.getStatus() == null) {
            tenant.setStatus(1);
        }
        if (StringUtils.isBlank(tenant.getDeploymentMode())) {
            tenant.setDeploymentMode(DeploymentMode.PRIVATE.name());
        }
        try {
            repository.insert(tenant);
        } catch (DuplicateKeyException e) {
            throw new IllegalArgumentException("租户编码已存在: " + tenant.getCode());
        }
        var administrator = administratorProvisioner.create(tenant);
        tenantModuleService.ensureBasicMenus(tenant.getId());
        CreatedTenantVO result = converter.toCreatedVO(tenant);
        applyQuotas(List.of(result), List.of(tenant));
        result.setAdministratorUsername(tenant.getContactPhone());
        result.setAdministratorInitialPassword(administrator.initialPassword());
        welcomes.enqueue(result, administrator.id());
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public TenantVO update(CreateOrUpdateTenantRequest request) {
        Tenant existing = repository.selectById(request.getId());
        if (existing == null) {
            throw new ProblemDetailsException(com.inmaytide.orbit.framework.core.exception.ErrorCode.NOT_FOUND,
                    "租户不存在: " + request.getId());
        }
        validate(request, request.getId());
        Tenant tenant = converter.toEntity(request);
        tenant.setCode(request.getCode().trim());
        tenant.setName(request.getName().trim());
        tenant.setShortName(request.getShortName() == null
                ? existing.getShortName()
                : TenantNames.normalizeShortName(request.getShortName(), tenant.getName()));
        tenant.setContactName(request.getContactName().trim());
        tenant.setContactPhone(request.getContactPhone().trim());
        tenant.setContactEmail(request.getContactEmail().trim());
        tenant.setVersion(existing.getVersion());
        try {
            if (repository.updateById(tenant) == 0) {
                throw new ProblemDetailsException(CONFLICT, "租户信息已被修改, 请刷新后重试");
            }
        } catch (DuplicateKeyException e) {
            throw new IllegalArgumentException("租户编码已存在: " + tenant.getCode());
        }
        return get(tenant.getId()).orElseThrow();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public TenantVO updateStatus(String id, Integer status) {
        if (status == null || (status != 0 && status != 1)) {
            throw new IllegalArgumentException("租户状态只能为 0 或 1");
        }
        Tenant existing = repository.selectById(id);
        if (existing == null) {
            throw new ProblemDetailsException(com.inmaytide.orbit.framework.core.exception.ErrorCode.NOT_FOUND, "租户不存在: " + id);
        }
        existing.setStatus(status);
        if (repository.updateById(existing) == 0) {
            throw new ProblemDetailsException(CONFLICT, "租户信息已被修改, 请刷新后重试");
        }
        return get(id).orElseThrow();
    }

    @Override
    public Optional<TenantVO> getCurrentTenant() {
        return SecurityUtils.getCurrentTenantId().flatMap(this::get);
    }

    @Override
    public List<TenantQuotaDefinitionVO> quotaDefinitions() {
        return entitlementService.listQuotaDefinitions();
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void lock(String id) {
        if (repository.selectOne(Wrappers.<Tenant>lambdaQuery().select(Tenant::getId).eq(Tenant::getId, id).last("FOR UPDATE")) == null) {
            throw new ProblemDetailsException(ErrorCode.NOT_FOUND);
        }
    }

    private void applyQuotas(List<TenantVO> elements, List<Tenant> tenants) {
        Map<String, List<TenantQuotaVO>> quotas = entitlementService.resolveQuotas(tenants);
        for (TenantVO element : elements) {
            List<TenantQuotaVO> values = quotas.get(element.getId());
            if (values == null) {
                continue;
            }
            element.setQuotas(values);
            if (hasQuota(values, TenantEntitlementService.QUOTA_MAX_USERS)) {
                element.setMaxUsers(toInteger(TenantEntitlementService.findQuotaValue(values,
                        TenantEntitlementService.QUOTA_MAX_USERS)));
            }
            if (hasQuota(values, TenantEntitlementService.QUOTA_MAX_ONLINE_USERS)) {
                element.setMaxOnlineUsers(toInteger(TenantEntitlementService.findQuotaValue(values,
                        TenantEntitlementService.QUOTA_MAX_ONLINE_USERS)));
            }
        }
    }

    private static boolean hasQuota(List<TenantQuotaVO> quotas, String code) {
        return quotas.stream().anyMatch(quota -> code.equals(quota.getCode()));
    }

    private static Integer toInteger(Long value) {
        if (value == null) {
            return null;
        }
        return value > Integer.MAX_VALUE ? Integer.MAX_VALUE : value.intValue();
    }

    private void validate(CreateOrUpdateTenantRequest request, String excludeId) {
        if (StringUtils.isBlank(request.getCode())) {
            throw new IllegalArgumentException("租户编码不能为空");
        }
        if (StringUtils.isBlank(request.getName())) {
            throw new IllegalArgumentException("租户名称不能为空");
        }
        String code = request.getCode().trim();
        Long count = repository.selectCount(Wrappers.<Tenant>lambdaQuery()
                .eq(Tenant::getCode, code)
                .ne(StringUtils.isNotBlank(excludeId), Tenant::getId, excludeId));
        if (count != null && count > 0) {
            throw new IllegalArgumentException("租户编码已存在: " + code);
        }
        if (StringUtils.isNotBlank(request.getDeploymentMode())) {
            try {
                DeploymentMode.valueOf(request.getDeploymentMode().trim());
            } catch (IllegalArgumentException e) {
                throw new IllegalArgumentException("不支持的部署模式: " + request.getDeploymentMode());
            }
        }
        if (request.getStatus() != null && request.getStatus() != 0 && request.getStatus() != 1) {
            throw new IllegalArgumentException("租户状态只能为 0 或 1");
        }
        if (TenantNames.isTooLong(request.getShortName())) {
            throw new IllegalArgumentException("租户简称最多4个字");
        }
    }

}
