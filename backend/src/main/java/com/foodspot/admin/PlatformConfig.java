package com.foodspot.admin;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "platform_config")
public class PlatformConfig {

    @Id
    private Long id = 1L;

    @Column(nullable = false)
    private double gstRate = 0.05;

    @Column(nullable = false)
    private int maxAdvanceOrderMinutes = 480;

    @Column(nullable = false)
    private boolean demoModeEnabled = true;

    @Column(nullable = false)
    private String supportPhone = "+91 80000 12345";

    @Column(nullable = false)
    private Instant updatedAt = Instant.now();

    public PlatformConfig() {}

    public Long getId() { return id; }
    public double getGstRate() { return gstRate; }
    public void setGstRate(double gstRate) { this.gstRate = gstRate; this.updatedAt = Instant.now(); }
    public int getMaxAdvanceOrderMinutes() { return maxAdvanceOrderMinutes; }
    public void setMaxAdvanceOrderMinutes(int maxAdvanceOrderMinutes) { this.maxAdvanceOrderMinutes = maxAdvanceOrderMinutes; this.updatedAt = Instant.now(); }
    public boolean isDemoModeEnabled() { return demoModeEnabled; }
    public void setDemoModeEnabled(boolean demoModeEnabled) { this.demoModeEnabled = demoModeEnabled; this.updatedAt = Instant.now(); }
    public String getSupportPhone() { return supportPhone; }
    public void setSupportPhone(String supportPhone) { this.supportPhone = supportPhone; this.updatedAt = Instant.now(); }
    public Instant getUpdatedAt() { return updatedAt; }
}
