package com.inmaytide.orbit.iam.module.organization.domain;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Carries fields submitted when creating or editing an organization.
 */
public record OrganizationSaveRequest(
        @Size(max = 64) String parentId,
        @NotBlank @Size(max = 64) String code,
        @NotBlank @Size(max = 64) String name,
        @Size(max = 64) String shortName,
        @NotNull Integer type,
        @NotNull @Min(0) @Max(1) Integer status,
        @Size(max = 512) String cover,
        @Size(max = 512) String address,
        @Size(max = 512) String description,
        @Size(max = 64) String contact,
        @Size(max = 64) String leader,
        @NotNull @Min(0) Integer showOrder) {
}
