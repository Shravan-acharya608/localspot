package com.foodspot.whatsapp;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "whatsapp_sessions")
public class WhatsAppSession {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private Long restaurantId;

    @Column(nullable = false)
    private Long vendorId;

    @Column(nullable = false)
    private String ownerUid;

    private String whatsappNumberMasked;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private WhatsAppSessionStatus status = WhatsAppSessionStatus.DISCONNECTED;

    @Column(nullable = false)
    private String connectionMode = "LOCAL_SIMULATED_MODE";

    @Column(nullable = false)
    private boolean consentAccepted = false;

    private Instant consentTimestamp;

    private String qrChallengePayload;

    @Column(length = 700)
    private String privacyNotice;

    @Column(nullable = false)
    private Instant updatedAt = Instant.now();

    protected WhatsAppSession() {}

    public WhatsAppSession(Long restaurantId, Long vendorId, String ownerUid) {
        this.restaurantId = restaurantId;
        this.vendorId = vendorId;
        this.ownerUid = ownerUid;
        this.privacyNotice = "Vendor consent required. Food Spot never collects WhatsApp passwords or OTPs and never stores unrelated personal chats.";
    }

    public Long getId() { return id; }
    public Long getRestaurantId() { return restaurantId; }
    public Long getVendorId() { return vendorId; }
    public String getOwnerUid() { return ownerUid; }
    public String getWhatsappNumberMasked() { return whatsappNumberMasked; }
    public void setWhatsappNumberMasked(String whatsappNumberMasked) { this.whatsappNumberMasked = whatsappNumberMasked; this.updatedAt = Instant.now(); }
    public WhatsAppSessionStatus getStatus() { return status; }
    public void setStatus(WhatsAppSessionStatus status) { this.status = status; this.updatedAt = Instant.now(); }
    public String getConnectionMode() { return connectionMode; }
    public void setConnectionMode(String connectionMode) { this.connectionMode = connectionMode; this.updatedAt = Instant.now(); }
    public boolean isConsentAccepted() { return consentAccepted; }
    public void setConsentAccepted(boolean consentAccepted) { this.consentAccepted = consentAccepted; this.updatedAt = Instant.now(); }
    public Instant getConsentTimestamp() { return consentTimestamp; }
    public void setConsentTimestamp(Instant consentTimestamp) { this.consentTimestamp = consentTimestamp; }
    public String getQrChallengePayload() { return qrChallengePayload; }
    public void setQrChallengePayload(String qrChallengePayload) { this.qrChallengePayload = qrChallengePayload; this.updatedAt = Instant.now(); }
    public String getPrivacyNotice() { return privacyNotice; }
    public Instant getUpdatedAt() { return updatedAt; }
}
