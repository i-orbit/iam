package com.inmaytide.orbit.iam.module.area.service.impl;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.inmaytide.orbit.framework.core.domain.AuthenticatedUser;
import com.inmaytide.orbit.framework.core.domain.EffectiveDataScope;
import com.inmaytide.orbit.framework.core.domain.dto.AffectedResult;
import com.inmaytide.orbit.framework.core.domain.dto.TreeNode;
import com.inmaytide.orbit.framework.core.exception.ProblemDetailsException;
import com.inmaytide.orbit.framework.security.configuration.SecurityErrorCode;
import com.inmaytide.orbit.iam.constants.ErrorCode;
import com.inmaytide.orbit.iam.module.area.domain.Area;
import com.inmaytide.orbit.iam.module.area.domain.AreaSaveRequest;
import com.inmaytide.orbit.iam.module.area.domain.AreaVO;
import com.inmaytide.orbit.iam.module.area.repository.AreaRepository;
import com.inmaytide.orbit.iam.module.area.service.AreaService;
import com.inmaytide.orbit.iam.module.organization.domain.Organization;
import com.inmaytide.orbit.iam.module.organization.repository.OrganizationRepository;
import com.inmaytide.orbit.iam.module.tenant.domain.Tenant;
import com.inmaytide.orbit.iam.module.tenant.repository.TenantRepository;
import com.inmaytide.orbit.iam.module.tenant.support.TenantScope;
import com.inmaytide.orbit.iam.module.user.service.AuthenticatedUserCache;
import com.inmaytide.orbit.iam.module.user.service.UserService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.collections4.CollectionUtils;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.util.StringUtils;

import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

import static com.inmaytide.orbit.iam.configuration.CacheConfiguration.AREA_CACHE;

@Slf4j
@Service
@RequiredArgsConstructor
public class AreaServiceImpl implements AreaService {

    private final AreaRepository repository;

    private final OrganizationRepository organizationRepository;

    private final TenantRepository tenantRepository;

    private final AuthenticatedUserCache authenticatedUserCache;

    private final CacheManager cacheManager;

    private final ObjectProvider<AreaService> self;

    private final UserService userService;

    @Override
    @Cacheable(cacheNames = AREA_CACHE, key = "#tenantId", condition = "!T(org.springframework.transaction.support.TransactionSynchronizationManager).isActualTransactionActive()")
    public List<Area> allOfTenant(String tenantId) {
        Wrapper<Area> wrapper = Wrappers.lambdaQuery(Area.class)
                .eq(Area::getTenantId, tenantId)
                .orderByAsc(Area::getShowOrder, Area::getCode);
        return repository.selectList(wrapper);
    }

    @Override
    public List<TreeNode<AreaVO>> tree() {
        EffectiveDataScope access = userService.getCurrentAuthenticatedUser()
                .map(AuthenticatedUser::getEffectiveDataScope)
                .orElseThrow(() -> new ProblemDetailsException(SecurityErrorCode.AUTHENTICATION_REQUIRED));
        if (!access.tenantAdministrator() && CollectionUtils.isEmpty(access.organizationIds())) {
            return List.of();
        }
        List<AreaVO> areas = toVOs(self.getObject().allOfTenant(access.tenantId()));

        Map<String, TreeNode<AreaVO>> allNodes = areas.stream().collect(Collectors.toMap(AreaVO::getId, x -> toTreeNode(x, access)));
        List<TreeNode<AreaVO>> res = new ArrayList<>();
        for (AreaVO inst : areas) {
            String parentId = inst.getParentId();
            if (org.apache.commons.lang3.StringUtils.isBlank(parentId)) {
                res.add(allNodes.get(inst.getId()));
                continue;
            }
            TreeNode<AreaVO> parent = allNodes.get(parentId);
            if (parent != null) {
                parent.getChildren().add(allNodes.get(inst.getId()));
            } else {
                res.add(allNodes.get(inst.getId()));
            }
        }
        filterUnauthorizedNodes(res);
        return res;
    }

    private void filterUnauthorizedNodes(List<TreeNode<AreaVO>> nodes) {
        if (CollectionUtils.isEmpty(nodes)) {
            return;
        }
        nodes.removeIf(node -> {
            // 递归过滤子节点
            var children = node.getChildren();
            filterUnauthorizedNodes(children);

            // 当前节点无权限，且不存在有效子节点，则移除
            return CollectionUtils.isEmpty(children) && !node.isAuthorized();
        });
    }

