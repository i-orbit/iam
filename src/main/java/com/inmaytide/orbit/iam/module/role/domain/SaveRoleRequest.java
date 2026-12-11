package com.inmaytide.orbit.iam.module.role.domain;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Carries editable role fields supplied by a tenant administrator. */
public record SaveRoleRequest(
        @NotBlank @Size(max = 64) @Pattern(regexp = "[A-Za-z0-9_-]+") String code,
        @NotBlank @Size(max = 64) String name,
        @Size(max = 256) String description,
        @NotNull @Min(0) @Max(1) Integer status,
        @NotNull @Min(0) Integer showOrder,
        @Size(max = 64) String organizationId) {
}
