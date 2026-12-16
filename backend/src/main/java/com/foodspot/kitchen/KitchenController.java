package com.foodspot.kitchen;

import com.foodspot.common.ApiResponse;
import com.foodspot.kitchen.KitchenDtos.KitchenDashboardDto;
import com.foodspot.kitchen.KitchenDtos.KitchenTaskDto;
import com.foodspot.kitchen.KitchenDtos.UpdateTaskStatusRequest;
import com.foodspot.security.UserPrincipal;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/kitchen")
public class KitchenController {

    private final KitchenScheduleService scheduleService;

    public KitchenController(KitchenScheduleService scheduleService) {
        this.scheduleService = scheduleService;
    }

    @GetMapping("/restaurants/{restaurantId}/dashboard")
    public ApiResponse<KitchenDashboardDto> dashboard(
            @PathVariable Long restaurantId,
            @RequestParam(defaultValue = "0") int offsetMinutes,
            @AuthenticationPrincipal UserPrincipal actor) {
        return ApiResponse.ok("Kitchen dashboard loaded",
                scheduleService.getDashboard(restaurantId, offsetMinutes, actor));
    }

    @PatchMapping("/tasks/{taskId}/status")
    public ApiResponse<KitchenTaskDto> updateTaskStatus(
            @PathVariable Long taskId,
            @RequestBody UpdateTaskStatusRequest request,
            @AuthenticationPrincipal UserPrincipal actor) {
        return ApiResponse.ok("Task updated",
                scheduleService.updateTaskStatus(taskId, request.status(), actor));
    }
}
