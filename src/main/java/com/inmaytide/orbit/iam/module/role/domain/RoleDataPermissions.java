package com.inmaytide.orbit.iam.module.role.domain;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public record RoleDataPermissions(@NotNull List<@NotBlank @Size(max = 64) String> organizationIds,
                                  @NotNull List<@NotBlank @Size(max = 64) String> areaIds) {
}
