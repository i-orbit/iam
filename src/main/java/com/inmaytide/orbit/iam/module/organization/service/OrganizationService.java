package com.inmaytide.orbit.iam.module.organization.service;

import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.inmaytide.orbit.framework.core.domain.dto.AffectedResult;
import com.inmaytide.orbit.framework.core.domain.dto.TreeNode;
import com.inmaytide.orbit.iam.module.organization.domain.Organization;
import com.inmaytide.orbit.iam.module.organization.domain.OrganizationVO;
import com.inmaytide.orbit.iam.module.organization.domain.OrganizationSaveRequest;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

/**
 * @author inmaytide
 * @since 2026/7/17
 */
public interface OrganizationService {

    String RESOURCE_TYPE = "Organization";

    @Cacheable(cacheNames = "organization", key = "#tenantId")
    List<Organization> allOfTenant(String tenantId);

    List<String> listAuthorizedIdsByUserId(String userId);

    Map<String, String> findFieldValues(List<String> ids, SFunction<Organization, String> valueColumn);

    List<TreeNode<OrganizationVO>> tree();

    OrganizationVO get(String id);

    @Transactional(isolation = Isolation.READ_COMMITTED)
    OrganizationVO create(OrganizationSaveRequest request);

    @Transactional(isolation = Isolation.READ_COMMITTED)
    OrganizationVO update(String id, OrganizationSaveRequest request);

    @Transactional(isolation = Isolation.READ_COMMITTED)
    AffectedResult delete(String id);
}
