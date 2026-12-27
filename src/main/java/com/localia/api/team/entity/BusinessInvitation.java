package com.localia.api.team.entity;

import com.localia.api.business.entity.Business;
import jakarta.persistence.*;

import java.time.OffsetDateTime;

/**
 * Invitación pendiente para alguien que todavía no tiene cuenta.
 * Se borra cuando la persona entra con ese email o cuando el dueño la cancela.
 */
@Entity
@Table(
        name = "business_invitation",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_business_invitation",
                        columnNames = {"business_id", "email"}
                )
        }
)
public class BusinessInvitation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "business_id", nullable = false)
    private Business business;

    /** Siempre en minúsculas, igual que el email del usuario. */
    @Column(nullable = false, length = 320)
    private String email;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private BusinessRole role;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    protected BusinessInvitation() {
    }

    public BusinessInvitation(Business business, String email, BusinessRole role) {
        this.business = business;
        this.email = email;
        this.role = role;
    }

    @PrePersist
    public void prePersist() {
        createdAt = OffsetDateTime.now();
    }

    public Long getId() {
        return id;
    }

    public Business getBusiness() {
        return business;
    }

    public String getEmail() {
        return email;
    }

    public BusinessRole getRole() {
        return role;
    }
}
