package com.inmaytide.orbit.iam.module.tenant.service;

import com.inmaytide.orbit.iam.constants.BusinessType;
import com.inmaytide.orbit.framework.core.domain.dto.MessageCreateEvent;
import com.inmaytide.orbit.framework.core.enums.MessageSendMode;
import java.util.List;
import com.inmaytide.orbit.framework.core.producer.KafkaProducer;
import com.inmaytide.orbit.iam.module.tenant.domain.TenantVO;
import com.inmaytide.orbit.iam.module.tenant.domain.CreatedTenantVO;
import com.inmaytide.orbit.framework.core.utils.CodecUtils;
import org.springframework.data.redis.core.StringRedisTemplate;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Objects;
import java.util.ResourceBundle;
import java.util.stream.Collectors;

/** Publishes only committed tenant registrations, retrying unacknowledged events. */
@Service
@EnableScheduling
@RequiredArgsConstructor
public class TenantWelcomeOutbox {

    private static final ResourceBundle TEXT = ResourceBundle.getBundle("tenant-welcome");
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")
            .withZone(ZoneId.of("Asia/Shanghai"));

    private final JdbcTemplate jdbc;
    private final KafkaProducer producer;
    private final ObjectMapper mapper;
    private final StringRedisTemplate redis;

    /** Preserves the existing local outbox format for registrations queued before migration. */
    private record TenantWelcome(String tenantId, String administratorId, String email, String phone,
                                 String title, String content) {
        /** Returns the registration's delivery plan using the tenant ID as its stable message ID. */
        MessageCreateEvent toMessage() {
            return new MessageCreateEvent(tenantId, tenantId, "TENANT_WELCOME", "iam",
                    BusinessType.TENANT.getCode(), tenantId, title, content, "/account", List.of(
                    new MessageCreateEvent.Recipient(administratorId, MessageSendMode.SYSTEM, null),
                    new MessageCreateEvent.Recipient(administratorId, MessageSendMode.EMAIL, email),
                    new MessageCreateEvent.Recipient(administratorId, MessageSendMode.SMS, phone)));
        }
    }

    /** Stores a welcome snapshot for the new tenant and administrator in the creation transaction. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void enqueue(CreatedTenantVO tenant, String administratorId) {
        // Keep credentials out of Kafka, the inbox and the shared SMS body.
        String key = "orbit:welcome:" + tenant.getId() + ":" + administratorId + ":" + tenant.getContactEmail();
        String credentials = tenant.getAdministratorUsername() + "\n" + tenant.getAdministratorInitialPassword();
        redis.opsForValue().set(key, CodecUtils.encrypt(credentials), java.time.Duration.ofMinutes(15));
        var event = new TenantWelcome(tenant.getId(), administratorId, tenant.getContactEmail(),
                tenant.getContactPhone(), TEXT.getString("title"), content(tenant));
        jdbc.update("INSERT INTO tenant_welcome_outbox (tenant_id, payload) VALUES (?, ?)",
                tenant.getId(), mapper.writeValueAsString(event));
    }

    /** Returns the tenant's effective limits and validity at registration, excluding credentials. */
    static String content(TenantVO tenant) {
        String quotas = tenant.getQuotas().stream()
                .map(q -> q.getName() + (q.getValue() == null ? TEXT.getString("unlimited")
                        : q.getValue() + Objects.toString(q.getUnit(), "")))
                .collect(Collectors.joining(TEXT.getString("separator")));
        String start = TIME.format(Objects.requireNonNullElseGet(tenant.getCreatedAt(), Instant::now));
        String end = tenant.getExpiredAt() == null ? TEXT.getString("permanent") : TIME.format(tenant.getExpiredAt());
        return TEXT.getString("body").formatted(tenant.getContactName(), tenant.getName(), tenant.getCode(),
                TEXT.getString(tenant.getDeploymentMode().trim()), tenant.getEdition() == null || tenant.getEdition().isBlank()
                        ? "" : TEXT.getString("edition").formatted(tenant.getEdition()),
                quotas.isEmpty() ? TEXT.getString("unspecified") : quotas, start, end);
    }

    /** Locks a pending registration until Kafka acknowledges it, allowing retries after rollback. */
    @Scheduled(fixedDelayString = "${application.tenant-welcome.publish-delay-ms:2000}")
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void publish() {
        jdbc.query("""
                SELECT tenant_id, payload FROM tenant_welcome_outbox
                ORDER BY created_at LIMIT 1 FOR UPDATE SKIP LOCKED
                """, row -> {
            String id = row.getString("tenant_id");
            var event = mapper.readValue(row.getString("payload"), TenantWelcome.class).toMessage();
            producer.send(MessageCreateEvent.TOPIC, event.id(), mapper.writeValueAsString(event)).join();
            jdbc.update("DELETE FROM tenant_welcome_outbox WHERE tenant_id = ?", id);
        });
    }
}
