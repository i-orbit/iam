package com.inmaytide.orbit.iam.module.area.domain;

import com.inmaytide.orbit.iam.constants.AreaType;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record AreaSaveRequest(
        @Size(max = 64) @Schema(description = "创建时指定租户，更新时须与原租户一致") String tenantId,
        @Size(max = 64) @Schema(description = "所属组织 ID，留空表示未分配") String organizationId,
        @Size(max = 64) @Schema(description = "父级区域 ID，留空表示根区域") String parentId,
        @NotNull AreaType type,
        @NotBlank @Size(max = 64) String code,
        @NotBlank @Size(max = 64) String name,
        @Size(max = 512) String address,
        @Size(max = 512) String description
) {
}
