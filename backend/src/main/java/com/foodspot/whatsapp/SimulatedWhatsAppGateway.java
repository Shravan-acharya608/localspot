package com.foodspot.whatsapp;

import com.foodspot.restaurants.Restaurant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * Local Simulated WhatsApp Gateway (Zero Node.js / Zero JavaScript / Zero fake real auth).
 */
@Component
public class SimulatedWhatsAppGateway implements WhatsAppGateway {

    private static final Logger log = LoggerFactory.getLogger(SimulatedWhatsAppGateway.class);

    @Override
    public String beginQrPairing(Restaurant restaurant, String maskedPhone) {
        String token = UUID.randomUUID().toString().substring(0, 12);
        return "foodspot-wa-sim://pair?vendor=" + restaurant.getRestaurantCode()
                + "&phone=" + maskedPhone + "&session=" + token + "&mode=SIMULATED_LOCAL";
    }

    @Override
    public void dispatchOutgoingReply(Restaurant restaurant, String customerRef, String messageText) {
        // Privacy rule: do not log personal customer message bodies in server logs
        log.info("[SIMULATED WHATSAPP OUTBOUND] restaurant={} sessionRef={} replyLength={}",
                restaurant.getRestaurantCode(), customerRef, messageText == null ? 0 : messageText.length());
    }

    @Override
    public boolean isSimulatedMode() {
        return true;
    }

    @Override
    public String getHonestTechnicalDisclosure() {
        return "SIMULATED CHAT MODE (PURE JAVA): Direct WhatsApp Web multi-device QR pairing is not natively supported "
                + "in standard pure Java libraries without Meta WhatsApp Business Cloud API or an external bridge. "
                + "Entering a phone number alone never grants real WhatsApp access. In production, swap WhatsAppGateway "
                + "with Meta Cloud API webhook/send adapters while keeping Food Spot's Java ChatbotEngine unchanged.";
    }
}
