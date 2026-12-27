package com.localia.api.payment.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

@Configuration
@EnableConfigurationProperties(MercadoPagoProperties.class)
public class PaymentConfig {

    @Configuration
    @EnableScheduling
    @ConditionalOnProperty(name = "app.jobs.enabled", matchIfMissing = true)
    static class Jobs {
    }
}
