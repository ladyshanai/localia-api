package com.localia.api.payment.client;

import java.math.BigDecimal;

public record MercadoPagoOrder(
        String id,
        String status,
        String userId,
        String externalReference,
        String currency,
        BigDecimal totalAmount,
        BigDecimal paidAmount,
        String checkoutUrl
) {
}
