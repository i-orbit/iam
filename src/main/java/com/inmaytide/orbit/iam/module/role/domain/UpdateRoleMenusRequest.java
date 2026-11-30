package com.inmaytide.orbit.iam.module.role.domain;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/**
 * @author inmaytide
 * @since 2026/11/30
 */
@Data
@Schema(name = "角色菜单授权请求")
public class UpdateRoleMenusRequest {

    @Schema(description = "菜单ID列表")
    private List<String> menuIds = new ArrayList<>();

}
