package com.inmaytide.orbit.iam.module.menu.domain;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * @author inmaytide
 * @since 2026/11/30
 */
@Data
@Schema(name = "修改菜单状态请求")
public class UpdateMenuStatusRequest {

    @NotNull
    @Schema(description = "状态: 1启用, 0禁用")
    private Integer status;

}
