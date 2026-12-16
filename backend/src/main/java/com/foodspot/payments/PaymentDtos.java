package com.foodspot.payments;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.Instant;

public final class PaymentDtos {

    private PaymentDtos() {}

    public record InitiatePaymentRequest(
            @NotBlank(message = "Order number is required") String orderNumber,
            @NotNull(message = "Payment method is required") PaymentMethod method,
            String idempotencyKey,
            String payerUpiId
    ) {}

    public record VerifyDemoPaymentRequest(
            @NotBlank(message = "Payment reference is required") String paymentRef,
            @NotBlank(message = "Verification token is required") String verificationToken
    ) {}

    public record DemoWebhookPayload(
            @NotBlank String paymentRef,
            @NotBlank String verificationToken,
            @NotBlank String gatewayStatus
    ) {}

    public record RefundRequest(
            String reason
    ) {}

    public record PaymentDto(
            Long id,
            String paymentRef,
            String orderNumber,
            Long restaurantId,
            Long vendorId,
            String customerUid,
            PaymentMethod method,
            double amountInr,
            PaymentStatus status,
            boolean demoMode,
            String payerUpiIdMasked,
            String upiDeepLink,
            String verificationToken,
            Instant verifiedAt,
            String refundReason,
            Instant createdAt
    ) {
        public static PaymentDto from(PaymentRecord p, String upiDeepLink, boolean includeToken) {
            return new PaymentDto(
                    p.getId(), p.getPaymentRef(), p.getOrderNumber(), p.getRestaurantId(),
                    p.getVendorId(), p.getCustomerUid(), p.getMethod(), p.getAmountInr(),
                    p.getStatus(), p.isDemoMode(), p.getPayerUpiIdMasked(), upiDeepLink,
                    includeToken ? p.getVerificationToken() : null,
                    p.getVerifiedAt(), p.getRefundReason(), p.getCreatedAt()
            );
        }
    }
}
