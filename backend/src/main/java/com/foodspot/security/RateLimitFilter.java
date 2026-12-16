package com.foodspot.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Lightweight per-IP sliding-window rate limiter protecting auth, payment, and chatbot endpoints.
 */
@Component
public class RateLimitFilter extends OncePerRequestFilter {

    private static final int MAX_REQUESTS_PER_MINUTE = 180;
    private static final long WINDOW_MS = 60_000L;
    private final Map<String, Deque<Long>> requestTimestamps = new ConcurrentHashMap<>();

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        String path = request.getRequestURI();
        if (path.startsWith("/api/auth/") || path.startsWith("/api/payments/") || path.startsWith("/api/chatbot/")) {
            String clientKey = request.getRemoteAddr() + ":" + (path.startsWith("/api/auth/") ? "auth" : "api");
            long now = System.currentTimeMillis();
            Deque<Long> window = requestTimestamps.computeIfAbsent(clientKey, k -> new ArrayDeque<>());
            boolean exceeded;
            synchronized (window) {
                while (!window.isEmpty() && (now - window.peekFirst()) > WINDOW_MS) {
                    window.pollFirst();
                }
                if (window.size() >= MAX_REQUESTS_PER_MINUTE) {
                    exceeded = true;
                } else {
                    window.addLast(now);
                    exceeded = false;
                }
            }
            if (exceeded) {
                response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
                response.setContentType(MediaType.APPLICATION_JSON_VALUE);
                response.getWriter().write("{\"success\":false,\"message\":\"Rate limit exceeded. Please retry shortly.\"}");
                return;
            }
        }
        filterChain.doFilter(request, response);
    }
}
