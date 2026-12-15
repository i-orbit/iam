package com.inmaytide.orbit.iam.module.file.service;

import com.inmaytide.orbit.framework.core.exception.CommonErrorCode;
import com.inmaytide.orbit.framework.core.exception.ProblemDetailsException;
import com.inmaytide.orbit.framework.security.SecurityUtils;
import com.inmaytide.orbit.iam.module.file.client.FileLibraryClient;
import com.inmaytide.orbit.iam.module.file.repository.FileReferenceOutbox;
import lombok.RequiredArgsConstructor;
import org.redisson.api.RedissonClient;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;

import java.util.concurrent.TimeUnit;

/** Registers file reference changes from IAM business transactions. */
@Service
@RequiredArgsConstructor
public class FileReferenceRegistration {

    private final FileLibraryClient files;
    private final FileReferenceOutbox outbox;
    private final RedissonClient redisson;

    /**
     * Queues the desired file for a business slot in the caller's transaction.
     *
     * @param tenantId business tenant
     * @param ownerType business object type
     * @param ownerId business object identifier
     * @param purpose usage within the object
     * @param referenceKey stable slot identifier within the purpose
     * @param fileId desired file identifier, or null to release it
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void set(String tenantId, String ownerType, String ownerId, String purpose, String referenceKey, String fileId) {
        requireIdentifier(tenantId, 64, "tenantId");
        requireIdentifier(ownerType, 32, "ownerType");
        requireIdentifier(ownerId, 64, "ownerId");
        requireIdentifier(purpose, 64, "purpose");
        requireIdentifier(referenceKey, 64, "referenceKey");
        if (fileId != null) {
            if (!fileId.matches("[0-9a-f]{32}")) {
                throw new IllegalArgumentException("Invalid fileId");
            }
            requireActiveFile(fileId);
        }
        outbox.enqueue(tenantId, ownerType, ownerId, purpose, referenceKey, fileId);
    }

    /**
     * Validates identifiers before a change can enter the outbox.
     *
     * @param value identifier to validate
     * @param maximumLength storage limit
     * @param field field name for validation failures
     */
    private static void requireIdentifier(String value, int maximumLength, String field) {
        if (value == null || value.length() > maximumLength || !value.matches("[a-zA-Z0-9_.-]+")) {
            throw new IllegalArgumentException("Invalid " + field);
        }
    }

    /**
     * Holds the file archive lock until the business transaction commits or rolls back.
     *
     * @param id file identifier to validate and protect
     */
    private void requireActiveFile(String id) {
        var lock = redisson.getLock("orbit:file-reference:" + id);
        try {
            if (!lock.tryLock(10, TimeUnit.SECONDS)) {
                throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "File reference is being modified; retry");
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "File reference validation was interrupted", e);
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                lock.unlock();
            }
        });
        String authorization = SecurityUtils.getToken().map(token -> "Bearer " + token)
                .orElseThrow(() -> new AccessDeniedException("User token required"));
        try {
            files.requireActiveFile(authorization, id);
        } catch (HttpClientErrorException.NotFound e) {
            throw new ProblemDetailsException(CommonErrorCode.INVALID_PARAMETER, "Referenced file is missing or archived");
        } catch (RestClientException e) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Could not validate referenced file", e);
        }
    }
}
