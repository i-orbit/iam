package com.inmaytide.orbit.iam.module.position.domain;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record PositionSaveRequest(@NotBlank @Size(max = 32) String organizationId,
                                  @NotBlank @Size(max = 64) String name,
                                  @NotBlank @Size(max = 64) String code,
                                  @Size(max = 512) String description,
                                  @Size(max = 2000) String responsibilities) {
}
