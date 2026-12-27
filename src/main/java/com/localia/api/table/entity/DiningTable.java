package com.localia.api.table.entity;

import com.localia.api.business.entity.Business;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.security.SecureRandom;
import java.time.OffsetDateTime;
import java.util.Base64;

@Entity
@Table(name = "dining_table")
public class DiningTable {

    private static final SecureRandom RANDOM = new SecureRandom();

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "business_id", nullable = false)
    private Business business;

    @Column(nullable = false, length = 60)
    private String name;

    @Column(nullable = false, unique = true, length = 20)
    private String code;

    @Column(nullable = false)
    private boolean active = true;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    protected DiningTable() {
    }

    public DiningTable(Business business, String name) {
        this.business = business;
        this.name = name;
        renewCode();
    }

    @PrePersist
    void prePersist() {
        createdAt = OffsetDateTime.now();
    }

    /** Cambia el código al azar: el QR anterior deja de funcionar. */
    public void renewCode() {
        byte[] bytes = new byte[12];
        RANDOM.nextBytes(bytes);
        code = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    public void rename(String name) {
        this.name = name;
    }

    public void deactivate() {
        active = false;
    }

    public Long getId() {
        return id;
    }

    public Business getBusiness() {
        return business;
    }

    public String getName() {
        return name;
    }

    public String getCode() {
        return code;
    }
}
