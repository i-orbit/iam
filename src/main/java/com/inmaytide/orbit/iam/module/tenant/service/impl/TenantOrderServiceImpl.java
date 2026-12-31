package com.inmaytide.orbit.iam.module.tenant.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.PageDTO;
import com.inmaytide.orbit.framework.core.domain.dto.PageResult;
import com.inmaytide.orbit.framework.core.exception.ErrorCode;
import com.inmaytide.orbit.framework.core.exception.ProblemDetailsException;
import com.inmaytide.orbit.iam.module.module.domain.Module;
import com.inmaytide.orbit.iam.module.module.repository.ModuleRepository;
import com.inmaytide.orbit.iam.module.tenant.converter.TenantOrderConverter;
import com.inmaytide.orbit.iam.module.tenant.domain.CreateOrUpdateTenantOrderRequest;
import com.inmaytide.orbit.iam.module.tenant.domain.TenantOrder;
import com.inmaytide.orbit.iam.module.tenant.domain.TenantOrderModule;
import com.inmaytide.orbit.iam.module.tenant.domain.TenantOrderQuota;
import com.inmaytide.orbit.iam.module.tenant.domain.TenantOrderQuotaRequest;
import com.inmaytide.orbit.iam.module.tenant.domain.TenantOrderQuery;
import com.inmaytide.orbit.iam.module.tenant.domain.TenantOrderStatus;
import com.inmaytide.orbit.iam.module.tenant.domain.TenantOrderType;
import com.inmaytide.orbit.iam.module.tenant.domain.TenantOrderVO;
import com.inmaytide.orbit.iam.module.tenant.domain.TenantQuotaDefinition;
import com.inmaytide.orbit.iam.module.tenant.domain.TenantQuotaVO;
import com.inmaytide.orbit.iam.module.tenant.repository.TenantOrderModuleRepository;
import com.inmaytide.orbit.iam.module.tenant.repository.TenantOrderQuotaRepository;
import com.inmaytide.orbit.iam.module.tenant.repository.TenantOrderRepository;
import com.inmaytide.orbit.iam.module.tenant.repository.TenantQuotaDefinitionRepository;
import com.inmaytide.orbit.iam.module.tenant.repository.TenantRepository;
import com.inmaytide.orbit.iam.module.tenant.service.TenantModuleService;
import com.inmaytide.orbit.iam.module.tenant.service.TenantOrderService;
import com.inmaytide.orbit.iam.module.tenant.support.TenantScope;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import static com.inmaytide.orbit.framework.core.exception.ErrorCode.CONFLICT;

/**
 * @author inmaytide
 * @since 2026/11/25
 */
@Service
@RequiredArgsConstructor
public class TenantOrderServiceImpl implements TenantOrderService {

    private final TenantOrderRepository repository;

    private final TenantOrderModuleRepository orderModuleRepository;

    private final TenantOrderQuotaRepository orderQuotaRepository;

    private final TenantQuotaDefinitionRepository quotaDefinitionRepository;

    private final TenantOrderConverter converter;

    private final TenantRepository tenantRepository;

    private final ModuleRepository moduleRepository;

    private final TenantModuleService tenantModuleService;

    @Override
    public PageResult<TenantOrderVO> pagination(TenantOrderQuery query) {
        LambdaQueryWrapper<TenantOrder> wrapper = Wrappers.lambdaQuery(TenantOrder.class)
                .eq(StringUtils.isNotBlank(query.getOrderNo()), TenantOrder::getOrderNo, query.getOrderNo())
                .eq(StringUtils.isNotBlank(query.getContractNo()), TenantOrder::getContractNo, query.getContractNo())
                .eq(StringUtils.isNotBlank(query.getStatus()), TenantOrder::getStatus, query.getStatus())
                .eq(StringUtils.isNotBlank(query.getOrderType()), TenantOrder::getOrderType, query.getOrderType())
                .and(StringUtils.isNotBlank(query.getKeywords()), w -> w
                        .like(TenantOrder::getOrderNo, query.getKeywords())
                        .or().like(TenantOrder::getContractNo, query.getKeywords())
                        .or().like(TenantOrder::getContractName, query.getKeywords()))
                .orderByDesc(TenantOrder::getCreatedAt);
        TenantScope.applyTenantFilter(wrapper, TenantOrder::getTenantId, query.getTenantId());
        PageDTO<TenantOrder> page = repository.selectPage(
                new PageDTO<>(query.getPageNumber(), query.getPageSize()), wrapper);
        List<TenantOrderVO> elements = page.getRecords().stream().map(converter::toVO).toList();
        fillAuthorization(elements, page.getRecords());
        return PageResult.<TenantOrderVO>withQuery(query)
                .total(page.getTotal())
                .elements(elements)
                .build();
    }

