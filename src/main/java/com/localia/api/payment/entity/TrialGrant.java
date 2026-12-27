package com.localia.api.payment.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.OffsetDateTime;

/** Prueba sin comisión. No se relaciona con el usuario ni con el local, para sobrevivir a una baja. */
@Entity
@Table(name = "trial_grant")
public class TrialGrant {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "started_at", nullable = false, updatable = false)
    private OffsetDateTime startedAt;

    @Column(name = "ends_at", nullable = false, updatable = false)
    private OffsetDateTime endsAt;

    protected TrialGrant() {
    }

    public TrialGrant(OffsetDateTime startedAt, OffsetDateTime endsAt) {
        this.startedAt = startedAt;
        this.endsAt = endsAt;
    }

    public OffsetDateTime getEndsAt() {
        return endsAt;
    }
}
