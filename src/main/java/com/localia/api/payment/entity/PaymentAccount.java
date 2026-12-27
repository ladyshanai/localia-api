package com.localia.api.payment.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.OffsetDateTime;

/** Cuenta de Mercado Pago autorizada por su titular. Puede cobrar en más de un local. */
@Entity
@Table(name = "payment_account")
public class PaymentAccount {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "mp_user_id", nullable = false, unique = true, length = 40, updatable = false)
    private String mpUserId;

    /** Cifrado. */
    @Column(name = "access_token", nullable = false, length = 1000)
    private String accessToken;

    /** Cifrado. Null si no se puede renovar. */
    @Column(name = "refresh_token", length = 1000)
    private String refreshToken;

    @Column(name = "expires_at", nullable = false)
    private OffsetDateTime expiresAt;

    /** El titular le quitó el permiso a Localia. */
    @Column(nullable = false)
    private boolean revoked;

    /** Sigue cobrando hasta expiresAt, pero hay que volver a conectarla. */
    @Column(name = "renewal_failed", nullable = false)
    private boolean renewalFailed;

    @Column(name = "connected_at", nullable = false)
    private OffsetDateTime connectedAt = OffsetDateTime.now();

    protected PaymentAccount() {
    }

    public PaymentAccount(String mpUserId) {
        this.mpUserId = mpUserId;
    }

    public void authorize(String encryptedAccessToken, String encryptedRefreshToken, OffsetDateTime expiration) {
        accessToken = encryptedAccessToken;
        refreshToken = encryptedRefreshToken;
        expiresAt = expiration;
        revoked = false;
        renewalFailed = false;
    }

    public void revoke() {
        revoked = true;
    }

    public void failRenewal() {
        renewalFailed = true;
    }

    public boolean isUsable() {
        return !revoked && expiresAt.isAfter(OffsetDateTime.now());
    }

    /** Hay que avisarle al dueño que la vuelva a conectar. */
    public boolean needsReconnection() {
        return !isUsable() || renewalFailed
                || refreshToken == null && expiresAt.isBefore(OffsetDateTime.now().plusDays(30));
    }

    public Long getId() {
        return id;
    }

    public String getMpUserId() {
        return mpUserId;
    }

    public String getAccessToken() {
        return accessToken;
    }

    public String getRefreshToken() {
        return refreshToken;
    }

    public OffsetDateTime getExpiresAt() {
        return expiresAt;
    }
}
