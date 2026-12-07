package com.inmaytide.orbit.iam.constants;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * @author inmaytide
 * @since 2026/7/17
 */
@Getter
@RequiredArgsConstructor
public enum OrganizationType {
    
    GROUP(1, "集团"),
    COMPANY(2, "公司"),
    FACTORY(3, "工厂"),
    DEPARTMENT(4, "部门"),
    TEAM(5, "班组"),
    BRANCH(6, "分公司"),
    WORKSHOP(7, "车间"),
    CENTER(8, "中心"),
    STATION(9, "站点"),
    OTHER(99, "其他");

    private final Integer value;

    private final String description;

}
