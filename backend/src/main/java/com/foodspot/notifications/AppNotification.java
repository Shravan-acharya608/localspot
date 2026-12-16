package com.foodspot.notifications;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "notifications")
public class AppNotification {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String recipientUid;

    private Long restaurantId;

    @Column(nullable = false)
    private String type;

    @Column(nullable = false)
    private String title;

    @Column(nullable = false, length = 600)
    private String message;

    @Column(name = "is_read", nullable = false)
    private boolean read = false;

    @Column(nullable = false)
    private Instant createdAt = Instant.now();

    protected AppNotification() {}

    public AppNotification(String recipientUid, Long restaurantId, String type, String title, String message) {
        this.recipientUid = recipientUid;
        this.restaurantId = restaurantId;
        this.type = type;
        this.title = title;
        this.message = message;
    }

    public Long getId() { return id; }
    public String getRecipientUid() { return recipientUid; }
    public Long getRestaurantId() { return restaurantId; }
    public String getType() { return type; }
    public String getTitle() { return title; }
    public String getMessage() { return message; }
    public boolean isRead() { return read; }
    public void setRead(boolean read) { this.read = read; }
    public Instant getCreatedAt() { return createdAt; }
}
