package com.foodspot.orders;

public enum OrderMode {
    EN_ROUTE_PREORDER("En-Route Pre-Order"),
    TABLE_QR_DINE_IN("Table QR Dine-In"),
    WHATSAPP_BOT("WhatsApp Bot"),
    IN_APP_CHATBOT("Food Spot Chatbot");

    private final String label;

    OrderMode(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
