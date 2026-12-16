package com.foodspot.kitchen;

import com.foodspot.common.ApiException;
import com.foodspot.kitchen.KitchenDtos.*;
import com.foodspot.notifications.NotificationService;
import com.foodspot.orders.OrderLine;
import com.foodspot.orders.OrderRecord;
import com.foodspot.orders.OrderStatus;
import com.foodspot.restaurants.Restaurant;
import com.foodspot.restaurants.RestaurantService;
import com.foodspot.security.UserPrincipal;
import com.foodspot.users.Role;
import com.foodspot.users.UserAccount;
import com.foodspot.users.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

@Service
public class KitchenScheduleService {

    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("hh:mm a");

    private final KitchenScheduleRepository scheduleRepository;
    private final RestaurantService restaurantService;
    private final NotificationService notificationService;
    private final UserRepository userRepository;

    public KitchenScheduleService(
            KitchenScheduleRepository scheduleRepository,
            RestaurantService restaurantService,
            NotificationService notificationService,
            UserRepository userRepository) {
        this.scheduleRepository = scheduleRepository;
        this.restaurantService = restaurantService;
        this.notificationService = notificationService;
        this.userRepository = userRepository;
    }

    public void assertKitchenAccess(Restaurant restaurant, UserPrincipal actor) {
        if (actor.getRole() == Role.ADMIN)
            return;
        if (actor.getRole() == Role.OWNER && restaurant.getOwnerUid().equals(actor.getUid()))
            return;
        if (actor.getRole() == Role.KITCHEN_STAFF
                && actor.getAssignedRestaurantId() != null
                && actor.getAssignedRestaurantId().equals(restaurant.getId())) {
            return;
        }
        throw new ApiException(HttpStatus.FORBIDDEN,
                "Access denied: you are not assigned to kitchen operations for " + restaurant.getName());
    }

    @Transactional
    public void scheduleForOrder(OrderRecord order) {
        List<KitchenScheduleTask> existing = scheduleRepository.findByOrderId(order.getId());
        if (!existing.isEmpty()) {
            for (KitchenScheduleTask t : existing) {
                t.setPaid(order.isPaid());
                t.setTableNumber(order.getTableNumber());
            }
            scheduleRepository.saveAll(existing);
            return;
        }

        LocalTime now = LocalTime.now();
        for (OrderLine line : order.getLines()) {
            LocalTime prepStart = order.getServingTime().minusMinutes(line.getPrepMinutes());
            KitchenScheduleTask task = new KitchenScheduleTask(
                    order.getId(),
                    order.getOrderNumber(),
                    order.getRestaurantId(),
                    order.getVendorId(),
                    line.getDishName(),
                    line.getQuantity(),
                    line.getPrepMinutes(),
                    order.getServingTime(),
                    prepStart,
                    order.getTableNumber(),
                    order.isPaid());
            if (order.getOrderStatus() == OrderStatus.PREPARING || !prepStart.isAfter(now)) {
                task.setTaskStatus(KitchenTaskStatus.DUE_NOW);
                task.setNotifiedAt(Instant.now());
            } else {
                task.setTaskStatus(KitchenTaskStatus.UPCOMING);
            }
            scheduleRepository.save(task);
        }
    }

    @Transactional
    public void updateTableNumber(Long orderId, String tableNumber) {
        List<KitchenScheduleTask> tasks = scheduleRepository.findByOrderId(orderId);
        for (KitchenScheduleTask t : tasks) {
            t.setTableNumber(tableNumber);
        }
        scheduleRepository.saveAll(tasks);
    }

    @Transactional
    public void cancelTasksForOrder(Long orderId) {
        List<KitchenScheduleTask> tasks = scheduleRepository.findByOrderId(orderId);
        for (KitchenScheduleTask t : tasks) {
            t.setTaskStatus(KitchenTaskStatus.CANCELLED);
        }
        scheduleRepository.saveAll(tasks);
    }

    @Scheduled(fixedDelay = 15000)
    @Transactional
    public void processDuePreparationAlerts() {
        LocalTime now = LocalTime.now();
        List<KitchenScheduleTask> active = scheduleRepository.findByTaskStatusIn(
                List.of(KitchenTaskStatus.UPCOMING, KitchenTaskStatus.DUE_NOW));

        for (KitchenScheduleTask task : active) {
            if (task.getTaskStatus() == KitchenTaskStatus.UPCOMING && !task.getPrepStartTime().isAfter(now)) {
                task.setTaskStatus(KitchenTaskStatus.DUE_NOW);
                task.setNotifiedAt(Instant.now());
                scheduleRepository.save(task);
                dispatchKitchenAlert(task, "Start Cooking Now");
            } else if (task.getTaskStatus() == KitchenTaskStatus.DUE_NOW
                    && now.isAfter(task.getPrepStartTime().plusMinutes(6))) {
                task.setTaskStatus(KitchenTaskStatus.MISSED);
                scheduleRepository.save(task);
                dispatchKitchenAlert(task, "Prep Window Overdue");
            }
        }
    }

