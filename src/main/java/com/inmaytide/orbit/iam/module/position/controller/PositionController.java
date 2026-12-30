package com.inmaytide.orbit.iam.module.position.controller;

import com.inmaytide.orbit.iam.constants.BusinessType;
import com.inmaytide.orbit.framework.core.domain.dto.AffectedResult;
import com.inmaytide.orbit.framework.log.OperationType;
import com.inmaytide.orbit.framework.log.annotation.OperationLog;
import com.inmaytide.orbit.iam.module.position.domain.PositionSaveRequest;
import com.inmaytide.orbit.iam.module.position.repository.PositionRepository;
import com.inmaytide.orbit.iam.module.position.service.PositionService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/positions")
@RequiredArgsConstructor
public class PositionController {
    private final PositionService service;

    /** Returns the current tenant's position tree entries. */
    @GetMapping
    public List<PositionRepository.Details> list() {
        return service.list();
    }

    /** Returns the personnel assigned to the requested position ID. */
    @GetMapping("/{id}/members")
    public List<PositionRepository.Member> members(@PathVariable String id) {
        return service.members(id);
    }

    /** Creates a position from the submitted fields and returns its ID. */
    @PostMapping
    @OperationLog(operationType = OperationType.CREATE, businessType = BusinessType.Codes.POSITION)
    public Map<String, String> create(@Valid @RequestBody PositionSaveRequest form) {
        return Map.of("id", service.save(null, form));
    }

    /** Updates the given position using the submitted fields and returns its ID. */
    @PutMapping("/{id}")
    @OperationLog(operationType = OperationType.UPDATE, businessType = BusinessType.Codes.POSITION)
    public Map<String, String> update(@PathVariable String id, @Valid @RequestBody PositionSaveRequest form) {
        return Map.of("id", service.save(id, form));
    }

    /** Deletes the specified position and returns the result. */
    @DeleteMapping("/{id}")
    @OperationLog(operationType = OperationType.DELETE, businessType = BusinessType.Codes.POSITION)
    public AffectedResult delete(@PathVariable String id) {
        return service.delete(id);
    }

    /** Assigns the specified user to the position and returns the result. */
    @PutMapping("/{id}/members/{userId}")
    @OperationLog(operationType = OperationType.UPDATE, businessType = BusinessType.Codes.POSITION)
    public AffectedResult assign(@PathVariable String id, @PathVariable String userId) {
        return service.changeMember(id, userId, true);
    }

    /** Removes the specified user from the position and returns the result. */
    @DeleteMapping("/{id}/members/{userId}")
    @OperationLog(operationType = OperationType.UPDATE, businessType = BusinessType.Codes.POSITION)
    public AffectedResult remove(@PathVariable String id, @PathVariable String userId) {
        return service.changeMember(id, userId, false);
    }
}
