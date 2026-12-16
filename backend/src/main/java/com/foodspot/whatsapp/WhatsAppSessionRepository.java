package com.foodspot.whatsapp;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface WhatsAppSessionRepository extends JpaRepository<WhatsAppSession, Long> {
    Optional<WhatsAppSession> findByRestaurantId(Long restaurantId);
}
