package com.inmaytide.orbit.iam.module.organization.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.core.incrementer.IdentifierGenerator;
import com.inmaytide.orbit.framework.core.domain.dto.AffectedResult;
import com.inmaytide.orbit.framework.core.exception.CommonErrorCode;
import com.inmaytide.orbit.framework.core.exception.ProblemDetailsException;
import com.inmaytide.orbit.iam.constants.ErrorCode;
import com.inmaytide.orbit.framework.filereference.service.FileReferenceRegistration;
import com.inmaytide.orbit.iam.constants.OrganizationType;
import com.inmaytide.orbit.iam.module.organization.domain.Organization;
import com.inmaytide.orbit.iam.module.organization.domain.OrganizationDetails;
import com.inmaytide.orbit.iam.module.organization.domain.SaveOrganizationRequest;
import com.inmaytide.orbit.iam.module.organization.repository.OrganizationRepository;
import com.inmaytide.orbit.iam.module.role.service.RoleDataPermissionService;
import com.inmaytide.orbit.iam.module.tenant.domain.Tenant;
import com.inmaytide.orbit.iam.module.tenant.repository.TenantRepository;
import com.inmaytide.orbit.iam.module.user.service.AuthenticatedUserCache;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.net.URI;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class OrganizationManagementService {

    private final OrganizationRepository organizations;
    private final FileReferenceRegistration fileReferences;
    private final IdentifierGenerator identifiers;
    private final TenantRepository tenants;
    private final RoleDataPermissionService permissions;
    private final AuthenticatedUserCache authenticatedUserCache;

    public record TreeNode(String id, String parentId, String name, boolean manageable) {
    }

    public record TreeResult(List<TreeNode> nodes, boolean canCreate) {
    }

    private record Access(String tenantId, boolean administrator, Set<String> organizationIds) {
        /** Returns whether this scope grants access to the supplied organization ID. */
        boolean canManage(String id) {
            return administrator || organizationIds.contains(id);
        }
    }

    /** Returns manageable organizations and the ancestors needed to show their root paths. */
    public TreeResult tree() {
        Access access = currentAccess();
        if (!access.administrator() && access.organizationIds().isEmpty()) {
            return new TreeResult(List.of(), false);
        }
        List<Organization> rows = organizations.selectList(Wrappers.<Organization>lambdaQuery()
                .select(Organization::getId, Organization::getParentId, Organization::getName)
                .eq(Organization::getTenantId, access.tenantId())
                .orderByAsc(Organization::getShowOrder, Organization::getName, Organization::getId));
        Map<String, Organization> byId = new HashMap<>();
        rows.forEach(row -> byId.put(row.getId(), row));
        Set<String> visible = new HashSet<>();
        for (Organization row : rows) {
            if (!access.canManage(row.getId())) continue;
            Organization ancestor = row;
            while (ancestor != null && visible.add(ancestor.getId())) {
                ancestor = byId.get(ancestor.getParentId());
            }
        }
        return new TreeResult(rows.stream().filter(row -> visible.contains(row.getId()))
                .map(row -> new TreeNode(row.getId(), visible.contains(row.getParentId()) ? row.getParentId() : null,
                        row.getName(), access.canManage(row.getId())))
                .toList(), access.administrator());
    }

    /** Returns details for the supplied organization only when the caller can manage it. */
    public OrganizationDetails get(String id) {
        return OrganizationDetails.from(requireManaged(id, currentAccess()));
    }

    /** Creates a root or child organization in the current tenant and returns its details. */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public OrganizationDetails create(SaveOrganizationRequest request) {
        Access access = currentAccess();
        if (!access.administrator()) {
            throw new AccessDeniedException("只有租户管理员可新建组织");
        }
        lockTenant(access.tenantId());
        Organization organization = new Organization();
        organization.setTenantId(access.tenantId());
        String parentId = clean(request.parentId());
        if (!parentId.isEmpty()) {
            organization.setParentId(requireManaged(parentId, access).getId());
        }
        apply(organization, request);
        organization.setId(identifiers.nextUUID(organization));
        organization.setPath(buildPath(organization, access));
        syncCoverReference(organization, null);
        if (organizations.insert(organization) != 1) {
            throw new ProblemDetailsException(CommonErrorCode.CONFLICT, "组织创建失败，请重试");
        }
        authenticatedUserCache.invalidateTenantAfterCommit(access.tenantId());
        return OrganizationDetails.from(organization);
    }

    /** Updates the supplied manageable organization and returns its saved details. */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public OrganizationDetails update(String id, SaveOrganizationRequest request) {
        Access access = currentAccess();
        lockTenant(access.tenantId());
        Organization organization = requireManaged(id, currentAccess());
        if (request.parentId() != null && !Objects.equals(clean(request.parentId()), clean(organization.getParentId()))) {
            throw new ProblemDetailsException(CommonErrorCode.INVALID_PARAMETER, "编辑组织时不能更改上级组织");
        }
        String previousCover = organization.getCover();
        apply(organization, request);
        syncCoverReference(organization, previousCover);
        persist(organization);
        authenticatedUserCache.invalidateTenantAfterCommit(access.tenantId());
        return OrganizationDetails.from(organization);
    }

    /** Deletes a manageable organization with no children or active references. */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public AffectedResult delete(String id) {
        Access access = currentAccess();
        lockTenant(access.tenantId());
        requireManaged(id, currentAccess());
        Organization organization = organizations.selectOne(Wrappers.<Organization>lambdaQuery()
                .eq(Organization::getTenantId, access.tenantId()).eq(Organization::getId, id).last("FOR UPDATE"));
        if (organizations.exists(Wrappers.<Organization>lambdaQuery()
                .eq(Organization::getTenantId, access.tenantId()).eq(Organization::getParentId, id))) {
            throw new ProblemDetailsException(CommonErrorCode.CONFLICT, "请先处理下级组织");
        }
        if (organizations.hasReferences(id, access.tenantId())) {
            throw new ProblemDetailsException(CommonErrorCode.CONFLICT, "该组织仍关联用户、角色或区域，请先解除关联");
        }
        if (organizations.deleteById(organization) != 1) {
            throw new ProblemDetailsException(CommonErrorCode.CONFLICT, "组织信息已变更，请重试");
        }
        if (isLibraryFile(organization.getCover())) {
            fileReferences.set(organization.getTenantId(), "ORGANIZATION", organization.getId(), "COVER", "DEFAULT", null);
        }
        authenticatedUserCache.invalidateTenantAfterCommit(access.tenantId());
        return AffectedResult.of(1);
    }

    /** Resolves organization-only grants for the current user and tenant. */
    private Access currentAccess() {
        var scope = permissions.current();
        Set<String> ids = scope.roles().stream().filter(role -> role.areaIds().isEmpty())
                .flatMap(role -> role.organizationIds().stream()).collect(Collectors.toSet());
        return new Access(scope.tenantId(), scope.tenantAdministrator(), ids);
    }

    /** Loads the supplied organization in the current tenant and enforces management scope. */
    private Organization requireManaged(String id, Access access) {
        if (!access.canManage(id)) throw new AccessDeniedException("无权管理该组织");
        Organization organization = organizations.selectOne(Wrappers.<Organization>lambdaQuery()
                .eq(Organization::getTenantId, access.tenantId()).eq(Organization::getId, id));
        if (organization == null) throw new ProblemDetailsException(ErrorCode.ORGANIZATION_NOT_FOUND);
        return organization;
    }

    /** Serializes changes to the supplied tenant's organization hierarchy. */
    private void lockTenant(String id) {
        if (tenants.selectOne(Wrappers.<Tenant>lambdaQuery().select(Tenant::getId).eq(Tenant::getId, id)
                .last("FOR UPDATE")) == null) {
            throw new ProblemDetailsException(ErrorCode.TENANT_NOT_FOUND);
        }
    }

    /** Builds the path for a new organization from its ancestor IDs. */
    private String buildPath(Organization organization, Access access) {
        List<String> ids = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        Organization node = organization;
        while (node != null) {
            if (!seen.add(node.getId())) {
                throw new ProblemDetailsException(CommonErrorCode.CONFLICT, "组织层级存在循环");
            }
            ids.add(node.getId());
            String parentId = clean(node.getParentId());
            node = parentId.isEmpty() ? null : organizations.selectOne(Wrappers.<Organization>lambdaQuery()
                    .eq(Organization::getTenantId, access.tenantId()).eq(Organization::getId, parentId));
        }
        String path = "/" + String.join("/", ids.reversed());
        if (path.length() > 512) {
            throw new ProblemDetailsException(CommonErrorCode.INVALID_PARAMETER, "组织层级超出限制");
        }
        return path;
    }

    /** Validates and applies the supplied editable fields to an organization. */
    private void apply(Organization organization, SaveOrganizationRequest request) {
        String code = clean(request.code());
        if (organizations.exists(Wrappers.<Organization>lambdaQuery()
                .eq(Organization::getTenantId, organization.getTenantId()).eq(Organization::getCode, code)
                .ne(organization.getId() != null, Organization::getId, organization.getId()))) {
            throw new ProblemDetailsException(CommonErrorCode.CONFLICT, "组织编码已存在");
        }
        if (Arrays.stream(OrganizationType.values()).noneMatch(type -> type.getValue().equals(request.type()))) {
            throw new ProblemDetailsException(CommonErrorCode.INVALID_PARAMETER, "组织类型无效");
        }
        String cover = clean(request.cover());
        if (!cover.isEmpty() && !isLibraryFile(cover) && !isHttpUrl(cover)) {
            throw new ProblemDetailsException(CommonErrorCode.INVALID_PARAMETER, "鸟瞰图需要有效的文件标识或 HTTP(S) 地址");
        }
        organization.setCode(code);
        organization.setName(clean(request.name()));
        organization.setShortName(clean(request.shortName()));
        organization.setType(request.type());
        organization.setStatus(request.status());
        organization.setCover(cover);
        organization.setAddress(clean(request.address()));
        organization.setDescription(clean(request.description()));
        organization.setContact(clean(request.contact()));
        organization.setLeader(clean(request.leader()));
        organization.setShowOrder(request.showOrder());
    }

    /**
     * Queues a reference update in the same IAM transaction as the organization write.
     *
     * @param organization organization with its new cover value
     * @param previousCover cover value before the write
     */
    private void syncCoverReference(Organization organization, String previousCover) {
        String cover = organization.getCover();
        if (Objects.equals(previousCover, cover)) {
            return;
        }
        boolean bindsFile = isLibraryFile(cover);
        if (bindsFile || isLibraryFile(previousCover)) {
            fileReferences.set(organization.getTenantId(), "ORGANIZATION", organization.getId(), "COVER", "DEFAULT",
                    bindsFile ? cover : null);
        }
    }

    /**
     * Identifies library file values while preserving support for external URLs.
     *
     * @param cover stored cover value
     * @return whether the cover is a library file ID
     */
    private static boolean isLibraryFile(String cover) {
        return cover != null && cover.matches("[0-9a-f]{32}");
    }

    /** Saves the organization with its current optimistic-lock version. */
    private void persist(Organization organization) {
        organization.setUpdatedAt(null);
        organization.setUpdatedBy(null);
        if (organizations.updateById(organization) != 1) {
            throw new ProblemDetailsException(CommonErrorCode.CONFLICT, "组织信息已变更，请重试");
        }
    }

    /** Checks whether a supplied image address is an HTTP or HTTPS URL. */
    private static boolean isHttpUrl(String value) {
        try {
            URI uri = URI.create(value);
            return uri.getHost() != null && uri.getUserInfo() == null
                    && ("https".equalsIgnoreCase(uri.getScheme()) || "http".equalsIgnoreCase(uri.getScheme()));
        } catch (IllegalArgumentException ignored) {
            return false;
        }
    }

    /** Normalizes the supplied optional text for storage. */
    private static String clean(String value) {
        return value == null ? "" : value.strip();
    }
}
