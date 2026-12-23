package com.inmaytide.orbit.iam.module.position.service;

import com.inmaytide.orbit.framework.core.exception.ProblemDetailsException;
import com.inmaytide.orbit.iam.module.organization.repository.OrganizationRepository;
import com.inmaytide.orbit.iam.module.position.domain.Position;
import com.inmaytide.orbit.iam.module.position.repository.PositionRepository;
import com.inmaytide.orbit.iam.module.position.service.impl.PositionServiceImpl;
import com.inmaytide.orbit.iam.module.tenant.service.TenantService;
import com.inmaytide.orbit.iam.module.tenant.support.TenantScope;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

class PositionServiceTests {
    private final PositionRepository repository = mock(PositionRepository.class);
    private final PositionService service = new PositionServiceImpl(repository, mock(OrganizationRepository.class), mock(TenantService.class));

    /** Verifies that an occupied position retains its assignments when deletion fails. */
    @Test
    void preventsDeletingOccupiedPositions() {
        try (var scope = mockStatic(TenantScope.class)) {
            scope.when(TenantScope::requireCurrentTenantId).thenReturn("tenant");
            when(repository.selectOne(any())).thenReturn(new Position());
            when(repository.members("tenant", "position")).thenReturn(List.of(
                    new PositionRepository.Member("user", "alex", "Alex", "001")));
            assertThrows(ProblemDetailsException.class, () -> service.delete("position"));
            verify(repository, never()).remove(any(), any());
            verify(repository, never()).deleteById(any(Position.class));
        }
    }

    /** Verifies that missing or out-of-scope positions cannot receive assignments. */
    @Test
    void rejectsAssignmentsOutsideTenant() {
        try (var scope = mockStatic(TenantScope.class)) {
            scope.when(TenantScope::requireCurrentTenantId).thenReturn("tenant");
            assertThrows(ProblemDetailsException.class, () -> service.changeMember("other", "user", true));
            verify(repository, never()).assign(any(), any(), any());
        }
    }
}
