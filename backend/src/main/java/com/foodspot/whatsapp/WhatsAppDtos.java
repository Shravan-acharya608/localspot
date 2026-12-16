package com.foodspot.whatsapp;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.Instant;

public final class WhatsAppDtos {

    private WhatsAppDtos() {}

    public record StartWhatsAppQrRequest(
            @NotBlank(message = "WhatsApp phone number is required") String phoneNumber,
            boolean consentAccepted
    ) {}

    public record SimulateWhatsAppIncomingRequest(
            @NotNull(message = "Restaurant ID is required") Long restaurantId,
            String customerPhoneOrSession,
            @NotBlank(message = "Message text is required") String message
    ) {}

    public record WhatsAppSessionDto(
            Long restaurantId,
            String restaurantName,
            Long vendorId,
            String whatsappNumberMasked,
            WhatsAppSessionStatus status,
            String connectionMode,
            boolean simulatedMode,
            boolean consentAccepted,
            Instant consentTimestamp,
            String qrChallengePayload,
            String privacyNotice,
            String technicalDisclosure,
            Instant updatedAt
    ) {}
}
