package com.inmaytide.orbit.iam.module.organization.converter;

import com.inmaytide.orbit.framework.core.domain.EffectiveDataScope;
import com.inmaytide.orbit.framework.core.domain.dto.TreeNode;
import com.inmaytide.orbit.iam.module.organization.domain.Organization;
import com.inmaytide.orbit.iam.module.organization.domain.OrganizationVO;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.Named;

/**
 * @author inmaytide
 * @since 2026/12/16
 */
@Mapper(componentModel = "spring")
public interface OrganizationConverter {

    OrganizationVO toVO(Organization inst);

    @Mapping(target = "target", source = "inst")
    @Mapping(target = "authorized", source = "authorized")
    TreeNode<OrganizationVO> toTreeNode(OrganizationVO inst, boolean authorized);

    @Named("toTreeNode")
    default TreeNode<OrganizationVO> toTreeNode(Organization organization, EffectiveDataScope access) {
        OrganizationVO vo = this.toVO(organization);
        boolean isAuthorized = access.isAuthorizedOrganization(organization.summarize());
        return toTreeNode(vo, isAuthorized);
    }

}
