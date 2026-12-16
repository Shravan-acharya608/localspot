package com.foodspot.desktop.ui;

import com.foodspot.desktop.api.DesktopDtos.RestaurantPublicDto;

public interface Navigator {
    void onAuthenticated();
    void onLogout();
    void openGuestTableQrScanner();
    void openRestaurantInCustomerMode(RestaurantPublicDto restaurant, boolean tableQrMode);
    void openChatbotForRestaurant(RestaurantPublicDto restaurant);
    void setFooterStatus(String text);
    void refreshNotificationsBadge();
}
