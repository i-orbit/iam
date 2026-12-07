package com.inmaytide.orbit.iam.module.area.domain;

public record AreaVO(
        String id,
        String tenantId,
        String organizationId,
        String parentId,
        AreaType type,
        String code,
        String name,
        String address,
        String description
) {
    public static AreaVO from(Area area) {
        return new AreaVO(area.getId(), area.getTenantId(), area.getOrganizationId(),
                area.getParentId(), area.getType(), area.getCode(), area.getName(), area.getAddress(), area.getDescription());
    }
}
