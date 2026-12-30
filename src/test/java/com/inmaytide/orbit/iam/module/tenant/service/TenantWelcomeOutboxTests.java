package com.inmaytide.orbit.iam.module.tenant.service;

import com.inmaytide.orbit.iam.module.tenant.domain.CreatedTenantVO;
import com.inmaytide.orbit.iam.module.tenant.domain.TenantQuotaVO;
import com.inmaytide.orbit.framework.core.domain.dto.MessageCreateEvent;
import com.inmaytide.orbit.framework.core.producer.KafkaProducer;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowCallbackHandler;
import tools.jackson.databind.ObjectMapper;

import java.sql.ResultSet;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

class TenantWelcomeOutboxTests {

    /** Verifies that only the short-lived email cache receives the credentials. */
    @Test
    void separatesMailCredentials() {
        var jdbc = mock(JdbcTemplate.class);
        var redis = mock(org.springframework.data.redis.core.StringRedisTemplate.class, RETURNS_DEEP_STUBS);
        var tenant = new CreatedTenantVO();
        tenant.setId("tenant");
        tenant.setContactEmail("admin@example.org");
        tenant.setAdministratorUsername("admin");
        tenant.setAdministratorInitialPassword("temporary-secret");
        tenant.setDeploymentMode("PRIVATE");
        tenant.setQuotas(List.of());
        new TenantWelcomeOutbox(jdbc, null, new ObjectMapper(), redis).enqueue(tenant, "user");
        var value = org.mockito.ArgumentCaptor.forClass(String.class);
        verify(redis.opsForValue()).set(eq("orbit:welcome:tenant:user:admin@example.org"), value.capture(),
                eq(java.time.Duration.ofMinutes(15)));
        assertThat(com.inmaytide.orbit.framework.core.utils.CodecUtils.decrypt(value.getValue()))
                .isEqualTo("admin\ntemporary-secret");
        verify(jdbc).update(startsWith("INSERT"), eq("tenant"), org.mockito.AdditionalMatchers.not(contains("temporary-secret")));
    }

    /** Ensures a failed broker acknowledgement leaves the registration available for retry. */
    @Test
    void removesOnlyAcknowledgedEvents() throws Exception {
        var jdbc = mock(JdbcTemplate.class);
        var producer = mock(KafkaProducer.class);
        var outbox = new TenantWelcomeOutbox(jdbc, producer, new ObjectMapper(), null);
        var row = mock(ResultSet.class);
        when(row.getString("tenant_id")).thenReturn("tenant");
        when(row.getString("payload")).thenReturn("""
                {"tenantId":"tenant","administratorId":"user","email":"admin@example.org",
                 "phone":"123","title":"Welcome","content":"Details"}
                """);
        doAnswer(call -> {
            call.getArgument(1, RowCallbackHandler.class).processRow(row);
            return null;
        }).when(jdbc).query(contains("FOR UPDATE SKIP LOCKED"), any(RowCallbackHandler.class));
        when(producer.send(eq(MessageCreateEvent.TOPIC), eq("tenant"), anyString()))
                .thenReturn(CompletableFuture.failedFuture(new IllegalStateException()))
                .thenReturn(CompletableFuture.completedFuture(null));
        assertThatThrownBy(outbox::publish).isInstanceOf(CompletionException.class);
        verify(jdbc, never()).update(startsWith("DELETE"), eq("tenant"));
        outbox.publish();
        var payload = org.mockito.ArgumentCaptor.forClass(String.class);
        verify(producer, times(2)).send(eq(MessageCreateEvent.TOPIC), eq("tenant"), payload.capture());
        var event = new ObjectMapper().readValue(payload.getValue(), MessageCreateEvent.class);
        assertThat(event.source()).isEqualTo("iam");
        assertThat(event.businessType()).isEqualTo("TENANT");
        assertThat(event.businessId()).isEqualTo(event.tenantId());
        assertThat(event.messageType()).isEqualTo("TENANT_WELCOME");
        assertThat(event.url()).isEqualTo("/account");
        assertThat(event.recipients()).extracting(MessageCreateEvent.Recipient::deliveryAddress)
                .containsExactly(null, "admin@example.org", "123");
        verify(jdbc).update(startsWith("DELETE"), eq("tenant"));
    }

    /** Checks the registration snapshot, local dates, unlimited quotas and credential exclusion. */
    @Test
    void formatsEffectiveTermsWithoutCredentials() {
        var tenant = new CreatedTenantVO();
        tenant.setName("Acme");
        tenant.setContactName("Jo");
        tenant.setCode("ACM");
        tenant.setDeploymentMode("PRIVATE");
        tenant.setEdition("Enterprise");
        tenant.setAdministratorInitialPassword("never-send");
        tenant.setCreatedAt(Instant.parse("2026-01-01T00:00:00Z"));
        tenant.setExpiredAt(Instant.parse("2027-01-01T00:00:00Z"));
        tenant.setQuotas(List.of(new TenantQuotaVO("MAX_USERS", "Seats", "users", 42L),
                new TenantQuotaVO("MAX_ONLINE_USERS", "Online", null, null)));
        assertThat(TenantWelcomeOutbox.content(tenant)).contains("Acme", "ACM", "Enterprise", "Seats42users",
                "Online不限", "2026-01-01 08:00:00", "2027-01-01 08:00:00").doesNotContain("never-send", "null");
        tenant.setExpiredAt(null);
        tenant.setEdition(null);
        assertThat(TenantWelcomeOutbox.content(tenant)).contains("长期有效").doesNotContain("null");
    }
}
