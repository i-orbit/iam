package com.inmaytide.orbit.iam.module.usergroup.domain;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.List;

public record SaveUserGroupRequest(
        @NotBlank @Size(max = 64) String name,
        @Size(max = 512) String description,
        @Size(max = 256) String purpose,
        @Size(max = 64) String leaderId,
        @Size(max = 500) List<@NotBlank @Size(max = 64) String> memberIds
) {
}
