package com.inmaytide.orbit.iam.module.usergroup.domain;

import com.inmaytide.orbit.iam.module.usergroup.service.impl.UserGroupServiceImpl;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.List;

public record UserGroupSaveRequest(
        @NotBlank @Size(max = 64) String name,
        @Size(max = 512) String description,
        @Size(max = 256) String purpose,
        @Size(max = 64) String leaderId,
        @Size(max = UserGroupServiceImpl.MAX_USER_GROUP_MEMBERS) List<@NotBlank @Size(max = 64) String> memberIds) {
}
