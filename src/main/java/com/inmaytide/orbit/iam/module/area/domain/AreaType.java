package com.inmaytide.orbit.iam.module.area.domain;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "区域类型")
public enum AreaType {

    GEOGRAPHIC_REGION,
    FACTORY_SITE,
    PRODUCTION_AREA,
    OTHER

}
