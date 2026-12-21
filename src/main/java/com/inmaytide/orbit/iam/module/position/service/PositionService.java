package com.inmaytide.orbit.iam.module.position.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.inmaytide.orbit.framework.core.domain.dto.AffectedResult;
import com.inmaytide.orbit.framework.core.exception.CommonErrorCode;
import com.inmaytide.orbit.framework.core.exception.ProblemDetailsException;
import com.inmaytide.orbit.iam.module.organization.domain.Organization;
import com.inmaytide.orbit.iam.module.organization.repository.OrganizationRepository;
import com.inmaytide.orbit.iam.module.position.domain.Position;
import com.inmaytide.orbit.iam.module.position.domain.PositionForm;
import com.inmaytide.orbit.iam.module.position.repository.PositionRepository;
import com.inmaytide.orbit.iam.module.tenant.service.TenantService;
import com.inmaytide.orbit.iam.module.tenant.support.TenantScope;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(isolation = Isolation.READ_COMMITTED)
public class PositionService {
    private final PositionRepository positions;
    private final OrganizationRepository organizations;
    private final TenantService tenants;

    /** Returns all positions in the current tenant. */
    public List<PositionRepository.Details> list() {
        return positions.list(TenantScope.requireCurrentTenantId());
    }

    /** Returns the members of a position identified by its tenant-local ID. */
    public List<PositionRepository.Member> members(String id) {
        String tenant = TenantScope.requireCurrentTenantId();
        require(tenant, id);
        return positions.members(tenant, id);
    }

    /** Returns the requested position after checking its tenant. */
    private Position require(String tenant, String id) {
        Position position = positions.selectOne(Wrappers.<Position>lambdaQuery()
                .eq(Position::getTenantId, tenant).eq(Position::getId, id));
        if (position == null) throw new ProblemDetailsException(CommonErrorCode.NOT_FOUND);
        return position;
    }

    /** Locks the tenant against concurrent organization changes and returns its ID. */
    private String lockTenant() {
        String tenant = TenantScope.requireCurrentTenantId();
        tenants.lock(tenant);
        return tenant;
    }

    /** Creates or updates the supplied fields and returns the persisted position ID. */
    public String save(String id, PositionForm form) {
        String tenant = lockTenant();
        Position position = id == null ? new Position() : require(tenant, id);
        if (!organizations.exists(Wrappers.<Organization>lambdaQuery()
                .eq(Organization::getTenantId, tenant).eq(Organization::getId, form.organizationId()))) {
            throw new ProblemDetailsException(CommonErrorCode.NOT_FOUND, "所属组织不存在");
        }
        if (positions.exists(Wrappers.<Position>lambdaQuery().eq(Position::getTenantId, tenant)
                .eq(Position::getCode, form.code().strip()).ne(id != null, Position::getId, id))) {
            throw new ProblemDetailsException(CommonErrorCode.CONFLICT, "岗位编码已存在");
        }
        position.setTenantId(tenant);
        position.setOrganizationId(form.organizationId());
        position.setCode(form.code().strip());
        position.setName(form.name().strip());
        position.setDescription(form.description());
        position.setResponsibilities(form.responsibilities());
        if (id == null) {
            positions.insert(position);
        } else {
            position.setUpdatedAt(null);
            position.setUpdatedBy(null);
            if (positions.updateById(position) != 1) throw new ProblemDetailsException(CommonErrorCode.CONFLICT);
        }
        return position.getId();
    }

    /** Deletes an unoccupied position by ID and returns the affected count. */
    public AffectedResult delete(String id) {
        String tenant = lockTenant();
        Position position = require(tenant, id);
        if (!positions.members(tenant, id).isEmpty()) {
            throw new ProblemDetailsException(CommonErrorCode.CONFLICT, "请先移除岗位人员");
        }
        positions.remove(id, null);
        return AffectedResult.of(positions.deleteById(position));
    }

    /** Adds or removes the given user from a position and returns the affected count. */
    public AffectedResult changeMember(String id, String userId, boolean add) {
        String tenant = lockTenant();
        require(tenant, id);
        int count = add ? positions.assign(tenant, id, userId) : positions.remove(id, userId);
        if (count == 0) throw new ProblemDetailsException(CommonErrorCode.CONFLICT, "人员或岗位关系已变更");
        return AffectedResult.of(count);
    }
}
