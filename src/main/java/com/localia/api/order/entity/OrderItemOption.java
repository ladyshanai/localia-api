package com.localia.api.order.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.math.BigDecimal;

@Entity
@Table(name = "order_item_option")
public class OrderItemOption {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_item_id", nullable = false)
    private OrderItem orderItem;

    @Column(name = "group_name", nullable = false, length = 100)
    private String groupName;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(name = "additional_price", nullable = false, precision = 14, scale = 2)
    private BigDecimal additionalPrice;

    protected OrderItemOption() {
    }

    OrderItemOption(OrderItem orderItem, String groupName, String name, BigDecimal additionalPrice) {
        this.orderItem = orderItem;
        this.groupName = groupName;
        this.name = name;
        this.additionalPrice = additionalPrice;
    }

    public String getName() {
        return name;
    }
}
