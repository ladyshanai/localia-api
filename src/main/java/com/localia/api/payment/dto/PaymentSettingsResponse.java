package com.localia.api.payment.dto;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

/**
 * @param available         si Localia tiene configurado Mercado Pago
 * @param testMode          los cobros son de mentira (solo desarrollo)
 * @param needsReconnection el permiso venció, se anuló o está por vencer sin poder renovarse
 * @param trialEndsAt       null si la prueba todavía no empezó
 */
public record PaymentSettingsResponse(
        boolean available,
        boolean testMode,
        boolean connected,
        boolean acceptsOrders,
        boolean needsReconnection,
        OffsetDateTime trialEndsAt,
        BigDecimal commissionPercent
) {
}
