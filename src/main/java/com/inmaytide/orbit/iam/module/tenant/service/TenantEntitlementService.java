package com.inmaytide.orbit.iam.module.tenant.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.inmaytide.orbit.iam.module.tenant.domain.Tenant;
import com.inmaytide.orbit.iam.module.tenant.domain.TenantOrder;
import com.inmaytide.orbit.iam.module.tenant.domain.TenantOrderQuota;
import com.inmaytide.orbit.iam.module.tenant.domain.TenantOrderStatus;
import com.inmaytide.orbit.iam.module.tenant.domain.TenantQuotaDefinition;
import com.inmaytide.orbit.iam.module.tenant.domain.TenantQuotaDefinitionVO;
import com.inmaytide.orbit.iam.module.tenant.domain.TenantQuotaVO;
import com.inmaytide.orbit.iam.module.tenant.repository.TenantOrderQuotaRepository;
import com.inmaytide.orbit.iam.module.tenant.repository.TenantOrderRepository;
import com.inmaytide.orbit.iam.module.tenant.repository.TenantQuotaDefinitionRepository;
import com.inmaytide.orbit.iam.module.tenant.repository.TenantRepository;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 租户授权状态、功能模块与配额校验入口。
 *
 * @author inmaytide
 * @since 2026/11/25
 */
@Service
@RequiredArgsConstructor
public class TenantEntitlementService {

    public static final String QUOTA_MAX_USERS = "MAX_USERS";

    public static final String QUOTA_MAX_ONLINE_USERS = "MAX_ONLINE_USERS";

    private final TenantRepository repository;

    private final TenantModuleService tenantModuleService;

    private final TenantOrderRepository orderRepository;

    private final TenantOrderQuotaRepository orderQuotaRepository;

    private final TenantQuotaDefinitionRepository quotaDefinitionRepository;

    public boolean isActive(String tenantId) {
        if (StringUtils.isBlank(tenantId)) {
            return false;
        }
        return isActive(repository.selectById(tenantId));
    }

    public boolean hasModule(String tenantId, String moduleCode) {
        if (StringUtils.isAnyBlank(tenantId, moduleCode)) {
            return false;
        }
        return isActive(repository.selectById(tenantId)) && tenantModuleService.isEnabled(tenantId, moduleCode);
    }

    /**
     * 查询启用的配额定义, 新增配额类型只需追加定义数据。
     */
    public List<TenantQuotaDefinitionVO> listQuotaDefinitions() {
        return listEnabledDefinitions().stream()
                .map(definition -> {
                    TenantQuotaDefinitionVO vo = new TenantQuotaDefinitionVO();
                    vo.setCode(definition.getCode());
                    vo.setName(definition.getName());
                    vo.setUnit(definition.getUnit());
                    vo.setShowOrder(definition.getShowOrder());
                    return vo;
                })
                .toList();
    }

    public List<TenantQuotaVO> resolveQuotas(Tenant tenant) {
        if (tenant == null) {
            return List.of();
        }
        return resolveQuotas(List.of(tenant)).getOrDefault(tenant.getId(), List.of());
    }

