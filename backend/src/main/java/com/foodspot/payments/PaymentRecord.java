package com.foodspot.payments;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "payment_records")
public class PaymentRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String paymentRef;

    @Column(nullable = false, unique = true)
    private String idempotencyKey;

    @Column(nullable = false)
    private Long orderId;

    @Column(nullable = false)
    private String orderNumber;

    @Column(nullable = false)
    private Long restaurantId;

    @Column(nullable = false)
    private Long vendorId;

    @Column(nullable = false)
    private String customerUid;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private PaymentMethod method;

    @Column(nullable = false)
    private double amountInr;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private PaymentStatus status;

    @Column(nullable = false)
    private boolean demoMode = true;

    private String verificationToken;
    private String payerUpiIdMasked;
    private Instant verifiedAt;
    private String refundReason;

    @Column(nullable = false)
    private Instant createdAt = Instant.now();

    protected PaymentRecord() {}

    public PaymentRecord(
            String paymentRef,
            String idempotencyKey,
            Long orderId,
            String orderNumber,
            Long restaurantId,
            Long vendorId,
            String customerUid,
            PaymentMethod method,
            double amountInr,
            PaymentStatus status,
            String verificationToken) {
        this.paymentRef = paymentRef;
        this.idempotencyKey = idempotencyKey;
        this.orderId = orderId;
        this.orderNumber = orderNumber;
        this.restaurantId = restaurantId;
        this.vendorId = vendorId;
        this.customerUid = customerUid;
        this.method = method;
        this.amountInr = amountInr;
        this.status = status;
        this.verificationToken = verificationToken;
    }

    public Long getId() { return id; }
    public String getPaymentRef() { return paymentRef; }
    public String getIdempotencyKey() { return idempotencyKey; }
    public Long getOrderId() { return orderId; }
    public String getOrderNumber() { return orderNumber; }
    public Long getRestaurantId() { return restaurantId; }
    public Long getVendorId() { return vendorId; }
    public String getCustomerUid() { return customerUid; }
    public PaymentMethod getMethod() { return method; }
    public double getAmountInr() { return amountInr; }
    public PaymentStatus getStatus() { return status; }
    public void setStatus(PaymentStatus status) { this.status = status; }
    public boolean isDemoMode() { return demoMode; }
    public String getVerificationToken() { return verificationToken; }
    public String getPayerUpiIdMasked() { return payerUpiIdMasked; }
    public void setPayerUpiIdMasked(String payerUpiIdMasked) { this.payerUpiIdMasked = payerUpiIdMasked; }
    public Instant getVerifiedAt() { return verifiedAt; }
    public void setVerifiedAt(Instant verifiedAt) { this.verifiedAt = verifiedAt; }
    public String getRefundReason() { return refundReason; }
    public void setRefundReason(String refundReason) { this.refundReason = refundReason; }
    public Instant getCreatedAt() { return createdAt; }
}
