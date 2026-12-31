package com.inmaytide.orbit.iam.constants;

import com.baomidou.mybatisplus.annotation.EnumValue;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import com.inmaytide.orbit.framework.core.exception.ErrorCode;
import com.inmaytide.orbit.framework.core.exception.ProblemDetailsException;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

import java.util.Objects;
import java.util.stream.Stream;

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

    @JsonValue
    @EnumValue
    private final Integer value;

    private final String description;

    @JsonCreator
    public static OrganizationType withValue(Integer value) {
        return Stream.of(values())
                .filter(e -> Objects.equals(value, e.getValue()))
                .findFirst()
                .orElseThrow(() -> new ProblemDetailsException(ErrorCode.NOT_FOUND, "未找到指定组织类型, 「value: %d」".formatted(value)));
    }

}
