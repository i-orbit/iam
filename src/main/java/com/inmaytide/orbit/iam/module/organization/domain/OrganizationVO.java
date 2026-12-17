package com.inmaytide.orbit.iam.module.organization.domain;

import com.inmaytide.orbit.framework.core.domain.Entity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * Contains the organization fields available to an authorized manager.
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class OrganizationVO extends Entity {

    private String parentId;

    private String code;

    private String name;

    private String shortName;

    private Integer type;

    private Integer status;

    private String cover;

    private String address;

    private String description;

    private String contact;

    private String leader;

    private Integer showOrder;

}