    /**
     * 批量解析租户当前生效配额。同一配额按服务结束时间最晚的已支付订单优先,
     * 订单未覆盖的配额回退到租户上由 License 写入的兼容值。
     */
    public Map<String, List<TenantQuotaVO>> resolveQuotas(Collection<Tenant> tenants) {
        if (tenants == null || tenants.isEmpty()) {
            return Map.of();
        }
        List<TenantQuotaDefinition> definitions = listEnabledDefinitions();
        List<String> tenantIds = tenants.stream()
                .map(Tenant::getId)
                .filter(StringUtils::isNotBlank)
                .distinct()
                .toList();
        if (tenantIds.isEmpty()) {
            return Map.of();
        }
        List<TenantOrder> activeOrders = listActiveOrders(tenantIds);
        List<String> orderIds = activeOrders.stream().map(TenantOrder::getId).toList();
        Map<String, List<TenantOrderQuota>> quotasByOrder = listOrderQuotas(orderIds);
        Map<String, Map<String, Long>> valuesByTenant = new HashMap<>();
        for (TenantOrder order : activeOrders) {
            Map<String, Long> values = valuesByTenant.computeIfAbsent(order.getTenantId(),
                    key -> new HashMap<>());
            for (TenantOrderQuota quota : quotasByOrder.getOrDefault(order.getId(), List.of())) {
                // 空值代表“不限”, 同样需要覆盖较早订单, 因此不能使用 putIfAbsent
                if (!values.containsKey(quota.getQuotaCode())) {
                    values.put(quota.getQuotaCode(), quota.getQuotaValue());
                }
            }
        }
        Map<String, List<TenantQuotaVO>> result = new HashMap<>();
        for (Tenant tenant : tenants) {
            if (StringUtils.isBlank(tenant.getId())) {
                continue;
            }
            Map<String, Long> values = valuesByTenant.getOrDefault(tenant.getId(), Map.of());
            List<TenantQuotaVO> quotas = new ArrayList<>(definitions.size());
            for (TenantQuotaDefinition definition : definitions) {
                Long value = values.containsKey(definition.getCode())
                        ? values.get(definition.getCode())
                        : legacyValue(tenant, definition.getCode());
                quotas.add(new TenantQuotaVO(definition.getCode(), definition.getName(),
                        definition.getUnit(), value));
            }
            result.put(tenant.getId(), quotas);
        }
        return result;
    }

    public static Long findQuotaValue(List<TenantQuotaVO> quotas, String code) {
        if (quotas == null || StringUtils.isBlank(code)) {
            return null;
        }
        for (TenantQuotaVO quota : quotas) {
            if (code.equals(quota.getCode())) {
                return quota.getValue();
            }
        }
        return null;
    }

    private List<TenantQuotaDefinition> listEnabledDefinitions() {
        return quotaDefinitionRepository.selectList(Wrappers.<TenantQuotaDefinition>lambdaQuery()
                .eq(TenantQuotaDefinition::getStatus, 1)
                .orderByAsc(TenantQuotaDefinition::getShowOrder)
                .orderByAsc(TenantQuotaDefinition::getCreatedAt));
    }

    private List<TenantOrder> listActiveOrders(Collection<String> tenantIds) {
        Instant now = Instant.now();
        return orderRepository.selectList(Wrappers.<TenantOrder>lambdaQuery()
                .in(TenantOrder::getTenantId, tenantIds)
                .eq(TenantOrder::getStatus, TenantOrderStatus.PAID.name())
                .isNotNull(TenantOrder::getStartAt)
                .le(TenantOrder::getStartAt, now)
                .isNotNull(TenantOrder::getEndAt)
                .gt(TenantOrder::getEndAt, now)
                .orderByDesc(TenantOrder::getEndAt)
                .orderByDesc(TenantOrder::getCreatedAt));
    }

    private Map<String, List<TenantOrderQuota>> listOrderQuotas(Collection<String> orderIds) {
        if (orderIds == null || orderIds.isEmpty()) {
            return Map.of();
        }
        return orderQuotaRepository.selectList(Wrappers.<TenantOrderQuota>lambdaQuery()
                        .in(TenantOrderQuota::getOrderId, orderIds))
                .stream()
                .collect(Collectors.groupingBy(TenantOrderQuota::getOrderId));
    }

    private static Long legacyValue(Tenant tenant, String quotaCode) {
        return switch (quotaCode) {
            case QUOTA_MAX_USERS -> tenant.getMaxUsers() == null ? null : tenant.getMaxUsers().longValue();
            case QUOTA_MAX_ONLINE_USERS ->
                    tenant.getMaxOnlineUsers() == null ? null : tenant.getMaxOnlineUsers().longValue();
            default -> null;
        };
    }

    private boolean isActive(Tenant tenant) {
        return tenant != null
                && tenant.getStatus() != null
                && tenant.getStatus() == 1
                && (tenant.getExpiredAt() == null || tenant.getExpiredAt().isAfter(Instant.now()));
    }

}
