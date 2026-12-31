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

@Getter
@RequiredArgsConstructor
public enum AreaType {

    GEOGRAPHIC_REGION(1, "地理区划"),

    ADMINISTRATIVE_DIVISION(2, "行政区划"),

    FACTORY_SITE(3, "厂站"),

    PRODUCTION_AREA(4, "生产区域"),

    OTHER(99, "其它");

    @JsonValue
    @EnumValue
    private final Integer value;

    private final String description;

    @JsonCreator
    public static AreaType withValue(Integer value) {
        return Stream.of(values())
                .filter(e -> Objects.equals(value, e.getValue()))
                .findFirst()
                .orElseThrow(() -> new ProblemDetailsException(ErrorCode.NOT_FOUND, "未找到指定区域类型, 「value: %d」".formatted(value)));
    }
}
