package com.inmaytide.orbit.iam.module.organization.domain;

/** Contains the organization fields available to an authorized manager. */
public record OrganizationDetails(String id, String parentId, String code, String name, String shortName,
                                  Integer type, Integer status, String cover, String address, String description,
                                  String contact, String leader, Integer showOrder) {

    /** Maps the supplied organization to its public detail fields. */
    public static OrganizationDetails from(Organization organization) {
        return new OrganizationDetails(organization.getId(), organization.getParentId(), organization.getCode(),
                organization.getName(), organization.getShortName(), organization.getType(), organization.getStatus(),
                organization.getCover(), organization.getAddress(), organization.getDescription(),
                organization.getContact(), organization.getLeader(), organization.getShowOrder());
    }
}
