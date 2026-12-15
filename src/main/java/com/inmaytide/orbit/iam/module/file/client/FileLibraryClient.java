package com.inmaytide.orbit.iam.module.file.client;

import com.inmaytide.orbit.framework.clients.autoconfigure.ServiceClient;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.service.annotation.GetExchange;

/** Validates file identifiers against the file library. */
@ServiceClient(service = "core:30701")
public interface FileLibraryClient {

    /**
     * Requires an existing, active file.
     *
     * @param authorization caller authorization header
     * @param id file identifier
     */
    @GetExchange("/api/files/{id}")
    void requireActiveFile(@RequestHeader("Authorization") String authorization, @PathVariable("id") String id);
}
