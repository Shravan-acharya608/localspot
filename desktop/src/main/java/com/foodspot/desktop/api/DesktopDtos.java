package com.foodspot.desktop.api;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.time.Instant;
import java.time.LocalTime;
import java.util.List;

public final class DesktopDtos {

    private DesktopDtos() {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record ApiEnvelope<T>(boolean success, String message, T data, Instant timestamp) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record UserProfileDto(
            Long id, String uid, String fullName, String email, String phone,
            String role, boolean active, Long assignedRestaurantId, Instant createdAt
    ) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record AuthResponse(String token, UserProfileDto user) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record DemoAccountDto(String label, String email, String demoPassword, String role, String notes) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record ForgotPasswordDemoResponse(String email, String demoResetCode, String notice) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record RestaurantPublicDto(
            Long id, String restaurantCode, Long vendorId, String name, String vendorType,
            String cuisines, String address, String phone, String operatingHours,
            String description, String logoBase64, String status, List<String> tables,
            String generalQrPayload, String universalTableQrPayload, String merchantUpiId,
            double averageRating, int feedbackCount
    ) {
        @Override
        public String toString() {
            return name + " (" + cuisines + ")";
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record RestaurantOwnerDto(
            Long id, String restaurantCode, Long vendorId, String ownerUid, String name,
            String vendorType, String cuisines, String address, String phone,
            String operatingHours, String description, String logoBase64,
            String status, String rejectionReason, List<String> tables,
            String generalQrPayload, String universalTableQrPayload,
            String merchantUpiId, String accountHolderName, String maskedBankAccount, String ifscCode
    ) {
        @Override
        public String toString() {
            return name + " [" + status + "]";
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record MenuItemDto(
            Long id, Long restaurantId, Long vendorId, String category, String name,
            String description, double priceInr, int prepMinutes, boolean veg,
            boolean available, boolean todaySpecial, String imageBase64, String mediaLabel
    ) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record QrInfoResponse(
            Long restaurantId, String restaurantCode, String restaurantName,
            String generalQrPayload, String universalTableQrPayload, int tableCount
    ) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record QrResolveResponse(String qrType, RestaurantPublicDto restaurant, String instructions) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record OrderLineDto(
            Long id, Long menuItemId, String dishName, int quantity,
            double unitPriceInr, int prepMinutes, double lineTotalInr
    ) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record OrderDto(
            Long id, String orderNumber, Long restaurantId, Long vendorId,
            String restaurantName, String customerUid, String customerName,
            String mode, String serviceType, String tableNumber,
            LocalTime servingTime, LocalTime prepStartTime,
            String paymentMethod, String paymentStatus, String paymentRef,
            String orderStatus, double subtotalInr, double taxInr, double totalInr,
            String kitchenNote, String cancellationReason, List<OrderLineDto> lines,
            Instant createdAt
    ) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record DishSalesRow(String dishName, int quantitySold, double revenueInr) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record SalesReportDto(
            Long restaurantId, String restaurantName, int totalOrders, int paidOrders,
            int unpaidPayOnArrivalOrders, int cancelledOrders,
            double totalPaidRevenueInr, double totalPendingArrivalInr, List<DishSalesRow> topDishes
    ) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record PaymentDto(
            Long id, String paymentRef, String orderNumber, Long restaurantId,
            Long vendorId, String customerUid, String method, double amountInr,
            String status, boolean demoMode, String payerUpiIdMasked,
            String upiDeepLink, String verificationToken, Instant verifiedAt,
            String refundReason, Instant createdAt
    ) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record ChatMessageResponse(
            Long restaurantId, String restaurantName, String sessionId,
            String channel, String reply, String stage,
            String activeOrderNumber, String paymentStatus, boolean simulatedChannel
    ) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record WhatsAppSessionDto(
            Long restaurantId, String restaurantName, Long vendorId,
            String whatsappNumberMasked, String status, String connectionMode,
            boolean simulatedMode, boolean consentAccepted, Instant consentTimestamp,
            String qrChallengePayload, String privacyNotice, String technicalDisclosure,
            Instant updatedAt
    ) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record KitchenTaskDto(
            Long id, Long orderId, String orderNumber, Long restaurantId,
            String dishName, int quantity, int prepMinutes,
            LocalTime servingTime, LocalTime prepStartTime,
            String tableNumber, boolean paid, String taskStatus, Instant notifiedAt
    ) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record ConsolidatedBatchDto(
            String dishName, int totalQuantity, LocalTime earliestPrepStart,
            LocalTime earliestServingTime, boolean includesUnpaid, String voiceCommand
    ) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record KitchenDashboardDto(
            Long restaurantId, String restaurantName, LocalTime effectiveClock,
            List<ConsolidatedBatchDto> consolidatedBatches,
            List<KitchenTaskDto> dueAndPriorityTasks,
            List<KitchenTaskDto> upcomingTasks,
            List<KitchenTaskDto> missedTasks,
            List<String> recentAlerts
    ) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record AppNotificationDto(
            Long id, String recipientUid, Long restaurantId, String type,
            String title, String message, boolean read, Instant createdAt
    ) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record FeedbackDto(
            Long id, Long restaurantId, String restaurantName, String customerUid,
            String customerName, String orderNumber, String type, int rating,
            String comment, String status, Instant createdAt
    ) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record AuditLogDto(
            Long id, String actorUid, String actorRole, String action,
            String targetType, String targetId, String details, Instant createdAt
    ) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record PlatformConfigDto(
            Long id, double gstRate, int maxAdvanceOrderMinutes,
            boolean demoModeEnabled, String supportPhone, Instant updatedAt
    ) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record AdminOverviewDto(
            long pendingVendors, long approvedRestaurants, long totalRestaurants,
            long totalUsers, long totalOrders, double totalVerifiedRevenueInr,
            long openComplaints, long totalFeedbacks, boolean firebaseEnabled
    ) {}
}
