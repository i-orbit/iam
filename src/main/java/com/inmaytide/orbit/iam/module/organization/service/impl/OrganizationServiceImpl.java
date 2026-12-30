package com.inmaytide.orbit.iam.module.organization.service.impl;

import com.inmaytide.orbit.iam.constants.BusinessType;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.incrementer.IdentifierGenerator;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.inmaytide.orbit.framework.core.domain.AuthenticatedUser;
import com.inmaytide.orbit.framework.core.domain.EffectiveDataScope;
import com.inmaytide.orbit.framework.core.domain.Entity;
import com.inmaytide.orbit.framework.core.domain.dto.AffectedResult;
import com.inmaytide.orbit.framework.core.domain.dto.TreeNode;
import com.inmaytide.orbit.framework.core.exception.ProblemDetailsException;
import com.inmaytide.orbit.framework.core.utils.MoreStrings;
import com.inmaytide.orbit.framework.filereference.service.FileReferenceRegistration;
import com.inmaytide.orbit.framework.security.configuration.SecurityErrorCode;
import com.inmaytide.orbit.iam.constants.ErrorCode;
import com.inmaytide.orbit.iam.constants.OrganizationType;
import com.inmaytide.orbit.iam.module.organization.converter.OrganizationConverter;
import com.inmaytide.orbit.iam.module.organization.domain.Organization;
import com.inmaytide.orbit.iam.module.organization.domain.OrganizationSaveRequest;
import com.inmaytide.orbit.iam.module.organization.domain.OrganizationVO;
import com.inmaytide.orbit.iam.module.organization.repository.OrganizationRepository;
import com.inmaytide.orbit.iam.module.organization.service.OrganizationService;
import com.inmaytide.orbit.iam.module.role.service.RoleDataPermissionService;
import com.inmaytide.orbit.iam.module.tenant.service.TenantService;
import com.inmaytide.orbit.iam.module.tenant.support.TenantScope;
import com.inmaytide.orbit.iam.module.user.service.AuthenticatedUserCache;
import com.inmaytide.orbit.iam.module.user.service.UserService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.*;
import java.util.stream.Collectors;

import static com.inmaytide.orbit.iam.configuration.CacheConfiguration.ORGANIZATION_CACHE;

import static com.inmaytide.orbit.framework.core.exception.ErrorCode.ACCESS_DENIED;
import static com.inmaytide.orbit.framework.core.exception.ErrorCode.CONFLICT;
import static com.inmaytide.orbit.framework.core.exception.ErrorCode.INVALID_PARAMETER;