    @Override
    public Optional<TenantOrderVO> get(String id) {
        TenantOrder order = repository.selectById(id);
        if (order == null) {
            return Optional.empty();
        }
        TenantScope.checkOwnership(order.getTenantId());
        return Optional.of(toVO(order));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public TenantOrderVO create(CreateOrUpdateTenantOrderRequest request) {
        validate(request, null);
        TenantOrder order = converter.toEntity(request);
        order.setId(null);
        order.setOrderNo(request.getOrderNo().trim());
        order.setStatus(normalize(order.getStatus(), TenantOrderStatus.PENDING.name()));
        order.setOrderType(normalize(order.getOrderType(), TenantOrderType.NEW.name()));
        order.setCurrency(normalize(order.getCurrency(), "CNY"));
        try {
            repository.insert(order);
        } catch (DuplicateKeyException e) {
            throw new IllegalArgumentException("订单编号已存在: " + order.getOrderNo());
        }
        replaceModules(order.getId(), request.getModules());
        replaceQuotas(order.getId(), request.getQuotas());
        ensureMenusIfActive(order.getId());
        return toVO(repository.selectById(order.getId()));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public TenantOrderVO update(CreateOrUpdateTenantOrderRequest request) {
        TenantOrder existing = repository.selectById(request.getId());
        if (existing == null) {
            throw new ProblemDetailsException(com.inmaytide.orbit.framework.core.exception.ErrorCode.NOT_FOUND,
                    "租户订单不存在: " + request.getId());
        }
        TenantScope.checkOwnership(existing.getTenantId());
        if (!Objects.equals(existing.getTenantId(), request.getTenantId())) {
            throw new IllegalArgumentException("不允许变更订单所属租户");
        }
        validate(request, existing);
        TenantOrder order = converter.toEntity(request);
        order.setTenantId(existing.getTenantId());
        order.setOrderNo(request.getOrderNo().trim());
        order.setStatus(normalize(order.getStatus(), null));
        order.setOrderType(normalize(order.getOrderType(), null));
        order.setCurrency(normalize(order.getCurrency(), null));
        order.setVersion(existing.getVersion());
        try {
            if (repository.updateById(order) == 0) {
                throw new ProblemDetailsException(CONFLICT, "租户订单已被修改, 请刷新后重试");
            }
        } catch (DuplicateKeyException e) {
            throw new IllegalArgumentException("订单编号已存在: " + order.getOrderNo());
        }
        replaceModules(order.getId(), request.getModules());
        replaceQuotas(order.getId(), request.getQuotas());
        ensureMenusIfActive(order.getId());
        return toVO(repository.selectById(order.getId()));
    }

    private void validate(CreateOrUpdateTenantOrderRequest request, TenantOrder existing) {
        if (StringUtils.isBlank(request.getTenantId())) {
            throw new IllegalArgumentException("租户ID不能为空");
        }
        if (tenantRepository.selectById(request.getTenantId()) == null) {
            throw new ProblemDetailsException(ErrorCode.NOT_FOUND,
                    "租户不存在: " + request.getTenantId());
        }
        if (StringUtils.isBlank(request.getOrderNo())) {
            throw new IllegalArgumentException("订单编号不能为空");
        }
        String excludeId = existing == null ? null : existing.getId();
        Long count = repository.selectCount(Wrappers.<TenantOrder>lambdaQuery()
                .eq(TenantOrder::getOrderNo, request.getOrderNo().trim())
                .ne(StringUtils.isNotBlank(excludeId), TenantOrder::getId, excludeId));
        if (count != null && count > 0) {
            throw new IllegalArgumentException("订单编号已存在: " + request.getOrderNo().trim());
        }
        try {
            if (StringUtils.isNotBlank(request.getStatus())) {
                TenantOrderStatus.valueOf(request.getStatus().trim().toUpperCase());
            }
            if (StringUtils.isNotBlank(request.getOrderType())) {
                TenantOrderType.valueOf(request.getOrderType().trim().toUpperCase());
            }
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("订单状态或类型不合法");
        }
        if (request.getContractAmount() != null && request.getContractAmount().signum() < 0) {
            throw new IllegalArgumentException("合同金额不能为负数");
        }

        Instant startAt = request.getStartAt() != null
                ? request.getStartAt() : existing == null ? null : existing.getStartAt();
        Instant endAt = request.getEndAt() != null
                ? request.getEndAt() : existing == null ? null : existing.getEndAt();
        if (startAt != null && endAt != null && !endAt.isAfter(startAt)) {
            throw new IllegalArgumentException("服务结束时间必须晚于开始时间");
        }
        String status = effectiveStatus(request.getStatus(), existing);
        if (TenantOrderStatus.PAID.name().equals(status) && (startAt == null || endAt == null)) {
            throw new IllegalArgumentException("已支付订单必须填写服务开始时间和结束时间");
        }
        validateModules(request.getModules());
        validateQuotas(request.getQuotas());
    }

    private void validateModules(List<String> modules) {
        List<String> codes = normalizeModules(modules);
        if (codes.isEmpty()) {
            return;
        }
        Map<String, Module> byCode = moduleRepository.selectList(Wrappers.<Module>lambdaQuery()
                        .in(Module::getCode, codes))
                .stream()
                .collect(Collectors.toMap(Module::getCode, module -> module, (left, right) -> left));
        for (String code : codes) {
            Module module = byCode.get(code);
            if (module == null) {
                throw new IllegalArgumentException("功能模块不存在: " + code);
            }
            if (!Integer.valueOf(1).equals(module.getStatus())) {
                throw new IllegalArgumentException("功能模块已禁用: " + code);
            }
            if (Integer.valueOf(1).equals(module.getSystemBasic())) {
                throw new IllegalArgumentException("基础功能默认开通，无需在订单中授权: " + code);
            }
        }
    }

    private void validateQuotas(List<TenantOrderQuotaRequest> quotas) {
        if (quotas == null || quotas.isEmpty()) {
            return;
        }
        Set<String> allowed = quotaDefinitionRepository.selectList(Wrappers.<TenantQuotaDefinition>lambdaQuery()
                        .eq(TenantQuotaDefinition::getStatus, 1))
                .stream()
                .map(TenantQuotaDefinition::getCode)
                .collect(Collectors.toSet());
        Set<String> seen = new HashSet<>();
        for (TenantOrderQuotaRequest quota : quotas) {
            if (quota == null || StringUtils.isBlank(quota.getQuotaCode())) {
                throw new IllegalArgumentException("配额编码不能为空");
            }
            String code = quota.getQuotaCode().trim();
            if (!seen.add(code)) {
                throw new IllegalArgumentException("配额编码重复: " + code);
            }
            if (!allowed.contains(code)) {
                throw new IllegalArgumentException("不支持的配额编码: " + code);
            }
            if (quota.getQuotaValue() != null && quota.getQuotaValue() < 0) {
                throw new IllegalArgumentException("配额值不能为负数: " + code);
            }
        }
    }

    private void replaceModules(String orderId, List<String> modules) {
        if (modules == null) {
            return;
        }
        orderModuleRepository.delete(Wrappers.<TenantOrderModule>lambdaQuery()
                .eq(TenantOrderModule::getOrderId, orderId));
        for (String code : normalizeModules(modules)) {
            TenantOrderModule entity = new TenantOrderModule();
            entity.setOrderId(orderId);
            entity.setModuleCode(code);
            orderModuleRepository.insert(entity);
        }
    }

    private void replaceQuotas(String orderId, List<TenantOrderQuotaRequest> quotas) {
        if (quotas == null) {
            return;
        }
        orderQuotaRepository.delete(Wrappers.<TenantOrderQuota>lambdaQuery()
                .eq(TenantOrderQuota::getOrderId, orderId));
        if (quotas.isEmpty()) {
            return;
        }
        Set<String> seen = new HashSet<>();
        for (TenantOrderQuotaRequest quota : quotas) {
            if (quota == null || StringUtils.isBlank(quota.getQuotaCode())) {
                continue;
            }
            String code = quota.getQuotaCode().trim();
            if (!seen.add(code)) {
                continue;
            }
            TenantOrderQuota entity = new TenantOrderQuota();
            entity.setOrderId(orderId);
            entity.setQuotaCode(code);
            entity.setQuotaValue(quota.getQuotaValue());
            orderQuotaRepository.insert(entity);
        }
    }

    private void ensureMenusIfActive(String orderId) {
        TenantOrder order = repository.selectById(orderId);
        if (order == null || !TenantOrderStatus.PAID.name().equals(order.getStatus())) {
            return;
        }
        List<String> modules = orderModuleRepository.selectList(Wrappers.<TenantOrderModule>lambdaQuery()
                        .eq(TenantOrderModule::getOrderId, orderId))
                .stream()
                .map(TenantOrderModule::getModuleCode)
                .toList();
        tenantModuleService.ensureMenusForModules(order.getTenantId(), modules);
    }

    private TenantOrderVO toVO(TenantOrder order) {
        TenantOrderVO vo = converter.toVO(order);
        fillAuthorization(List.of(vo), List.of(order));
        return vo;
    }

    /**
     * 批量装配订单的模块与配额, 避免分页时逐条查询。
     */
    private void fillAuthorization(List<TenantOrderVO> elements, List<TenantOrder> orders) {
        if (elements.isEmpty() || orders.isEmpty()) {
            return;
        }
        List<String> orderIds = orders.stream()
                .map(TenantOrder::getId)
                .filter(StringUtils::isNotBlank)
                .toList();
        Map<String, List<TenantOrderModule>> modulesByOrder = orderModuleRepository
                .selectList(Wrappers.<TenantOrderModule>lambdaQuery()
                        .in(TenantOrderModule::getOrderId, orderIds))
                .stream()
                .collect(Collectors.groupingBy(TenantOrderModule::getOrderId));
        Map<String, List<TenantOrderQuota>> quotasByOrder = orderQuotaRepository
                .selectList(Wrappers.<TenantOrderQuota>lambdaQuery()
                        .in(TenantOrderQuota::getOrderId, orderIds))
                .stream()
                .collect(Collectors.groupingBy(TenantOrderQuota::getOrderId));
        List<TenantQuotaDefinition> definitions = quotaDefinitionRepository
                .selectList(Wrappers.<TenantQuotaDefinition>lambdaQuery()
                        .eq(TenantQuotaDefinition::getStatus, 1)
                        .orderByAsc(TenantQuotaDefinition::getShowOrder)
                        .orderByAsc(TenantQuotaDefinition::getCreatedAt));
        Map<String, TenantOrder> byId = orders.stream()
                .collect(Collectors.toMap(TenantOrder::getId, order -> order, (left, right) -> left));
        for (TenantOrderVO element : elements) {
            TenantOrder order = byId.get(element.getId());
            if (order == null) {
                continue;
            }
            element.setModules(modulesByOrder.getOrDefault(order.getId(), List.of())
                    .stream()
                    .map(TenantOrderModule::getModuleCode)
                    .sorted()
                    .toList());
            Map<String, TenantOrderQuota> quotaByCode = quotasByOrder
                    .getOrDefault(order.getId(), List.of())
                    .stream()
                    .collect(Collectors.toMap(TenantOrderQuota::getQuotaCode, quota -> quota,
                            (left, right) -> left));
            List<TenantQuotaVO> quotas = new ArrayList<>();
            for (TenantQuotaDefinition definition : definitions) {
                TenantOrderQuota quota = quotaByCode.get(definition.getCode());
                if (quota == null) {
                    continue;
                }
                quotas.add(new TenantQuotaVO(definition.getCode(), definition.getName(),
                        definition.getUnit(), quota.getQuotaValue()));
            }
            element.setQuotas(quotas);
        }
    }

    private static List<String> normalizeModules(Collection<String> modules) {
        if (modules == null || modules.isEmpty()) {
            return List.of();
        }
        return modules.stream()
                .filter(StringUtils::isNotBlank)
                .map(String::trim)
                .collect(Collectors.toCollection(LinkedHashSet::new))
                .stream()
                .toList();
    }

    private static String effectiveStatus(String requestedStatus, TenantOrder existing) {
        if (StringUtils.isNotBlank(requestedStatus)) {
            return requestedStatus.trim().toUpperCase();
        }
        return existing == null ? TenantOrderStatus.PENDING.name() : existing.getStatus();
    }

    private static String normalize(String value, String defaultValue) {
        return StringUtils.isBlank(value) ? defaultValue : value.trim().toUpperCase();
    }

}
