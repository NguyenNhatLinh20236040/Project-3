package com.restaurant.management.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.*;
import java.math.BigDecimal;

@Entity
@Table(name = "order_items")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class OrderItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "order_id", nullable = false)
    @JsonIgnore
    private Order order;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "menu_item_id", nullable = true)
    private MenuItem menuItem;

    @Column(name = "item_name_snapshot", length = 150)
    private String itemNameSnapshot;

    @Column(nullable = false)
    @Builder.Default
    private Integer quantity = 1;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal price;

    @Column(name = "unit_price", precision = 12, scale = 2)
    private BigDecimal unitPrice;

    @Column(length = 255)
    private String note;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @Builder.Default
    private ItemStatus status = ItemStatus.QUEUED;

    @PrePersist
    public void prePersist() {
        if (itemNameSnapshot == null && menuItem != null) {
            itemNameSnapshot = menuItem.getName();
        }
        if (unitPrice == null && menuItem != null) {
            unitPrice = menuItem.getPrice();
        } else if (unitPrice == null && price != null) {
            unitPrice = price;
        }
        if (price == null && unitPrice != null) {
            price = unitPrice;
        }
    }

    public BigDecimal getUnitPrice() {
        return unitPrice != null ? unitPrice : price;
    }

    public void setUnitPrice(BigDecimal unitPrice) {
        this.unitPrice = unitPrice;
        this.price = unitPrice;
    }

    public BigDecimal getSubtotal() {
        if (status == ItemStatus.CANCELLED) {
            return BigDecimal.ZERO;
        }
        BigDecimal effectivePrice = getUnitPrice();
        if (effectivePrice == null || quantity == null) {
            return BigDecimal.ZERO;
        }
        return effectivePrice.multiply(BigDecimal.valueOf(quantity));
    }

    public enum ItemStatus {
        QUEUED,
        COOKING,
        READY,
        SERVED,
        CANCELLED
    }
}
