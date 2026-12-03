package com.library.audit.service;

import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Registers {@link NoOpAuditService} only when no other {@link AuditService} bean exists, so the real
 * implementation takes over without touching this class. F13: declare it as a {@code @Service} class
 * (component scan registers it before this condition is checked), not as a {@code @Bean} in another
 * configuration class, where the order would decide; or delete this class together with the no-op.
 */
@Configuration(proxyBeanMethods = false)
public class AuditServiceConfig {

    @Bean
    @ConditionalOnMissingBean(AuditService.class)
    public AuditService noOpAuditService() {
        return new NoOpAuditService();
    }
}
