package com.foodspot.admin;

import com.foodspot.admin.AdminDtos.*;
import com.foodspot.common.AuditLog;
import com.foodspot.common.ApiResponse;
import com.foodspot.orders.OrderDtos.OrderDto;
import com.foodspot.payments.PaymentDtos.PaymentDto;
import com.foodspot.restaurants.RestaurantDtos.RestaurantOwnerDto;
import com.foodspot.security.UserPrincipal;
import com.foodspot.users.UserDtos.UserProfileDto;
import com.foodspot.vendors.VendorStatus;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/admin")
public class AdminController {

    private final AdminService adminService;

    public AdminController(AdminService adminService) {
        this.adminService = adminService;
    }

    @GetMapping("/overview")
    public ApiResponse<AdminOverviewDto> overview() {
        return ApiResponse.ok("Admin overview", adminService.getOverview());
    }

    @GetMapping("/restaurants")
    public ApiResponse<List<RestaurantOwnerDto>> restaurants(@RequestParam(required = false) VendorStatus status) {
        return ApiResponse.ok("Restaurants", adminService.listRestaurants(status));
    }

    @PostMapping("/restaurants/{id}/approve")
    public ApiResponse<RestaurantOwnerDto> approve(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal admin) {
        return ApiResponse.ok("Vendor approved", adminService.approveRestaurant(id, admin));
    }

    @PostMapping("/restaurants/{id}/reject")
    public ApiResponse<RestaurantOwnerDto> reject(
            @PathVariable Long id,
            @Valid @RequestBody RejectVendorRequest request,
            @AuthenticationPrincipal UserPrincipal admin) {
        return ApiResponse.ok("Vendor rejected", adminService.rejectRestaurant(id, request.reason(), admin));
    }

    @PatchMapping("/restaurants/{id}/active")
    public ApiResponse<RestaurantOwnerDto> toggleActive(
            @PathVariable Long id,
            @RequestBody ToggleBooleanRequest request,
            @AuthenticationPrincipal UserPrincipal admin) {
        return ApiResponse.ok("Restaurant status updated",
                adminService.toggleRestaurantSuspended(id, request.active(), admin));
    }

    @GetMapping("/users")
    public ApiResponse<List<UserProfileDto>> users() {
        return ApiResponse.ok("All accounts", adminService.listUsers());
    }

    @PatchMapping("/users/{uid}/active")
    public ApiResponse<UserProfileDto> toggleUser(
            @PathVariable String uid,
            @RequestBody ToggleBooleanRequest request,
            @AuthenticationPrincipal UserPrincipal admin) {
        return ApiResponse.ok("User status updated", adminService.toggleUserActive(uid, request.active(), admin));
    }

    @GetMapping("/orders")
    public ApiResponse<List<OrderDto>> orders() {
        return ApiResponse.ok("Platform orders", adminService.listAllOrders());
    }

    @GetMapping("/payments")
    public ApiResponse<List<PaymentDto>> payments() {
        return ApiResponse.ok("Platform payments", adminService.listAllPayments());
    }

    @GetMapping("/feedback")
    public ApiResponse<List<FeedbackDto>> feedback() {
        return ApiResponse.ok("Feedback & complaints", adminService.listAllFeedback());
    }

    @PatchMapping("/feedback/{id}/resolve")
    public ApiResponse<FeedbackDto> resolveFeedback(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal admin) {
        return ApiResponse.ok("Resolved", adminService.resolveFeedback(id, admin));
    }

    @GetMapping("/audit-logs")
    public ApiResponse<List<AuditLog>> auditLogs() {
        return ApiResponse.ok("Audit logs", adminService.listAuditLogs());
    }

    @GetMapping("/config")
    public ApiResponse<PlatformConfig> getConfig() {
        return ApiResponse.ok("Platform config", adminService.getConfig());
    }

    @PutMapping("/config")
    public ApiResponse<PlatformConfig> updateConfig(
            @Valid @RequestBody UpdatePlatformConfigRequest request,
            @AuthenticationPrincipal UserPrincipal admin) {
        return ApiResponse.ok("Platform configuration updated", adminService.updateConfig(request, admin));
    }
}
