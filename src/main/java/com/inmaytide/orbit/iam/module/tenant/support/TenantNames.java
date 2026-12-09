package com.inmaytide.orbit.iam.module.tenant.support;

import org.apache.commons.lang3.StringUtils;

/**
 * 租户名称与简称处理。
 *
 * @author inmaytide
 * @since 2026/12/09
 */
public final class TenantNames {

    public static final int SHORT_NAME_MAX_LENGTH = 4;

    private TenantNames() {

    }

    /**
     * 简称优先, 为空时取名称前 4 个字符。
     */
    public static String normalizeShortName(String shortName, String name) {
        String value = StringUtils.trimToEmpty(shortName);
        if (StringUtils.isNotBlank(value)) {
            return take(value, SHORT_NAME_MAX_LENGTH);
        }
        return deriveShortName(name);
    }

    public static String deriveShortName(String name) {
        if (StringUtils.isBlank(name)) {
            return null;
        }
        return take(name, SHORT_NAME_MAX_LENGTH);
    }

    private static String take(String value, int maxLength) {
        StringBuilder builder = new StringBuilder();
        value.codePoints()
                .filter(codePoint -> !Character.isWhitespace(codePoint))
                .limit(maxLength)
                .forEach(builder::appendCodePoint);
        return builder.isEmpty() ? null : builder.toString();
    }

    public static boolean isTooLong(String shortName) {
        return StringUtils.isNotBlank(shortName)
                && shortName.codePointCount(0, shortName.length()) > SHORT_NAME_MAX_LENGTH;
    }

}
