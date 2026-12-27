package com.localia.api.order.entity;

import com.localia.api.business.entity.Business;
import com.localia.api.table.entity.DiningTable;
import jakarta.persistence.CascadeType;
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
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import org.hibernate.annotations.BatchSize;

import java.math.BigDecimal;
import java.security.SecureRandom;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "customer_order")
public class CustomerOrder {

    private static final SecureRandom RANDOM = new SecureRandom();

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Al azar: quien tiene el enlace puede ver el pedido, y no se puede adivinar el de otro. */
    @Column(nullable = false, unique = true, length = 20, updatable = false)
    private String code;

    /** Lo genera el navegador: repetir el mismo envío no duplica el pedido. */
    @Column(name = "request_id", nullable = false, unique = true, updatable = false)
    private UUID requestId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "business_id", nullable = false)
    private Business business;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "table_id", nullable = false)
    private DiningTable table;

    @Column(name = "table_name", nullable = false, length = 60)
    private String tableName;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private OrderStatus status = OrderStatus.PENDING_PAYMENT;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal total = BigDecimal.ZERO;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt = OffsetDateTime.now();

    /** Hasta cuándo se puede pagar. */
    @Column(name = "expires_at", nullable = false)
    private OffsetDateTime expiresAt = createdAt.plusMinutes(30);

    @OneToMany(mappedBy = "order", cascade = CascadeType.PERSIST)
    @OrderBy("id ASC")
    @BatchSize(size = 100)
    private List<OrderItem> items = new ArrayList<>();

    protected CustomerOrder() {
    }

    public CustomerOrder(DiningTable table, UUID requestId) {
        this.table = table;
        this.tableName = table.getName();
        this.business = table.getBusiness();
        this.requestId = requestId;

        byte[] bytes = new byte[12];
        RANDOM.nextBytes(bytes);
        this.code = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    public void addItem(OrderItem item) {
        items.add(item);
        total = total.add(item.getTotal());
    }

    public void changeStatus(OrderStatus newStatus) {
        status = newStatus;
    }

    public OffsetDateTime getExpiresAt() {
        return expiresAt;
    }

    public Long getId() {
        return id;
    }

    public String getCode() {
        return code;
    }

    public Business getBusiness() {
        return business;
    }

    public DiningTable getTable() {
        return table;
    }

    public String getTableName() {
        return tableName;
    }

    public OrderStatus getStatus() {
        return status;
    }

    public BigDecimal getTotal() {
        return total;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }

    public List<OrderItem> getItems() {
        return items;
    }
}
