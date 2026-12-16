package com.foodspot.admin;

import com.foodspot.admin.FeedbackEntry.FeedbackType;
import jakarta.validation.constraints.*;

import java.time.Instant;

public final class AdminDtos {

    private AdminDtos() {}

    public record RejectVendorRequest(
            @NotBlank(message = "Rejection reason is required") String reason
    ) {}

    public record ToggleBooleanRequest(boolean active) {}

    public record UpdatePlatformConfigRequest(
            @DecimalMin("0.0") @DecimalMax("0.30") double gstRate,
            @Min(30) @Max(1440) int maxAdvanceOrderMinutes,
            boolean demoModeEnabled,
            @NotBlank String supportPhone
    ) {}

    public record CreateFeedbackRequest(
            @NotNull(message = "Restaurant ID is required") Long restaurantId,
            String orderNumber,
            @NotNull(message = "Type is required") FeedbackType type,
            @Min(1) @Max(5) int rating,
            @NotBlank(message = "Comment is required") @Size(max = 1000) String comment
    ) {}

    public record FeedbackDto(
            Long id,
            Long restaurantId,
            String restaurantName,
            String customerUid,
            String customerName,
            String orderNumber,
            FeedbackType type,
            int rating,
            String comment,
            String status,
            Instant createdAt
    ) {
        public static FeedbackDto from(FeedbackEntry f) {
            return new FeedbackDto(
                    f.getId(), f.getRestaurantId(), f.getRestaurantName(),
                    f.getCustomerUid(), f.getCustomerName(), f.getOrderNumber(),
                    f.getType(), f.getRating(), f.getComment(), f.getStatus(), f.getCreatedAt()
            );
        }
    }

    public record AdminOverviewDto(
            long pendingVendors,
            long approvedRestaurants,
            long totalRestaurants,
            long totalUsers,
            long totalOrders,
            double totalVerifiedRevenueInr,
            long openComplaints,
            long totalFeedbacks,
            boolean firebaseEnabled
    ) {}
}
