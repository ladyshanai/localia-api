package com.localia.api.payment.entity;

import com.localia.api.order.entity.CustomerOrder;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

/** Intento de pago de un pedido. Solo puede haber uno pendiente a la vez. */
@Entity
@Table(name = "payment")
public class Payment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_id", nullable = false, updatable = false)
    private CustomerOrder order;

    /** La cuenta que cobró, aunque después el local cambie de cuenta. */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "payment_account_id", nullable = false, updatable = false)
    private PaymentAccount account;

    /** Nos identifica ante Mercado Pago; también evita crear dos veces el mismo pago. */
    @Column(nullable = false, unique = true, updatable = false)
    private UUID reference = UUID.randomUUID();

    @Column(name = "mp_order_id", unique = true, length = 60)
    private String mpOrderId;

    @Column(name = "checkout_url", length = 1000)
    private String checkoutUrl;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private PaymentStatus status = PaymentStatus.CREATING;

    @Column(nullable = false, precision = 14, scale = 2, updatable = false)
    private BigDecimal amount;

    /** Comisión de Localia en pesos, decidida al crear el pago. Cero durante la prueba. */
    @Column(name = "marketplace_fee", nullable = false, precision = 14, scale = 2, updatable = false)
    private BigDecimal marketplaceFee;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt = OffsetDateTime.now();

    @Column(name = "checked_at", nullable = false)
    private OffsetDateTime checkedAt = createdAt;

    @Column(name = "approved_at")
    private OffsetDateTime approvedAt;

    protected Payment() {
    }

    public Payment(CustomerOrder order, PaymentAccount account, BigDecimal marketplaceFee) {
        this.order = order;
        this.account = account;
        this.amount = order.getTotal();
        this.marketplaceFee = marketplaceFee;
    }

    public void open(String newMpOrderId, String newCheckoutUrl) {
        mpOrderId = newMpOrderId;
        checkoutUrl = newCheckoutUrl;
        status = PaymentStatus.OPEN;
    }

    public void changeStatus(PaymentStatus newStatus) {
        status = newStatus;
        if (newStatus == PaymentStatus.APPROVED && approvedAt == null) {
            approvedAt = OffsetDateTime.now();
        }
    }

    public void markChecked() {
        checkedAt = OffsetDateTime.now();
    }

    public Long getId() {
        return id;
    }

    public CustomerOrder getOrder() {
        return order;
    }

    public PaymentAccount getAccount() {
        return account;
    }

    public UUID getReference() {
        return reference;
    }

    public String getMpOrderId() {
        return mpOrderId;
    }

    public String getCheckoutUrl() {
        return checkoutUrl;
    }

    public PaymentStatus getStatus() {
        return status;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public BigDecimal getMarketplaceFee() {
        return marketplaceFee;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }

    public OffsetDateTime getCheckedAt() {
        return checkedAt;
    }

    public OffsetDateTime getApprovedAt() {
        return approvedAt;
    }
}
