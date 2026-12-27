package com.localia.api.order.entity;

import com.localia.api.item.entity.Item;
import com.localia.api.item.entity.ItemOption;
import com.localia.api.item.entity.ItemOptionGroup;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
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
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "order_item")
public class OrderItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_id", nullable = false)
    private CustomerOrder order;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "item_id", nullable = false)
    private Item item;

    @Column(nullable = false, length = 150)
    private String name;

    /** Con la promoción y las opciones elegidas ya incluidas. */
    @Column(name = "unit_price", nullable = false, precision = 14, scale = 2)
    private BigDecimal unitPrice;

    @Column(nullable = false)
    private int quantity;

    @Column(length = 200)
    private String note;

    @OneToMany(mappedBy = "orderItem", cascade = CascadeType.PERSIST)
    @OrderBy("id ASC")
    @BatchSize(size = 100)
    private List<OrderItemOption> options = new ArrayList<>();

    protected OrderItem() {
    }

    public OrderItem(CustomerOrder order, Item item, BigDecimal unitPrice, int quantity, String note) {
        this.order = order;
        this.item = item;
        this.name = item.getName();
        this.unitPrice = unitPrice;
        this.quantity = quantity;
        this.note = note;
    }

    public void addOption(ItemOptionGroup group, ItemOption option) {
        options.add(new OrderItemOption(this, group.getName(), option.getName(), option.getAdditionalPrice()));
    }

    public BigDecimal getTotal() {
        return unitPrice.multiply(BigDecimal.valueOf(quantity));
    }

    public String getName() {
        return name;
    }

    public BigDecimal getUnitPrice() {
        return unitPrice;
    }

    public int getQuantity() {
        return quantity;
    }

    public String getNote() {
        return note;
    }

    public List<OrderItemOption> getOptions() {
        return options;
    }
}
