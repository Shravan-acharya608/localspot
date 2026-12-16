package com.foodspot.restaurants;

import com.foodspot.vendors.VendorStatus;
import jakarta.persistence.*;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;

@Entity
@Table(name = "restaurants")
public class Restaurant {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String restaurantCode;

    @Column(nullable = false)
    private Long vendorId;

    @Column(nullable = false)
    private String ownerUid;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false)
    private String vendorType;

    @Column(nullable = false)
    private String cuisines;

    @Column(nullable = false)
    private String address;

    @Column(nullable = false)
    private String phone;

    @Column(nullable = false)
    private String operatingHours;

    @Column(length = 800)
    private String description;

    @Lob
    @Column(columnDefinition = "CLOB")
    private String logoBase64;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private VendorStatus status = VendorStatus.PENDING;

    private String rejectionReason;

    @Column(nullable = false, length = 500)
    private String tablesCsv = "1,2,3,4";

    @Column(nullable = false)
    private String generalQrPayload;

    @Column(nullable = false)
    private String universalTableQrPayload;

    @Column(nullable = false)
    private Instant createdAt = Instant.now();

    @Column(nullable = false)
    private Instant updatedAt = Instant.now();

    protected Restaurant() {}

    public Restaurant(
            String restaurantCode,
            Long vendorId,
            String ownerUid,
            String name,
            String vendorType,
            String cuisines,
            String address,
            String phone,
            String operatingHours,
            String description,
            VendorStatus status) {
        this.restaurantCode = restaurantCode;
        this.vendorId = vendorId;
        this.ownerUid = ownerUid;
        this.name = name;
        this.vendorType = vendorType;
        this.cuisines = cuisines;
        this.address = address;
        this.phone = phone;
        this.operatingHours = operatingHours;
        this.description = description;
        this.status = status;
        this.generalQrPayload = "foodspot://restaurant/" + restaurantCode;
        this.universalTableQrPayload = "foodspot://table/" + restaurantCode;
    }

    public List<String> getTablesList() {
        if (tablesCsv == null || tablesCsv.isBlank()) return List.of();
        return Arrays.stream(tablesCsv.split(","))
                .map(s -> s.trim())
                .filter(s -> !s.isEmpty())
                .toList();
    }

    public Long getId() { return id; }
    public String getRestaurantCode() { return restaurantCode; }
    public Long getVendorId() { return vendorId; }
    public String getOwnerUid() { return ownerUid; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; this.updatedAt = Instant.now(); }
    public String getVendorType() { return vendorType; }
    public void setVendorType(String vendorType) { this.vendorType = vendorType; this.updatedAt = Instant.now(); }
    public String getCuisines() { return cuisines; }
    public void setCuisines(String cuisines) { this.cuisines = cuisines; this.updatedAt = Instant.now(); }
    public String getAddress() { return address; }
    public void setAddress(String address) { this.address = address; this.updatedAt = Instant.now(); }
    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; this.updatedAt = Instant.now(); }
    public String getOperatingHours() { return operatingHours; }
    public void setOperatingHours(String operatingHours) { this.operatingHours = operatingHours; this.updatedAt = Instant.now(); }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; this.updatedAt = Instant.now(); }
    public String getLogoBase64() { return logoBase64; }
    public void setLogoBase64(String logoBase64) { this.logoBase64 = logoBase64; this.updatedAt = Instant.now(); }
    public VendorStatus getStatus() { return status; }
    public void setStatus(VendorStatus status) { this.status = status; this.updatedAt = Instant.now(); }
    public String getRejectionReason() { return rejectionReason; }
    public void setRejectionReason(String rejectionReason) { this.rejectionReason = rejectionReason; this.updatedAt = Instant.now(); }
    public String getTablesCsv() { return tablesCsv; }
    public void setTablesCsv(String tablesCsv) { this.tablesCsv = tablesCsv; this.updatedAt = Instant.now(); }
    public String getGeneralQrPayload() { return generalQrPayload; }
    public String getUniversalTableQrPayload() { return universalTableQrPayload; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
