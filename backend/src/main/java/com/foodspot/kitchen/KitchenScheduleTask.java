package com.foodspot.kitchen;

import jakarta.persistence.*;
import java.time.Instant;
import java.time.LocalTime;

@Entity
@Table(name = "kitchen_schedule_tasks")
public class KitchenScheduleTask {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long orderId;

    @Column(nullable = false)
    private String orderNumber;

    @Column(nullable = false)
    private Long restaurantId;

    @Column(nullable = false)
    private Long vendorId;

    @Column(nullable = false)
    private String dishName;

    @Column(nullable = false)
    private int quantity;

    @Column(nullable = false)
    private int prepMinutes;

    @Column(nullable = false)
    private LocalTime servingTime;

    @Column(nullable = false)
    private LocalTime prepStartTime;

    private String tableNumber;

    @Column(nullable = false)
    private boolean paid;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private KitchenTaskStatus taskStatus = KitchenTaskStatus.UPCOMING;

    private Instant notifiedAt;

    @Column(nullable = false)
    private Instant createdAt = Instant.now();

    protected KitchenScheduleTask() {}

    public KitchenScheduleTask(
            Long orderId,
            String orderNumber,
            Long restaurantId,
            Long vendorId,
            String dishName,
            int quantity,
            int prepMinutes,
            LocalTime servingTime,
            LocalTime prepStartTime,
            String tableNumber,
            boolean paid) {
        this.orderId = orderId;
        this.orderNumber = orderNumber;
        this.restaurantId = restaurantId;
        this.vendorId = vendorId;
        this.dishName = dishName;
        this.quantity = quantity;
        this.prepMinutes = prepMinutes;
        this.servingTime = servingTime;
        this.prepStartTime = prepStartTime;
        this.tableNumber = tableNumber;
        this.paid = paid;
    }

    public Long getId() { return id; }
    public Long getOrderId() { return orderId; }
    public String getOrderNumber() { return orderNumber; }
    public Long getRestaurantId() { return restaurantId; }
    public Long getVendorId() { return vendorId; }
    public String getDishName() { return dishName; }
    public int getQuantity() { return quantity; }
    public int getPrepMinutes() { return prepMinutes; }
    public LocalTime getServingTime() { return servingTime; }
    public LocalTime getPrepStartTime() { return prepStartTime; }
    public String getTableNumber() { return tableNumber; }
    public void setTableNumber(String tableNumber) { this.tableNumber = tableNumber; }
    public boolean isPaid() { return paid; }
    public void setPaid(boolean paid) { this.paid = paid; }
    public KitchenTaskStatus getTaskStatus() { return taskStatus; }
    public void setTaskStatus(KitchenTaskStatus taskStatus) { this.taskStatus = taskStatus; }
    public Instant getNotifiedAt() { return notifiedAt; }
    public void setNotifiedAt(Instant notifiedAt) { this.notifiedAt = notifiedAt; }
    public Instant getCreatedAt() { return createdAt; }
}
