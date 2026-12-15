package com.inmaytide.orbit.iam.module.file.controller;

import com.inmaytide.orbit.iam.module.file.service.FileReferenceUsageSource;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Exposes committed file usage across IAM business modules. */
@RestController
@RequestMapping("/api/file-reference-usage")
@RequiredArgsConstructor
public class FileReferenceUsageController {

    private final List<FileReferenceUsageSource> sources;

    /**
     * Checks global usage without revealing organization or tenant identifiers.
     *
     * @param id file identifier
     * @return whether any committed IAM business object references the file
     */
    @PreAuthorize("isAuthenticated()")
    @GetMapping("/{id}")
    public boolean hasActiveReferences(@PathVariable String id) {
        return sources.stream().anyMatch(source -> source.isInUse(id));
    }
}
