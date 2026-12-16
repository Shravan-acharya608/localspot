package com.foodspot.menu;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "menu_items")
public class MenuItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long restaurantId;

    @Column(nullable = false)
    private Long vendorId;

    @Column(nullable = false)
    private String category;

    @Column(nullable = false)
    private String name;

    @Column(length = 500)
    private String description;

    @Column(nullable = false)
    private double priceInr;

    @Column(nullable = false)
    private int prepMinutes;

    @Column(nullable = false)
    private boolean veg = true;

    @Column(nullable = false)
    private boolean available = true;

    @Column(nullable = false)
    private boolean todaySpecial = false;

    @Lob
    @Column(columnDefinition = "CLOB")
    private String imageBase64;

    private String mediaLabel;

    @Column(nullable = false)
    private Instant createdAt = Instant.now();

    @Column(nullable = false)
    private Instant updatedAt = Instant.now();

    protected MenuItem() {}

    public MenuItem(
            Long restaurantId,
            Long vendorId,
            String category,
            String name,
            String description,
            double priceInr,
            int prepMinutes,
            boolean veg,
            boolean todaySpecial,
            String mediaLabel) {
        this.restaurantId = restaurantId;
        this.vendorId = vendorId;
        this.category = category;
        this.name = name;
        this.description = description;
        this.priceInr = priceInr;
        this.prepMinutes = prepMinutes;
        this.veg = veg;
        this.todaySpecial = todaySpecial;
        this.mediaLabel = mediaLabel;
    }

    public Long getId() { return id; }
    public Long getRestaurantId() { return restaurantId; }
    public Long getVendorId() { return vendorId; }
    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; this.updatedAt = Instant.now(); }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; this.updatedAt = Instant.now(); }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; this.updatedAt = Instant.now(); }
    public double getPriceInr() { return priceInr; }
    public void setPriceInr(double priceInr) { this.priceInr = priceInr; this.updatedAt = Instant.now(); }
    public int getPrepMinutes() { return prepMinutes; }
    public void setPrepMinutes(int prepMinutes) { this.prepMinutes = prepMinutes; this.updatedAt = Instant.now(); }
    public boolean isVeg() { return veg; }
    public void setVeg(boolean veg) { this.veg = veg; this.updatedAt = Instant.now(); }
    public boolean isAvailable() { return available; }
    public void setAvailable(boolean available) { this.available = available; this.updatedAt = Instant.now(); }
    public boolean isTodaySpecial() { return todaySpecial; }
    public void setTodaySpecial(boolean todaySpecial) { this.todaySpecial = todaySpecial; this.updatedAt = Instant.now(); }
    public String getImageBase64() { return imageBase64; }
    public void setImageBase64(String imageBase64) { this.imageBase64 = imageBase64; this.updatedAt = Instant.now(); }
    public String getMediaLabel() { return mediaLabel; }
    public void setMediaLabel(String mediaLabel) { this.mediaLabel = mediaLabel; this.updatedAt = Instant.now(); }
}
