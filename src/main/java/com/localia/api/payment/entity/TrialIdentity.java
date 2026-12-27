package com.localia.api.payment.entity;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/** Huella irreversible de una cuenta de Google o de Mercado Pago que ya usó una prueba. */
@Entity
@Table(name = "trial_identity")
public class TrialIdentity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false, cascade = CascadeType.PERSIST)
    @JoinColumn(name = "trial_grant_id", nullable = false, updatable = false)
    private TrialGrant grant;

    @Column(nullable = false, unique = true, length = 64, updatable = false)
    private String fingerprint;

    protected TrialIdentity() {
    }

    public TrialIdentity(TrialGrant grant, String fingerprint) {
        this.grant = grant;
        this.fingerprint = fingerprint;
    }

    public TrialGrant getGrant() {
        return grant;
    }

    public String getFingerprint() {
        return fingerprint;
    }
}
