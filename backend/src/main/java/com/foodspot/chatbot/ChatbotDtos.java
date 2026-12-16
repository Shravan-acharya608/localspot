package com.foodspot.chatbot;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public final class ChatbotDtos {

    private ChatbotDtos() {}

    public record ChatMessageRequest(
            @NotNull(message = "Restaurant ID is required") Long restaurantId,
            String sessionId,
            @NotBlank(message = "Message cannot be empty") String message
    ) {}

    public record ChatMessageResponse(
            Long restaurantId,
            String restaurantName,
            String sessionId,
            String channel,
            String reply,
            String stage,
            String activeOrderNumber,
            String paymentStatus,
            boolean simulatedChannel
    ) {}
}
