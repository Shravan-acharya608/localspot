package com.foodspot.notifications;

import com.foodspot.common.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class NotificationService {

    private final NotificationRepository repository;

    public NotificationService(NotificationRepository repository) {
        this.repository = repository;
    }

    @Transactional
    public AppNotification send(String recipientUid, Long restaurantId, String type, String title, String message) {
        String safeUid = (recipientUid == null || recipientUid.isBlank()) ? "guest" : recipientUid;
        return repository.save(new AppNotification(safeUid, restaurantId, type, title, message));
    }

    public List<AppNotification> getForUser(String uid) {
        return repository.findTop50ByRecipientUidOrderByCreatedAtDesc(uid);
    }

    public List<AppNotification> getForRestaurant(Long restaurantId) {
        return repository.findTop50ByRestaurantIdOrderByCreatedAtDesc(restaurantId);
    }

    @Transactional
    public AppNotification markRead(Long id, String actorUid) {
        AppNotification n = repository.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Notification not found."));
        if (!n.getRecipientUid().equals(actorUid)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Cannot modify another user's notification.");
        }
        n.setRead(true);
        return repository.save(n);
    }
}
