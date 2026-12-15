package com.inmaytide.orbit.iam.module.file.service;

import com.inmaytide.orbit.framework.core.producer.KafkaProducer;
import com.inmaytide.orbit.iam.module.file.repository.FileReferenceOutbox;
import lombok.extern.slf4j.Slf4j;

import java.util.Locale;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.ObjectMapper;

/** Delivers committed file updates to Core. */
@Slf4j
@Component
@EnableScheduling
public class FileReferencePublisher {

    private static final String TOPIC = "orbit.file-reference.changes";

    private final FileReferenceOutbox outbox;
    private final KafkaProducer producer;
    private final ObjectMapper objectMapper;
    private final TransactionTemplate transaction;

    /**
     * Configures delivery using a fresh IAM transaction per queued event.
     *
     * @param outbox pending updates
     * @param producer Kafka producer
     * @param objectMapper JSON serializer
     * @param transactionManager IAM transaction manager
     */
    public FileReferencePublisher(FileReferenceOutbox outbox, KafkaProducer producer, ObjectMapper objectMapper,
                                   PlatformTransactionManager transactionManager) {
        this.outbox = outbox;
        this.producer = producer;
        this.objectMapper = objectMapper;
        this.transaction = new TransactionTemplate(transactionManager);
        this.transaction.setIsolationLevel(TransactionDefinition.ISOLATION_READ_COMMITTED);
    }

    /** Publishes pending events and removes each event only after the broker acknowledges it. */
    @Scheduled(fixedDelayString = "${application.file-reference.publish-delay-ms:5000}")
    public void publish() {
        try {
            for (int count = 0; count < 100; count++) {
                if (!Boolean.TRUE.equals(transaction.execute(status -> publishNext()))) {
                    return;
                }
            }
        } catch (RuntimeException e) {
            log.warn("Could not publish file references; queued events will be retried", e);
        }
    }

    /**
     * Delivers the next event while preserving queue order across publisher instances.
     *
     * @return whether an event was delivered
     */
    private boolean publishNext() {
        var event = outbox.next();
        if (event == null) {
            return false;
        }
        String key = String.join(":", event.tenantId(), event.ownerType(), event.ownerId(),
                event.purpose(), event.referenceKey()).toLowerCase(Locale.ROOT);
        producer.send(TOPIC, key, objectMapper.writeValueAsString(event)).join();
        outbox.acknowledge(event.id());
        return true;
    }
}
