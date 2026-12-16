package com.foodspot.whatsapp;

import com.foodspot.restaurants.Restaurant;

/**
 * Modular Java WhatsApp Transport Interface.
 * Keeps Food Spot's own ChatbotEngine completely independent of transport details so
 * a real Meta WhatsApp Business Cloud API or Java-compatible bridge can be plugged in later.
 */
public interface WhatsAppGateway {

    String beginQrPairing(Restaurant restaurant, String maskedPhone);

    void dispatchOutgoingReply(Restaurant restaurant, String customerRef, String messageText);

    boolean isSimulatedMode();

    String getHonestTechnicalDisclosure();
}
