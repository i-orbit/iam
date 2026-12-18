package com.inmaytide.orbit.iam.module.organization.service.impl;

import com.baomidou.mybatisplus.core.incrementer.IdentifierGenerator;
import com.inmaytide.orbit.framework.core.domain.AuthenticatedUser;
import com.inmaytide.orbit.framework.core.domain.EffectiveDataScope;
import com.inmaytide.orbit.framework.filereference.service.FileReferenceRegistration;
import com.inmaytide.orbit.iam.module.organization.converter.OrganizationConverter;
import com.inmaytide.orbit.iam.module.organization.domain.Organization;
import com.inmaytide.orbit.iam.module.organization.domain.OrganizationSaveRequest;
import com.inmaytide.orbit.iam.module.organization.repository.OrganizationRepository;
import com.inmaytide.orbit.iam.module.tenant.service.TenantService;
import com.inmaytide.orbit.iam.module.user.service.AuthenticatedUserCache;
import com.inmaytide.orbit.iam.module.user.service.UserService;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class OrganizationServiceImplTests {

    /** Verifies that the path and cover reference both use the assigned organization ID. */
    @Test
    void createsOrganizationWithItsCoverReference() {
        var repository = mock(OrganizationRepository.class);
        var fileReferences = mock(FileReferenceRegistration.class);
        var userService = mock(UserService.class);
        var identifierGenerator = mock(IdentifierGenerator.class);
        var service = new OrganizationServiceImpl(repository, null, fileReferences,
                mock(TenantService.class), mock(AuthenticatedUserCache.class),
                mock(OrganizationConverter.class), userService, null, null, identifierGenerator);

        var user = new AuthenticatedUser();
        user.setEffectiveDataScope(EffectiveDataScope.builder().tenantId("tenant").tenantAdministrator(true).build());
        when(userService.getCurrentAuthenticatedUser()).thenReturn(Optional.of(user));
        when(identifierGenerator.nextUUID(any(Organization.class))).thenReturn("organization-id");
        when(repository.insert(any(Organization.class))).thenAnswer(invocation -> {
            Organization row = invocation.getArgument(0);
            assertThat(row.getId()).isEqualTo("organization-id");
            assertThat(row.getPath()).isEqualTo("/organization-id");
            return 1;
        });

        String fileId = "0123456789abcdef0123456789abcdef";
        var request = new OrganizationSaveRequest(null, "ORG", "Organization", null,
                1, 1, fileId, null, null, null, null, 0);
        TransactionSynchronizationManager.initSynchronization();
        try {
            service.create(request);
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }

        var order = inOrder(repository, fileReferences);
        order.verify(repository).insert(any(Organization.class));
        order.verify(fileReferences).set("tenant", "ORGANIZATION", "organization-id", "COVER", "DEFAULT", fileId);
    }
}
