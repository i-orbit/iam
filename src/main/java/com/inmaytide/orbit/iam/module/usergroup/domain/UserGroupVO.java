package com.inmaytide.orbit.iam.module.usergroup.domain;

import com.inmaytide.orbit.framework.core.domain.dto.EntitySummary;
import lombok.Builder;

import java.util.List;

@Builder
public record UserGroupVO(String id, String organizationId, String organizationName, String name, String description,
                          String purpose, EntitySummary leader, List<EntitySummary> members) {

}
