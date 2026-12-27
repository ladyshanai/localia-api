package com.localia.api.payment.entity;

public enum RefundStatus {
    /** Pedido o por pedir: se reintenta solo hasta tener una respuesta. */
    PENDING,
    CONFIRMED,
    /** Mercado Pago lo rechazó: el dueño tiene que volver a intentarlo. */
    FAILED
}