/**
 * @author inmaytide
 * @since 2026/7/17
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class OrganizationServiceImpl implements OrganizationService {

    private final OrganizationRepository repository;

    private final RoleDataPermissionService dataPermissionService;

    private final FileReferenceRegistration fileReferences;

    private final TenantService tenantService;

    private final AuthenticatedUserCache authenticatedUserCache;

    private final OrganizationConverter converter;

    private final UserService userService;

    private final ObjectProvider<OrganizationService> self;

    private final CacheManager cacheManager;

    private final IdentifierGenerator identifierGenerator;

    @Override
    @Cacheable(cacheNames = ORGANIZATION_CACHE, key = "#tenantId", condition = "!T(org.springframework.transaction.support.TransactionSynchronizationManager).isActualTransactionActive()")
    public List<Organization> allOfTenant(String tenantId) {
        Wrapper<Organization> wrapper = Wrappers.lambdaQuery(Organization.class)
                .eq(Organization::getTenantId, tenantId)
                .orderByAsc(Organization::getShowOrder, Organization::getCode);
        return repository.selectList(wrapper);
    }

    private Organization get(String tenantId, String id) {
        return repository.selectOne(Wrappers.<Organization>lambdaQuery()
                .eq(Organization::getTenantId, tenantId)
                .eq(Organization::getId, id));
    }

    @Override
    public List<String> listAuthorizedIdsByUserId(String userId) {
        return dataPermissionService.current().roles().stream()
                .filter(role -> role.areaIds().isEmpty())
                .flatMap(role -> role.organizationIds().stream())
                .distinct().sorted().toList();
    }

    @Override
    public Map<String, String> findFieldValues(List<String> ids, SFunction<Organization, String> valueColumn) {
        if (ids == null || ids.isEmpty()) {
            return Collections.emptyMap();
        }
        LambdaQueryWrapper<Organization> wrapper = new LambdaQueryWrapper<>();
        wrapper.select(Organization::getId, valueColumn);
        wrapper.in(Organization::getId, ids);
        TenantScope.applyTenantFilter(wrapper, Organization::getTenantId, null);
        return repository.selectList(wrapper)
                .stream()
                .collect(Collectors.toMap(Organization::getId, valueColumn));
    }

    @Override
    public List<TreeNode<OrganizationVO>> tree() {
        EffectiveDataScope access = userService.getCurrentAuthenticatedUser()
                .map(AuthenticatedUser::getEffectiveDataScope)
                .orElseThrow(() -> new ProblemDetailsException(SecurityErrorCode.AUTHENTICATION_REQUIRED));
        if (!access.tenantAdministrator() && CollectionUtils.isEmpty(access.organizationIds())) {
            return List.of();
        }
        List<Organization> organizations = self.getObject().allOfTenant(access.tenantId());

        Map<String, TreeNode<OrganizationVO>> allNodes = organizations.stream().collect(Collectors.toMap(Entity::getId, e -> converter.toTreeNode(e, access)));
        List<TreeNode<OrganizationVO>> res = new ArrayList<>();
        for (Organization organization : organizations) {
            String parentId = organization.getParentId();
            if (StringUtils.isBlank(parentId)) {
                res.add(allNodes.get(organization.getId()));
                continue;
            }
            TreeNode<OrganizationVO> parent = allNodes.get(parentId);
            if (parent != null) {
                parent.getChildren().add(allNodes.get(organization.getId()));
            } else {
                res.add(allNodes.get(organization.getId()));
            }
        }
        filterUnauthorizedNodes(res);
        return res;
    }

    private void filterUnauthorizedNodes(List<TreeNode<OrganizationVO>> nodes) {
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

    /**
     * Returns details for the supplied organization only when the caller can manage it.
     */
    @Override
    public OrganizationVO get(String id) {
        Organization inst = repository.selectById(id);
        if (inst == null) {
            throw new ProblemDetailsException(ErrorCode.ORGANIZATION_NOT_FOUND, "未找到ID为[%s]的组织信息".formatted(id));
        }
        EffectiveDataScope access = userService.getCurrentAuthenticatedUser()
                .map(AuthenticatedUser::getEffectiveDataScope)
                .orElseThrow(() -> new ProblemDetailsException(SecurityErrorCode.AUTHENTICATION_REQUIRED));
        if (!access.canAccessOrganization(inst.summarize())) {
            throw new ProblemDetailsException(ACCESS_DENIED);
        }
        return converter.toVO(inst);
    }

    /**
     * Creates a root or child organization in the current tenant and returns its details.
     */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    @Override
    public OrganizationVO create(OrganizationSaveRequest request) {
        EffectiveDataScope access = userService.getCurrentAuthenticatedUser()
                .map(AuthenticatedUser::getEffectiveDataScope)
                .orElseThrow(() -> new ProblemDetailsException(SecurityErrorCode.AUTHENTICATION_REQUIRED));
        tenantService.lock(access.tenantId());
        Organization organization = new Organization();
        organization.setTenantId(access.tenantId());
        String parentId = StringUtils.strip(request.parentId());
        if (StringUtils.isNotBlank(parentId)) {
            organization.setParentId(requireManaged(parentId, access).getId());
        }
        apply(organization, request);
        // The materialized path needs the ID before MyBatis can assign it on insert.
        organization.setId(identifierGenerator.nextUUID(organization));
        organization.setPath(buildPath(organization, access));
        if (repository.insert(organization) != 1) {
            throw new ProblemDetailsException(CONFLICT, "组织创建失败，请重试");
        }
        syncCoverReference(organization, null);
        evictOrganizationCacheAfterCommit(access.tenantId());
        authenticatedUserCache.invalidateTenantAfterCommit(access.tenantId());
        return converter.toVO(organization);
    }

    /**
     * Updates the supplied manageable organization and returns its saved details.
     */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    @Override
    public OrganizationVO update(String id, OrganizationSaveRequest request) {
        EffectiveDataScope access = userService.getCurrentAuthenticatedUser()
                .map(AuthenticatedUser::getEffectiveDataScope)
                .orElseThrow(() -> new ProblemDetailsException(SecurityErrorCode.AUTHENTICATION_REQUIRED));
        tenantService.lock(access.tenantId());
        Organization organization = requireManaged(id, access);
        if (request.parentId() != null && !Objects.equals(StringUtils.strip(request.parentId()), StringUtils.strip(organization.getParentId()))) {
            throw new ProblemDetailsException(INVALID_PARAMETER, "编辑组织时不能更改上级组织");
        }
        String previousCover = organization.getCover();
        apply(organization, request);
        syncCoverReference(organization, previousCover);
        if (repository.updateById(organization) != 1) {
            throw new ProblemDetailsException(CONFLICT, "组织信息已变更，请重试");
        }
        evictOrganizationCacheAfterCommit(access.tenantId());
        authenticatedUserCache.invalidateTenantAfterCommit(access.tenantId());
        return converter.toVO(organization);
    }

    /**
     * Deletes a manageable organization with no children or active references.
     */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    @Override
    public AffectedResult delete(String id) {
        EffectiveDataScope access = userService.getCurrentAuthenticatedUser()
                .map(AuthenticatedUser::getEffectiveDataScope)
                .orElseThrow(() -> new ProblemDetailsException(SecurityErrorCode.AUTHENTICATION_REQUIRED));
        tenantService.lock(access.tenantId());
        requireManaged(id, access);
        Organization organization = repository.selectOne(Wrappers.<Organization>lambdaQuery().eq(Organization::getTenantId, access.tenantId()).eq(Organization::getId, id).last("FOR UPDATE"));
        if (repository.exists(Wrappers.<Organization>lambdaQuery().eq(Organization::getTenantId, access.tenantId()).eq(Organization::getParentId, id))) {
            throw new ProblemDetailsException(CONFLICT, "请先处理下级组织");
        }
        if (repository.hasReferences(id, access.tenantId())) {
            throw new ProblemDetailsException(CONFLICT, "该组织仍关联用户、角色、岗位或区域，请先解除关联");
        }
        if (repository.deleteById(organization) != 1) {
            throw new ProblemDetailsException(CONFLICT, "组织信息已变更，请重试");
        }
        if (coverFileId(organization.getCover()) != null) {
            fileReferences.set(organization.getTenantId(), BusinessType.ORGANIZATION.getCode(), organization.getId(), "COVER", "DEFAULT", null);
        }
        evictOrganizationCacheAfterCommit(access.tenantId());
        authenticatedUserCache.invalidateTenantAfterCommit(access.tenantId());
        return AffectedResult.of(1);
    }


    /**
     * Evicts the tenant's organization list only after its database write commits.
     * @param tenantId The tenant whose organization data changed.
     */
    private void evictOrganizationCacheAfterCommit(String tenantId) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                try {
                    Objects.requireNonNull(cacheManager.getCache(ORGANIZATION_CACHE)).evict(tenantId);
                } catch (RuntimeException error) {
                    log.warn("Failed to evict organization cache for tenant {}", tenantId, error);
                }
            }
        });
    }

    /**
     * Loads the supplied organization in the current tenant and enforces management scope.
     */
    private Organization requireManaged(String id, EffectiveDataScope access) {
        Organization organization = get(access.tenantId(), id);
        if (organization == null) {
            throw new ProblemDetailsException(ErrorCode.ORGANIZATION_NOT_FOUND, "未找到ID为[%s]的组织信息".formatted(id));
        }
        if (!access.canAccessOrganization(organization.summarize())) {
            throw new ProblemDetailsException(ACCESS_DENIED);
        }
        return organization;
    }

    /**
     * Builds the path for a new organization from its ancestor IDs.
     */
    private String buildPath(Organization organization, EffectiveDataScope access) {
        List<String> ids = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        Organization node = organization;
        while (node != null) {
            if (!seen.add(node.getId())) {
                throw new ProblemDetailsException(CONFLICT, "组织层级存在循环");
            }
            ids.add(node.getId());
            String parentId = StringUtils.strip(node.getParentId());
            node = StringUtils.isBlank(parentId) ? null : get(access.tenantId(), parentId);
        }
        String path = "/" + String.join("/", ids.reversed());
        if (path.length() > 512) {
            throw new ProblemDetailsException(INVALID_PARAMETER, "组织层级超出限制");
        }
        return path;
    }

    /**
     * Validates and applies the supplied editable fields to an organization.
     */
    private void apply(Organization organization, OrganizationSaveRequest request) {
        String code = StringUtils.strip(request.code());
        if (repository.exists(Wrappers.<Organization>lambdaQuery()
                .eq(Organization::getTenantId, organization.getTenantId()).eq(Organization::getCode, code)
                .ne(organization.getId() != null, Organization::getId, organization.getId()))) {
            throw new ProblemDetailsException(CONFLICT, "组织编码已存在");
        }
        if (Arrays.stream(OrganizationType.values()).noneMatch(type -> type.getValue().equals(request.type()))) {
            throw new ProblemDetailsException(INVALID_PARAMETER, "组织类型无效");
        }
        organization.setCode(code);
        organization.setName(StringUtils.strip(request.name()));
        organization.setShortName(StringUtils.strip(request.shortName()));
        organization.setType(request.type());
        organization.setStatus(request.status());
        organization.setCover(StringUtils.strip(request.cover()));
        organization.setAddress(StringUtils.strip(request.address()));
        organization.setDescription(StringUtils.strip(request.description()));
        organization.setContact(StringUtils.strip(request.contact()));
        organization.setLeader(StringUtils.strip(request.leader()));
        organization.setShowOrder(request.showOrder());
    }

    /**
     * Queues a reference update in the same IAM transaction as the organization write.
     *
     * @param organization  organization with its new cover value
     * @param previousCover cover value before the write
     */
    private void syncCoverReference(Organization organization, String previousCover) {
        String fileId = coverFileId(organization.getCover());
        if (!Objects.equals(coverFileId(previousCover), fileId)) {
            fileReferences.set(organization.getTenantId(), BusinessType.ORGANIZATION.getCode(), organization.getId(), "COVER", "DEFAULT", fileId);
        }
    }

    /**
     * Extracts the candidate ID for file reference registration.
     *
     * @param cover stored cover value
     * @return the candidate file ID, or null for blank covers and external URLs
     */
    private static String coverFileId(String cover) {
        return StringUtils.isBlank(cover) || MoreStrings.isHttpURL(cover) ? null : cover;
    }

}
