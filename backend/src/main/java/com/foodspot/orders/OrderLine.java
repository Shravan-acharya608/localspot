package com.foodspot.orders;

import jakarta.persistence.*;

@Entity
@Table(name = "order_lines")
public class OrderLine {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "order_id", nullable = false)
    private OrderRecord order;

    @Column(nullable = false)
    private Long menuItemId;

    @Column(nullable = false)
    private String dishName;

    @Column(nullable = false)
    private int quantity;

    @Column(nullable = false)
    private double unitPriceInr;

    @Column(nullable = false)
    private int prepMinutes;

    @Column(nullable = false)
    private double lineTotalInr;

    protected OrderLine() {}

    public OrderLine(OrderRecord order, Long menuItemId, String dishName, int quantity, double unitPriceInr, int prepMinutes) {
        this.order = order;
        this.menuItemId = menuItemId;
        this.dishName = dishName;
        this.quantity = quantity;
        this.unitPriceInr = unitPriceInr;
        this.prepMinutes = prepMinutes;
        this.lineTotalInr = Math.round(unitPriceInr * quantity * 100.0) / 100.0;
    }

    public Long getId() { return id; }
    public Long getMenuItemId() { return menuItemId; }
    public String getDishName() { return dishName; }
    public int getQuantity() { return quantity; }
    public double getUnitPriceInr() { return unitPriceInr; }
    public int getPrepMinutes() { return prepMinutes; }
    public double getLineTotalInr() { return lineTotalInr; }
}
