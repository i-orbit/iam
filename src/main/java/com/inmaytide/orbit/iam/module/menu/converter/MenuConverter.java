package com.inmaytide.orbit.iam.module.menu.converter;

import com.inmaytide.orbit.iam.module.menu.domain.CreateOrUpdateMenuRequest;
import com.inmaytide.orbit.iam.module.menu.domain.Menu;
import com.inmaytide.orbit.iam.module.menu.domain.MenuVO;
import org.mapstruct.Mapper;

/**
 * @author inmaytide
 * @since 2026/11/30
 */
@Mapper(componentModel = "spring")
public interface MenuConverter {

    MenuVO toVO(Menu menu);

    Menu toEntity(CreateOrUpdateMenuRequest request);

}
