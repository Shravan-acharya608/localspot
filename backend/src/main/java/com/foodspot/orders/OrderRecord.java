package com.foodspot.orders;

import com.foodspot.payments.PaymentMethod;
import com.foodspot.payments.PaymentStatus;
import jakarta.persistence.*;

import java.time.Instant;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "orders")
public class OrderRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String orderNumber;

    @Column(nullable = false)
    private Long restaurantId;

    @Column(nullable = false)
    private Long vendorId;

    @Column(nullable = false)
    private String restaurantName;

    @Column(nullable = false)
    private String customerUid;

    @Column(nullable = false)
    private String customerName;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private OrderMode mode;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ServiceType serviceType;

    private String tableNumber;

    @Column(nullable = false)
    private LocalTime servingTime;

    @Column(nullable = false)
    private LocalTime prepStartTime;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private PaymentMethod paymentMethod;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private PaymentStatus paymentStatus;

    private String paymentRef;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private OrderStatus orderStatus;

    @Column(nullable = false)
    private double subtotalInr;

    @Column(nullable = false)
    private double taxInr;

    @Column(nullable = false)
    private double totalInr;

    @Column(length = 500)
    private String kitchenNote;

    private String cancellationReason;

    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL, fetch = FetchType.EAGER, orphanRemoval = true)
    private List<OrderLine> lines = new ArrayList<>();

    @Column(nullable = false)
    private Instant createdAt = Instant.now();

    @Column(nullable = false)
    private Instant updatedAt = Instant.now();

    protected OrderRecord() {}

    public OrderRecord(
            String orderNumber,
            Long restaurantId,
            Long vendorId,
            String restaurantName,
            String customerUid,
            String customerName,
            OrderMode mode,
            ServiceType serviceType,
            String tableNumber,
            LocalTime servingTime,
            LocalTime prepStartTime,
            PaymentMethod paymentMethod,
            PaymentStatus paymentStatus,
            OrderStatus orderStatus,
            double subtotalInr,
            double taxInr,
            double totalInr,
            String kitchenNote) {
        this.orderNumber = orderNumber;
        this.restaurantId = restaurantId;
        this.vendorId = vendorId;
        this.restaurantName = restaurantName;
        this.customerUid = customerUid;
        this.customerName = customerName;
        this.mode = mode;
        this.serviceType = serviceType;
        this.tableNumber = tableNumber;
        this.servingTime = servingTime;
        this.prepStartTime = prepStartTime;
        this.paymentMethod = paymentMethod;
        this.paymentStatus = paymentStatus;
        this.orderStatus = orderStatus;
        this.subtotalInr = subtotalInr;
        this.taxInr = taxInr;
        this.totalInr = totalInr;
        this.kitchenNote = kitchenNote;
    }

    public boolean isPaid() {
        return paymentStatus == PaymentStatus.VERIFIED_DEMO;
    }

    public Long getId() { return id; }
    public String getOrderNumber() { return orderNumber; }
    public Long getRestaurantId() { return restaurantId; }
    public Long getVendorId() { return vendorId; }
    public String getRestaurantName() { return restaurantName; }
    public String getCustomerUid() { return customerUid; }
    public String getCustomerName() { return customerName; }
    public OrderMode getMode() { return mode; }
    public ServiceType getServiceType() { return serviceType; }
    public void setServiceType(ServiceType serviceType) { this.serviceType = serviceType; this.updatedAt = Instant.now(); }
    public String getTableNumber() { return tableNumber; }
    public void setTableNumber(String tableNumber) { this.tableNumber = tableNumber; this.updatedAt = Instant.now(); }
    public LocalTime getServingTime() { return servingTime; }
    public LocalTime getPrepStartTime() { return prepStartTime; }
    public PaymentMethod getPaymentMethod() { return paymentMethod; }
    public void setPaymentMethod(PaymentMethod paymentMethod) { this.paymentMethod = paymentMethod; this.updatedAt = Instant.now(); }
    public PaymentStatus getPaymentStatus() { return paymentStatus; }
    public void setPaymentStatus(PaymentStatus paymentStatus) { this.paymentStatus = paymentStatus; this.updatedAt = Instant.now(); }
    public String getPaymentRef() { return paymentRef; }
    public void setPaymentRef(String paymentRef) { this.paymentRef = paymentRef; this.updatedAt = Instant.now(); }
    public OrderStatus getOrderStatus() { return orderStatus; }
    public void setOrderStatus(OrderStatus orderStatus) { this.orderStatus = orderStatus; this.updatedAt = Instant.now(); }
    public double getSubtotalInr() { return subtotalInr; }
    public double getTaxInr() { return taxInr; }
    public double getTotalInr() { return totalInr; }
    public String getKitchenNote() { return kitchenNote; }
    public String getCancellationReason() { return cancellationReason; }
    public void setCancellationReason(String cancellationReason) { this.cancellationReason = cancellationReason; this.updatedAt = Instant.now(); }
    public List<OrderLine> getLines() { return lines; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
