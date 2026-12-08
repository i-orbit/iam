package com.inmaytide.orbit.iam.module.module.domain;

import com.baomidou.mybatisplus.annotation.TableName;
import com.inmaytide.orbit.framework.core.domain.TombstoneEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 功能模块定义。
 *
 * @author inmaytide
 * @since 2026/11/30
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("t_module")
public class Module extends TombstoneEntity {

    private String code;

    private String name;

    private String description;

    private Integer systemBasic = 0;

    private Integer status = 1;

    private Integer showOrder = 0;

}
