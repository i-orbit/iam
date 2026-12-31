package com.inmaytide.orbit.iam.module.area.domain;

import com.inmaytide.orbit.framework.core.domain.Entity;
import com.inmaytide.orbit.framework.core.domain.dto.EntitySummary;
import com.inmaytide.orbit.iam.constants.AreaType;
import lombok.Builder;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@Builder
@EqualsAndHashCode(callSuper = true)
public class AreaVO extends Entity {

    private String id;

    private String tenantId;

    private String organizationId;

    private String parentId;

    private AreaType type;

    private String code;

    private String name;

    private String address;

    private String description;

    private Integer showOrder;

    public EntitySummary summarize() {
        return new EntitySummary(getId(), getTenantId(), getOrganizationId(), getName());
    }

}
