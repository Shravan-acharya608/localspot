package com.foodspot.notifications;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface NotificationRepository extends JpaRepository<AppNotification, Long> {
    List<AppNotification> findTop50ByRecipientUidOrderByCreatedAtDesc(String recipientUid);
    List<AppNotification> findTop50ByRestaurantIdOrderByCreatedAtDesc(Long restaurantId);
}
