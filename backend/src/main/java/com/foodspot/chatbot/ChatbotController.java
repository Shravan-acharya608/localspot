package com.foodspot.chatbot;

import com.foodspot.chatbot.ChatbotDtos.ChatMessageRequest;
import com.foodspot.chatbot.ChatbotDtos.ChatMessageResponse;
import com.foodspot.common.ApiResponse;
import com.foodspot.security.UserPrincipal;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/chatbot")
public class ChatbotController {

    private final ChatbotEngine chatbotEngine;

    public ChatbotController(ChatbotEngine chatbotEngine) {
        this.chatbotEngine = chatbotEngine;
    }

    @PostMapping("/message")
    public ApiResponse<ChatMessageResponse> message(
            @AuthenticationPrincipal UserPrincipal actor,
            @Valid @RequestBody ChatMessageRequest request) {
        String uid = actor != null ? actor.getUid() : "chat_guest";
        String name = actor != null ? actor.getFullName() : "Food Spot Guest";
        String sid = request.sessionId() != null && !request.sessionId().isBlank()
                ? request.sessionId() : uid;

        ChatMessageResponse res = chatbotEngine.processMessage(
                request.restaurantId(), sid, request.message(), "IN_APP", uid, name, false);
        return ApiResponse.ok("Chatbot reply", res);
    }
}
