package com.localia.api.payment.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

/** Devolución total de un pago. */
@Entity
@Table(name = "refund")
public class Refund {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "payment_id", nullable = false, unique = true, updatable = false)
    private Payment payment;

    /** La misma mientras no haya respuesta: Mercado Pago no devuelve dos veces. */
    @Column(name = "idempotency_key", nullable = false)
    private UUID idempotencyKey = UUID.randomUUID();

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private RefundStatus status = RefundStatus.PENDING;

    @Column(nullable = false, precision = 14, scale = 2, updatable = false)
    private BigDecimal amount;

    /** Lo que ve el dueño si falló. */
    @Column(length = 300)
    private String problem;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt = OffsetDateTime.now();

    @Column(name = "attempted_at")
    private OffsetDateTime attemptedAt;

    @Column(name = "confirmed_at")
    private OffsetDateTime confirmedAt;

    protected Refund() {
    }

    public Refund(Payment payment) {
        this.payment = payment;
        this.amount = payment.getAmount();
    }

    public void markAttempted() {
        attemptedAt = OffsetDateTime.now();
    }

    public void confirm() {
        status = RefundStatus.CONFIRMED;
        problem = null;
        confirmedAt = OffsetDateTime.now();
    }

    public void fail(String reason) {
        status = RefundStatus.FAILED;
        problem = reason;
    }

    public void retry() {
        status = RefundStatus.PENDING;
        problem = null;
        idempotencyKey = UUID.randomUUID();
    }

    public Long getId() {
        return id;
    }

    public Payment getPayment() {
        return payment;
    }

    public UUID getIdempotencyKey() {
        return idempotencyKey;
    }

    public RefundStatus getStatus() {
        return status;
    }

    public String getProblem() {
        return problem;
    }
}
