package com.inmaytide.orbit.iam.constants;

import com.inmaytide.orbit.framework.core.enums.BusinessDescriptor;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * Business object codes published by iam.
 */
@Getter
@RequiredArgsConstructor
public enum BusinessType implements BusinessDescriptor {

    AREA(Codes.AREA),
    MENU(Codes.MENU),
    STANDARD_MENU(Codes.STANDARD_MENU),
    MODULE(Codes.MODULE),
    ORGANIZATION(Codes.ORGANIZATION),
    ROLE(Codes.ROLE),
    TENANT_ORDER(Codes.TENANT_ORDER),
    TENANT(Codes.TENANT),
    USER(Codes.USER),
    USER_GROUP(Codes.USER_GROUP),
    POSITION(Codes.POSITION);

    private final String code;

    /**
     * Java annotations require compile-time constants and cannot call getCode().
     */
    public static final class Codes {

        public static final String AREA = "AREA";
        public static final String MENU = "MENU";
        public static final String STANDARD_MENU = "STANDARD_MENU";
        public static final String MODULE = "MODULE";
        public static final String ORGANIZATION = "ORGANIZATION";
        public static final String ROLE = "ROLE";
        public static final String TENANT_ORDER = "TENANT_ORDER";
        public static final String TENANT = "TENANT";
        public static final String USER = "USER";
        public static final String USER_GROUP = "USER_GROUP";
        public static final String POSITION = "POSITION";

        private Codes() {
        }

    }

}