    private void dispatchKitchenAlert(KitchenScheduleTask task, String prefix) {
        Restaurant r = restaurantService.getRequiredRestaurant(task.getRestaurantId());
        String msg = prefix + ": " + task.getQuantity() + "x " + task.getDishName()
                + " for " + task.getOrderNumber()
                + (task.getTableNumber() != null ? " (Table " + task.getTableNumber() + ")"
                        : " (Serving " + task.getServingTime().format(TIME_FMT) + ")")
                + (task.isPaid() ? " [PAID]" : " [UNPAID - PAY ON ARRIVAL]");

        notificationService.send(r.getOwnerUid(), r.getId(), "KITCHEN_PREP_ALERT", prefix, msg);
        for (UserAccount staff : userRepository.findByAssignedRestaurantId(r.getId())) {
            notificationService.send(staff.getUid(), r.getId(), "KITCHEN_PREP_ALERT", prefix, msg);
        }
    }

    public KitchenDashboardDto getDashboard(Long restaurantId, int simulateOffsetMinutes, UserPrincipal actor) {
        Restaurant r = restaurantService.getRequiredRestaurant(restaurantId);
        assertKitchenAccess(r, actor);

        LocalTime effectiveNow = LocalTime.now().plusMinutes(Math.max(0, Math.min(180, simulateOffsetMinutes)));
        List<KitchenScheduleTask> all = scheduleRepository.findByRestaurantIdOrderByPrepStartTimeAsc(restaurantId);

        List<KitchenTaskDto> dueAndPriority = new ArrayList<>();
        List<KitchenTaskDto> upcoming = new ArrayList<>();
        List<KitchenTaskDto> missed = new ArrayList<>();
        Map<String, List<KitchenScheduleTask>> batchMap = new LinkedHashMap<>();

        for (KitchenScheduleTask t : all) {
            if (t.getTaskStatus() == KitchenTaskStatus.CANCELLED || t.getTaskStatus() == KitchenTaskStatus.COMPLETED) {
                continue;
            }
            boolean isDueWindow = !t.getPrepStartTime().isAfter(effectiveNow.plusMinutes(25));
            boolean isOverdue = effectiveNow.isAfter(t.getPrepStartTime().plusMinutes(6))
                    && t.getTaskStatus() != KitchenTaskStatus.IN_PROGRESS;

            if (t.getTaskStatus() == KitchenTaskStatus.MISSED || isOverdue) {
                missed.add(KitchenTaskDto.from(t));
            } else if (t.getTaskStatus() == KitchenTaskStatus.DUE_NOW
                    || t.getTaskStatus() == KitchenTaskStatus.IN_PROGRESS
                    || !t.getPrepStartTime().isAfter(effectiveNow)) {
                dueAndPriority.add(KitchenTaskDto.from(t));
            } else {
                upcoming.add(KitchenTaskDto.from(t));
            }

            if (isDueWindow) {
                batchMap.computeIfAbsent(t.getDishName(), k -> new ArrayList<>()).add(t);
            }
        }

        List<ConsolidatedBatchDto> batches = new ArrayList<>();
        for (Map.Entry<String, List<KitchenScheduleTask>> entry : batchMap.entrySet()) {
            List<KitchenScheduleTask> group = entry.getValue();
            int totalQty = 0;
            boolean anyUnpaid = false;
            LocalTime earliestPrep = group.get(0).getPrepStartTime();
            LocalTime earliestServing = group.get(0).getServingTime();
            StringBuilder details = new StringBuilder();

            for (int i = 0; i < group.size(); i++) {
                KitchenScheduleTask t = group.get(i);
                totalQty += t.getQuantity();
                if (!t.isPaid()) anyUnpaid = true;
                if (t.getPrepStartTime().isBefore(earliestPrep)) earliestPrep = t.getPrepStartTime();
                if (t.getServingTime().isBefore(earliestServing)) earliestServing = t.getServingTime();

                if (i > 0) details.append(", ");
                details.append(t.getQuantity()).append(t.getQuantity() == 1 ? " portion" : " portions");
                if (t.getTableNumber() != null && !t.getTableNumber().isBlank()) {
                    details.append(" for Table ").append(t.getTableNumber());
                } else {
                    details.append(" ready by ").append(t.getServingTime().format(TIME_FMT));
                }
                if (!t.isPaid()) {
                    details.append(" [NOT PAID - Pay on Arrival]");
                }
            }

            String cmd = "Prepare " + totalQty + (totalQty == 1 ? " portion of " : " portions of ")
                    + entry.getKey() + ". " + details + ". Earliest prep start: " + earliestPrep.format(TIME_FMT) + ".";
            batches.add(new ConsolidatedBatchDto(
                    entry.getKey(), totalQty, earliestPrep, earliestServing, anyUnpaid, cmd));
        }

        List<String> recentAlerts = notificationService.getForRestaurant(restaurantId).stream()
                .map(n -> n.getMessage())
                .limit(12)
                .toList();

        return new KitchenDashboardDto(
                r.getId(), r.getName(), effectiveNow, batches, dueAndPriority, upcoming, missed, recentAlerts);
    }

    @Transactional
    public KitchenTaskDto updateTaskStatus(Long taskId, KitchenTaskStatus status, UserPrincipal actor) {
        KitchenScheduleTask task = scheduleRepository.findById(taskId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Kitchen task not found."));
        Restaurant r = restaurantService.getRequiredRestaurant(task.getRestaurantId());
        assertKitchenAccess(r, actor);
        task.setTaskStatus(status);
        scheduleRepository.save(task);
        return KitchenTaskDto.from(task);
    }
}