    @Override
    public AreaVO get(String id) {
        return toVO(requireArea(id));
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public AreaVO create(AreaSaveRequest request) {
        String tenantId = StringUtils.hasText(request.tenantId()) ? request.tenantId() : TenantScope.requireCurrentTenantId();
        TenantScope.checkOwnership(tenantId);
        Area area = new Area();
        area.setTenantId(lockTenant(tenantId));
        applyRequest(area, request);
        repository.insert(area);
        evictAreaCacheAfterCommit(area.getTenantId());
        return toVO(area);
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public AreaVO update(String id, AreaSaveRequest request) {
        Area area = lockAndRequireArea(id);
        if (StringUtils.hasText(request.tenantId()) && !area.getTenantId().equals(request.tenantId())) {
            throw new ProblemDetailsException(ErrorCode.AREA_TENANT_IMMUTABLE);
        }
        applyRequest(area, request);
        // 清空旧值，让框架填充本次更新的审计字段。
        area.setUpdatedAt(null);
        area.setUpdatedBy(null);
        if (repository.updateById(area) == 0) {
            throw new ProblemDetailsException(ErrorCode.AREA_VERSION_CONFLICT);
        }
        evictAreaCacheAfterCommit(area.getTenantId());
        return toVO(area);
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public AffectedResult delete(String id) {
        Area area = lockAndRequireArea(id);
        if (repository.exists(new LambdaQueryWrapper<Area>().eq(Area::getParentId, area.getId()))) {
            throw new ProblemDetailsException(ErrorCode.AREA_HAS_CHILDREN);
        }
        AffectedResult result = AffectedResult.of(repository.deleteById(area.getId()));
        if (result.isAffected()) {
            authenticatedUserCache.invalidateTenantAfterCommit(area.getTenantId());
            evictAreaCacheAfterCommit(area.getTenantId());
        }
        return result;
    }

    private Area lockAndRequireArea(String id) {
        lockTenant(requireArea(id).getTenantId());
        return requireArea(id);
    }

    private String lockTenant(String tenantId) {
        // 同一租户的区域结构变更串行执行，确保循环检测和删除检查使用最新数据。
        Tenant tenant = tenantRepository.selectOne(new LambdaQueryWrapper<Tenant>()
                .select(Tenant::getId)
                .eq(Tenant::getId, tenantId)
                .last("FOR UPDATE"));
        if (tenant == null) {
            throw new ProblemDetailsException(com.inmaytide.orbit.framework.core.exception.ErrorCode.NOT_FOUND, "未找到指定租户, 「ID: %s」".formatted(tenantId));
        }
        return tenant.getId();
    }

    private Area requireArea(String id) {
        var wrapper = new LambdaQueryWrapper<Area>().eq(Area::getId, id);
        TenantScope.applyTenantFilter(wrapper, Area::getTenantId, null);
        Area area = repository.selectOne(wrapper);
        if (area == null) {
            throw new ProblemDetailsException(com.inmaytide.orbit.framework.core.exception.ErrorCode.NOT_FOUND, "未找到指定区域位置, 「ID: %s」".formatted(id));
        }
        return area;
    }

    private Organization requireOrganization(String id) {
        var wrapper = new LambdaQueryWrapper<Organization>().eq(Organization::getId, id);
        TenantScope.applyTenantFilter(wrapper, Organization::getTenantId, null);
        Organization organization = organizationRepository.selectOne(wrapper);
        if (organization == null) {
            throw new ProblemDetailsException(com.inmaytide.orbit.framework.core.exception.ErrorCode.NOT_FOUND, "未找到指定区域位置, 「ID: %s」".formatted(id));
        }
        return organization;
    }

    private void applyRequest(Area area, AreaSaveRequest request) {
        String organizationId = request.organizationId();
        if (StringUtils.hasText(organizationId)) {
            Organization organization = requireOrganization(organizationId);
            if (!Objects.equals(area.getTenantId(), organization.getTenantId())) {
                throw new ProblemDetailsException(ErrorCode.AREA_ORGANIZATION_TENANT_MISMATCH);
            }
            area.setOrganizationId(organization.getId());
        } else {
            area.setOrganizationId(null);
        }
        area.setParentId(resolveParentId(area, request.parentId()));
        area.setType(request.type());
        area.setCode(request.code());
        area.setName(request.name());
        area.setAddress(request.address());
        area.setDescription(request.description());
    }

    private String resolveParentId(Area area, String requestedParentId) {
        if (!StringUtils.hasText(requestedParentId)) {
            return null;
        }
        Set<String> visited = new HashSet<>();
        visited.add(area.getId());
        String currentId = requestedParentId;
        String parentId = null;
        while (currentId != null) {
            Area ancestor = repository.selectOne(new LambdaQueryWrapper<Area>()
                    .select(Area::getId, Area::getParentId)
                    .eq(Area::getId, currentId)
                    .eq(Area::getTenantId, area.getTenantId()));
            if (ancestor == null || !visited.add(ancestor.getId())) {
                throw new ProblemDetailsException(ErrorCode.AREA_PARENT_INVALID);
            }
            if (parentId == null) {
                parentId = ancestor.getId();
            }
            currentId = ancestor.getParentId();
        }
        return parentId;
    }

    private void evictAreaCacheAfterCommit(String tenantId) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                try {
                    Objects.requireNonNull(cacheManager.getCache(AREA_CACHE)).evict(tenantId);
                } catch (RuntimeException error) {
                    log.warn("Failed to evict organization cache for tenant {}", tenantId, error);
                }
            }
        });
    }

    private List<AreaVO> toVOs(Collection<Area> instances) {
        if (instances == null || instances.isEmpty()) {
            return List.of();
        }
        Function<Area, AreaVO> converter = x -> {
            return AreaVO.builder()
                    .id(x.getId())
                    .build();
        };
        return instances.stream().map(converter).toList();
    }

    private AreaVO toVO(Area inst) {
        return toVOs(Collections.singleton(inst)).getFirst();
    }

    private TreeNode<AreaVO> toTreeNode(AreaVO inst, EffectiveDataScope access) {
        TreeNode<AreaVO> node = new TreeNode<>();
        node.setId(inst.getId());
        node.setName(inst.getName());
        node.setTarget(inst);
        node.setAuthorized(access.canAccessArea(inst.summarize()));
        return node;
    }

}
