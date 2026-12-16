package com.foodspot.chatbot;

import com.foodspot.orders.ServiceType;

import java.time.LocalTime;

public class ChatbotSession {

    public enum Stage {
        IDLE,
        AWAITING_QUANTITY,
        AWAITING_SERVING_TIME,
        AWAITING_SERVICE_TYPE,
        AWAITING_TABLE_NUMBER,
        AWAITING_CONFIRMATION,
        AWAITING_PAYMENT
    }

    private final String sessionKey;
    private final Long restaurantId;
    private Stage stage = Stage.IDLE;
    private Long selectedDishId;
    private String selectedDishName;
    private int quantity = 1;
    private LocalTime servingTime;
    private ServiceType serviceType = ServiceType.PICKUP;
    private String tableNumber;
    private String activeOrderNumber;
    private String pendingPaymentRef;
    private String pendingVerificationToken;

    public ChatbotSession(String sessionKey, Long restaurantId) {
        this.sessionKey = sessionKey;
        this.restaurantId = restaurantId;
    }

    public void resetDraft() {
        this.stage = Stage.IDLE;
        this.selectedDishId = null;
        this.selectedDishName = null;
        this.quantity = 1;
        this.servingTime = null;
        this.serviceType = ServiceType.PICKUP;
        this.tableNumber = null;
    }

    public String getSessionKey() { return sessionKey; }
    public Long getRestaurantId() { return restaurantId; }
    public Stage getStage() { return stage; }
    public void setStage(Stage stage) { this.stage = stage; }
    public Long getSelectedDishId() { return selectedDishId; }
    public void setSelectedDishId(Long selectedDishId) { this.selectedDishId = selectedDishId; }
    public String getSelectedDishName() { return selectedDishName; }
    public void setSelectedDishName(String selectedDishName) { this.selectedDishName = selectedDishName; }
    public int getQuantity() { return quantity; }
    public void setQuantity(int quantity) { this.quantity = quantity; }
    public LocalTime getServingTime() { return servingTime; }
    public void setServingTime(LocalTime servingTime) { this.servingTime = servingTime; }
    public ServiceType getServiceType() { return serviceType; }
    public void setServiceType(ServiceType serviceType) { this.serviceType = serviceType; }
    public String getTableNumber() { return tableNumber; }
    public void setTableNumber(String tableNumber) { this.tableNumber = tableNumber; }
    public String getActiveOrderNumber() { return activeOrderNumber; }
    public void setActiveOrderNumber(String activeOrderNumber) { this.activeOrderNumber = activeOrderNumber; }
    public String getPendingPaymentRef() { return pendingPaymentRef; }
    public void setPendingPaymentRef(String pendingPaymentRef) { this.pendingPaymentRef = pendingPaymentRef; }
    public String getPendingVerificationToken() { return pendingVerificationToken; }
    public void setPendingVerificationToken(String pendingVerificationToken) { this.pendingVerificationToken = pendingVerificationToken; }
}
