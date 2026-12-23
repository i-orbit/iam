package com.inmaytide.orbit.iam.module.position.service;

import com.inmaytide.orbit.framework.core.domain.dto.AffectedResult;
import com.inmaytide.orbit.iam.module.position.domain.PositionSaveRequest;
import com.inmaytide.orbit.iam.module.position.repository.PositionRepository;

import java.util.List;

/** Manages positions and their members within the current tenant. */
public interface PositionService {

    /** Returns all positions in the current tenant. */
    List<PositionRepository.Details> list();

    /** Returns the members of a position identified by its tenant-local ID. */
    List<PositionRepository.Member> members(String id);

    /** Applies the form to the given position or creates one if id is null, returning its ID. */
    String save(String id, PositionSaveRequest form);

    /** Deletes an unoccupied position by ID and returns the affected count. */
    AffectedResult delete(String id);

    /** Assigns userId to position id when add is true, otherwise removes it, and returns the affected count. */
    AffectedResult changeMember(String id, String userId, boolean add);
}
