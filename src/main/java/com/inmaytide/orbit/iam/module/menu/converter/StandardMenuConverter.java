package com.inmaytide.orbit.iam.module.menu.converter;

import com.inmaytide.orbit.framework.core.domain.dto.TreeNode;
import com.inmaytide.orbit.iam.module.menu.domain.CreateOrUpdateStandardMenuRequest;
import com.inmaytide.orbit.iam.module.menu.domain.StandardMenu;
import com.inmaytide.orbit.iam.module.menu.domain.StandardMenuVO;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

/**
 * @author inmaytide
 * @since 2026/12/03
 */
@Mapper(componentModel = "spring")
public interface StandardMenuConverter {

    StandardMenuVO toVO(StandardMenu menu);

    StandardMenu toEntity(CreateOrUpdateStandardMenuRequest request);

    @Mapping(target = "target", source = "inst")
    TreeNode<StandardMenuVO> toTreeNode(StandardMenuVO inst);

}
