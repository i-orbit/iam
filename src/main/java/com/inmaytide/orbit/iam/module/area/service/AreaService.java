package com.inmaytide.orbit.iam.module.area.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.inmaytide.orbit.framework.core.domain.dto.AffectedResult;
import com.inmaytide.orbit.framework.core.domain.dto.PageQuery;
import com.inmaytide.orbit.framework.core.domain.dto.PageResult;
import com.inmaytide.orbit.framework.core.exception.ProblemDetailsException;
import com.inmaytide.orbit.iam.constants.ErrorCode;
import com.inmaytide.orbit.iam.module.area.domain.Area;
import com.inmaytide.orbit.iam.module.area.domain.AreaType;
import com.inmaytide.orbit.iam.module.area.domain.AreaVO;
import com.inmaytide.orbit.iam.module.area.domain.SaveAreaRequest;
import com.inmaytide.orbit.iam.module.area.repository.AreaRepository;
import com.inmaytide.orbit.iam.module.organization.domain.Organization;
import com.inmaytide.orbit.iam.module.organization.repository.OrganizationRepository;
import com.inmaytide.orbit.iam.module.tenant.domain.Tenant;
import com.inmaytide.orbit.iam.module.tenant.repository.TenantRepository;
import com.inmaytide.orbit.iam.module.tenant.support.TenantScope;
import com.inmaytide.orbit.iam.module.user.service.AuthenticatedUserCache;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.HashSet;
import java.util.Objects;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class AreaService {

    public static final String RESOURCE_TYPE = "area";

    private final AreaRepository repository;

    private final OrganizationRepository organizationRepository;

    private final TenantRepository tenantRepository;

    private final AuthenticatedUserCache authenticatedUserCache;

    public PageResult<AreaVO> pagination(PageQuery query, String tenantId, String organizationId,
                                         String parentId, AreaType type) {
        var wrapper = new LambdaQueryWrapper<Area>();
        TenantScope.applyTenantFilter(wrapper, Area::getTenantId, tenantId);
        if (organizationId != null) {
            Organization organization = requireOrganization(organizationId);
            wrapper.eq(Area::getOrganizationId, organization.getId())
                    .eq(Area::getTenantId, organization.getTenantId());
        }
        wrapper.eq(StringUtils.hasText(parentId), Area::getParentId, parentId)
                .eq(type != null, Area::getType, type);
        wrapper.orderByAsc(Area::getName, Area::getId);
        var page = repository.selectPage(query.<Area>toPage(), wrapper);
        return PageResult.<AreaVO>withQuery(query)
                .total(page.getTotal())
                .elements(page.getRecords().stream().map(AreaVO::from).toList())
                .build();
    }

    public AreaVO get(String id) {
        return AreaVO.from(requireArea(id));
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public AreaVO create(SaveAreaRequest request) {
        String tenantId = StringUtils.hasText(request.tenantId())
                ? request.tenantId() : TenantScope.requireCurrentTenantId();
        TenantScope.checkOwnership(tenantId);
        Area area = new Area();
        area.setTenantId(lockTenant(tenantId));
        applyRequest(area, request);
        repository.insert(area);
        return AreaVO.from(area);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public AreaVO update(String id, SaveAreaRequest request) {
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
        return AreaVO.from(area);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public AffectedResult delete(String id) {
        Area area = lockAndRequireArea(id);
        if (repository.exists(new LambdaQueryWrapper<Area>().eq(Area::getParentId, area.getId()))) {
            throw new ProblemDetailsException(ErrorCode.AREA_HAS_CHILDREN);
        }
        AffectedResult result = AffectedResult.of(repository.deleteById(area.getId()));
        if (result.isAffected()) {
            authenticatedUserCache.invalidateTenantAfterCommit(area.getTenantId());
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
            throw new ProblemDetailsException(ErrorCode.TENANT_NOT_FOUND);
        }
        return tenant.getId();
    }

    private Area requireArea(String id) {
        var wrapper = new LambdaQueryWrapper<Area>().eq(Area::getId, id);
        TenantScope.applyTenantFilter(wrapper, Area::getTenantId, null);
        Area area = repository.selectOne(wrapper);
        if (area == null) {
            throw new ProblemDetailsException(ErrorCode.AREA_NOT_FOUND);
        }
        return area;
    }

    private Organization requireOrganization(String id) {
        var wrapper = new LambdaQueryWrapper<Organization>().eq(Organization::getId, id);
        TenantScope.applyTenantFilter(wrapper, Organization::getTenantId, null);
        Organization organization = organizationRepository.selectOne(wrapper);
        if (organization == null) {
            throw new ProblemDetailsException(ErrorCode.ORGANIZATION_NOT_FOUND);
        }
        return organization;
    }

    private void applyRequest(Area area, SaveAreaRequest request) {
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
}
