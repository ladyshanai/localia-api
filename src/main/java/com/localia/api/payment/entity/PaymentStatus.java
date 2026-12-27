package com.localia.api.payment.entity;

public enum PaymentStatus {
    /** Se está pidiendo a Mercado Pago. */
    CREATING,
    /** El cliente puede pagar. */
    OPEN,
    /** Mercado Pago lo está revisando. */
    PROCESSING,
    APPROVED,
    /** Rechazado, cancelado o vencido. */
    FAILED,
    REFUNDED,
    /** El cliente desconoció el pago ante su banco. */
    CHARGED_BACK,
    /** Lo que informa Mercado Pago no coincide con el pedido. */
    MISMATCH;

    public boolean isPending() {
        return this == CREATING || this == OPEN || this == PROCESSING;
    }
}
