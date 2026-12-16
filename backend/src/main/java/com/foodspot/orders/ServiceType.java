package com.foodspot.orders;

public enum ServiceType {
    PICKUP("Counter Pickup"),
    TABLE_SERVICE("Table Service");

    private final String label;

    ServiceType(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
