package com.foodspot.vendors;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "vendors")
public class VendorProfile {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String vendorCode;

    @Column(nullable = false)
    private Long ownerUserId;

    @Column(nullable = false)
    private String ownerUid;

    @Column(nullable = false)
    private String businessName;

    @Column(nullable = false)
    private String phone;

    private String merchantUpiId;
    private String accountHolderName;
    private String maskedBankAccount;
    private String ifscCode;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private VendorStatus status = VendorStatus.PENDING;

    private String rejectionReason;

    @Column(nullable = false)
    private Instant createdAt = Instant.now();

    @Column(nullable = false)
    private Instant updatedAt = Instant.now();

    protected VendorProfile() {}

    public VendorProfile(String vendorCode, Long ownerUserId, String ownerUid, String businessName, String phone) {
        this.vendorCode = vendorCode;
        this.ownerUserId = ownerUserId;
        this.ownerUid = ownerUid;
        this.businessName = businessName;
        this.phone = phone;
    }

    public Long getId() { return id; }
    public String getVendorCode() { return vendorCode; }
    public Long getOwnerUserId() { return ownerUserId; }
    public String getOwnerUid() { return ownerUid; }
    public String getBusinessName() { return businessName; }
    public void setBusinessName(String businessName) { this.businessName = businessName; this.updatedAt = Instant.now(); }
    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; this.updatedAt = Instant.now(); }
    public String getMerchantUpiId() { return merchantUpiId; }
    public void setMerchantUpiId(String merchantUpiId) { this.merchantUpiId = merchantUpiId; this.updatedAt = Instant.now(); }
    public String getAccountHolderName() { return accountHolderName; }
    public void setAccountHolderName(String accountHolderName) { this.accountHolderName = accountHolderName; this.updatedAt = Instant.now(); }
    public String getMaskedBankAccount() { return maskedBankAccount; }
    public void setMaskedBankAccount(String maskedBankAccount) { this.maskedBankAccount = maskedBankAccount; this.updatedAt = Instant.now(); }
    public String getIfscCode() { return ifscCode; }
    public void setIfscCode(String ifscCode) { this.ifscCode = ifscCode; this.updatedAt = Instant.now(); }
    public VendorStatus getStatus() { return status; }
    public void setStatus(VendorStatus status) { this.status = status; this.updatedAt = Instant.now(); }
    public String getRejectionReason() { return rejectionReason; }
    public void setRejectionReason(String rejectionReason) { this.rejectionReason = rejectionReason; this.updatedAt = Instant.now(); }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
