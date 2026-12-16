package com.foodspot.admin;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "feedback_entries")
public class FeedbackEntry {

    public enum FeedbackType {
        FEEDBACK,
        COMPLAINT
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long restaurantId;

    @Column(nullable = false)
    private String restaurantName;

    @Column(nullable = false)
    private String customerUid;

    @Column(nullable = false)
    private String customerName;

    private String orderNumber;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private FeedbackType type = FeedbackType.FEEDBACK;

    @Column(nullable = false)
    private int rating;

    @Column(nullable = false, length = 1000)
    private String comment;

    @Column(nullable = false)
    private String status = "OPEN";

    @Column(nullable = false)
    private Instant createdAt = Instant.now();

    protected FeedbackEntry() {}

    public FeedbackEntry(
            Long restaurantId,
            String restaurantName,
            String customerUid,
            String customerName,
            String orderNumber,
            FeedbackType type,
            int rating,
            String comment) {
        this.restaurantId = restaurantId;
        this.restaurantName = restaurantName;
        this.customerUid = customerUid;
        this.customerName = customerName;
        this.orderNumber = orderNumber;
        this.type = type;
        this.rating = rating;
        this.comment = comment;
    }

    public Long getId() { return id; }
    public Long getRestaurantId() { return restaurantId; }
    public String getRestaurantName() { return restaurantName; }
    public String getCustomerUid() { return customerUid; }
    public String getCustomerName() { return customerName; }
    public String getOrderNumber() { return orderNumber; }
    public FeedbackType getType() { return type; }
    public int getRating() { return rating; }
    public String getComment() { return comment; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public Instant getCreatedAt() { return createdAt; }
}
