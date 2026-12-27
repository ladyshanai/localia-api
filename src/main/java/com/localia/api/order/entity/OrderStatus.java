package com.localia.api.order.entity;

public enum OrderStatus {
    /** El local todavía no lo ve. */
    PENDING_PAYMENT,
    /** Pagado y confirmado por Mercado Pago. */
    RECEIVED,
    IN_PREPARATION,
    READY,
    DELIVERED,
    /** No se pagó a tiempo. Si el pago se acredita después, el local decide si lo acepta o lo reembolsa. */
    EXPIRED,
    /** Hasta que Mercado Pago confirma la devolución. */
    REFUND_IN_PROGRESS,
    CANCELED
}
