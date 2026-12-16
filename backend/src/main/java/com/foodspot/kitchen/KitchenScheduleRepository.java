package com.foodspot.kitchen;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface KitchenScheduleRepository extends JpaRepository<KitchenScheduleTask, Long> {
    List<KitchenScheduleTask> findByRestaurantIdOrderByPrepStartTimeAsc(Long restaurantId);
    List<KitchenScheduleTask> findByOrderId(Long orderId);
    List<KitchenScheduleTask> findByTaskStatusIn(List<KitchenTaskStatus> statuses);
}
