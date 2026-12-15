package com.inmaytide.orbit.iam.module.file.repository;

import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.Instant;

/** Stores undelivered file reference events alongside business transactions. */
@Mapper
public interface FileReferenceOutbox {

    /**
     * Queues the desired state of a reference slot.
     *
     * @param tenantId business tenant
     * @param ownerId business object identifier
     * @param ownerType business object type
     * @param purpose file usage
     * @param referenceKey stable slot identifier within the purpose
     * @param fileId new file identifier, or null to clear the slot
     */
    @Insert("""
            INSERT INTO file_reference_outbox (event_id, tenant_id, owner_id, file_id, owner_type, purpose, reference_key)
            VALUES (UUID(), #{tenantId}, #{ownerId}, #{fileId,jdbcType=VARCHAR}, #{ownerType}, #{purpose}, #{referenceKey})
            """)
    void enqueue(@Param("tenantId") String tenantId, @Param("ownerType") String ownerType,
                 @Param("ownerId") String ownerId, @Param("purpose") String purpose,
                 @Param("referenceKey") String referenceKey, @Param("fileId") String fileId);

    /**
     * Locks the oldest event so concurrent dispatchers preserve delivery order.
     *
     * @return next event, or null when the queue is empty
     */
    @Select("""
            SELECT id, event_id, tenant_id, owner_id, file_id, occurred_at, owner_type, purpose, reference_key
            FROM file_reference_outbox ORDER BY id LIMIT 1 FOR UPDATE
            """)
    Event next();

    /**
     * Removes an event after Core acknowledges it.
     *
     * @param id local queue identifier
     */
    @Delete("DELETE FROM file_reference_outbox WHERE id = #{id}")
    void acknowledge(long id);

    /**
     * Carries the queued state change for one reference slot.
     *
     * @param id local queue identifier
     * @param eventId idempotency key consumed by Core
     * @param tenantId business tenant
     * @param ownerId business object identifier
     * @param ownerType business object type
     * @param purpose file usage
     * @param referenceKey stable slot identifier within the purpose
     * @param fileId new file identifier, or null to clear the slot
     * @param occurredAt timestamp of the queued change
     */
    record Event(long id, String eventId, String tenantId, String ownerId, String fileId, Instant occurredAt,
                 String ownerType, String purpose, String referenceKey) {
    }
}
