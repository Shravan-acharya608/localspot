package com.foodspot.kitchen;

import java.time.Instant;
import java.time.LocalTime;
import java.util.List;

public final class KitchenDtos {

    private KitchenDtos() {}

    public record KitchenTaskDto(
            Long id,
            Long orderId,
            String orderNumber,
            Long restaurantId,
            String dishName,
            int quantity,
            int prepMinutes,
            LocalTime servingTime,
            LocalTime prepStartTime,
            String tableNumber,
            boolean paid,
            KitchenTaskStatus taskStatus,
            Instant notifiedAt
    ) {
        public static KitchenTaskDto from(KitchenScheduleTask t) {
            return new KitchenTaskDto(
                    t.getId(), t.getOrderId(), t.getOrderNumber(), t.getRestaurantId(),
                    t.getDishName(), t.getQuantity(), t.getPrepMinutes(),
                    t.getServingTime(), t.getPrepStartTime(), t.getTableNumber(),
                    t.isPaid(), t.getTaskStatus(), t.getNotifiedAt()
            );
        }
    }

    public record ConsolidatedBatchDto(
            String dishName,
            int totalQuantity,
            LocalTime earliestPrepStart,
            LocalTime earliestServingTime,
            boolean includesUnpaid,
            String voiceCommand
    ) {}

    public record KitchenDashboardDto(
            Long restaurantId,
            String restaurantName,
            LocalTime effectiveClock,
            List<ConsolidatedBatchDto> consolidatedBatches,
            List<KitchenTaskDto> dueAndPriorityTasks,
            List<KitchenTaskDto> upcomingTasks,
            List<KitchenTaskDto> missedTasks,
            List<String> recentAlerts
    ) {}

    public record UpdateTaskStatusRequest(
            KitchenTaskStatus status
    ) {}
}
