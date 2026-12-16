package com.foodspot.admin;

import com.foodspot.admin.AdminDtos.CreateFeedbackRequest;
import com.foodspot.admin.AdminDtos.FeedbackDto;
import com.foodspot.common.ApiResponse;
import com.foodspot.security.UserPrincipal;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
public class FeedbackController {

    private final AdminService adminService;

    public FeedbackController(AdminService adminService) {
        this.adminService = adminService;
    }

    @GetMapping("/api/public/restaurants/{restaurantId}/feedback")
    public ApiResponse<List<FeedbackDto>> publicFeedback(@PathVariable Long restaurantId) {
        return ApiResponse.ok("Restaurant ratings & feedback",
                adminService.listPublicFeedbackForRestaurant(restaurantId));
    }

    @PostMapping("/api/feedback")
    public ApiResponse<FeedbackDto> submit(
            @AuthenticationPrincipal UserPrincipal actor,
            @Valid @RequestBody CreateFeedbackRequest request) {
        return ApiResponse.ok("Thank you for your feedback", adminService.submitFeedback(request, actor));
    }
}
