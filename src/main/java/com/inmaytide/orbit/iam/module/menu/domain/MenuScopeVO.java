package com.inmaytide.orbit.iam.module.menu.domain;

import com.inmaytide.orbit.iam.module.module.domain.ModuleOptionVO;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

/**
 * 当前用户可管理的菜单范围。
 *
 * @author inmaytide
 * @since 2026/11/30
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(name = "菜单管理范围")
public class MenuScopeVO {

    @Schema(description = "当前管理身份对应的主菜单类型: ADMIN/NORMAL")
    private MenuType scope;

    @Schema(description = "租户ID, 后台管理菜单为空")
    private String tenantId;

    @Schema(description = "可选功能模块, 仅正常菜单范围返回")
    private List<ModuleOptionVO> modules = new ArrayList<>();

    @Schema(description = "可管理的菜单类型")
    private List<MenuType> types = new ArrayList<>();

}
