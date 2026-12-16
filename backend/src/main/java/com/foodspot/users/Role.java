package com.foodspot.users;

public enum Role {
    CUSTOMER("Customer"),
    OWNER("Restaurant Owner"),
    KITCHEN_STAFF("Kitchen Staff"),
    ADMIN("Platform Admin");

    private final String displayName;

    Role(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}
