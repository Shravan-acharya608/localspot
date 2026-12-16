package com.foodspot.admin;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface FeedbackRepository extends JpaRepository<FeedbackEntry, Long> {
    List<FeedbackEntry> findByRestaurantIdAndTypeOrderByCreatedAtDesc(Long restaurantId, FeedbackEntry.FeedbackType type);
    List<FeedbackEntry> findAllByOrderByCreatedAtDesc();
}
