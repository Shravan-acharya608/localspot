package com.foodspot.desktop.api;

import com.fasterxml.jackson.databind.JavaType;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.foodspot.desktop.api.DesktopDtos.*;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;

public class FoodSpotApiClient {

    public static class ApiClientException extends RuntimeException {
        public ApiClientException(String message) {
            super(message);
        }
    }

    private final String baseUrl;
    private final HttpClient http;
    private final ObjectMapper mapper;
    private volatile String jwtToken;
    private volatile UserProfileDto currentUser;

    public FoodSpotApiClient(String baseUrl) {
        this.baseUrl = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
        this.http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
        this.mapper = new ObjectMapper().registerModule(new JavaTimeModule());
    }

    public UserProfileDto getCurrentUser() { return currentUser; }
    public boolean isAuthenticated() { return jwtToken != null && currentUser != null; }

    public boolean isBackendHealthy() {
        try {
            HttpRequest req = HttpRequest.newBuilder(URI.create(baseUrl + "/actuator/health"))
                    .timeout(Duration.ofSeconds(2))
                    .GET().build();
            HttpResponse<String> res = http.send(req, HttpResponse.BodyHandlers.ofString());
            return res.statusCode() == 200;
        } catch (Exception ex) {
            return false;
        }
    }

    // ---- Auth & User ----
    public List<DemoAccountDto> getDemoAccounts() {
        return getList("/api/auth/demo-accounts", DemoAccountDto.class);
    }

    public AuthResponse login(String email, String password) {
        AuthResponse res = post("/api/auth/login", Map.of("email", email, "password", password), AuthResponse.class);
        this.jwtToken = res.token();
        this.currentUser = res.user();
        return res;
    }

    public AuthResponse register(String fullName, String email, String phone, String password, String role) {
        AuthResponse res = post("/api/auth/register",
                Map.of("fullName", fullName, "email", email, "phone", phone, "password", password, "role", role),
                AuthResponse.class);
        this.jwtToken = res.token();
        this.currentUser = res.user();
        return res;
    }

    public void logout() {
        try {
            if (jwtToken != null) post("/api/auth/logout", Map.of(), Object.class);
        } catch (Exception ignored) {}
        this.jwtToken = null;
        this.currentUser = null;
    }

    public ForgotPasswordDemoResponse forgotPassword(String email) {
        return post("/api/auth/forgot-password", Map.of("email", email), ForgotPasswordDemoResponse.class);
    }

    public void resetPassword(String email, String resetCode, String newPassword) {
        post("/api/auth/reset-password", Map.of("email", email, "resetCode", resetCode, "newPassword", newPassword), Object.class);
    }

    public UserProfileDto updateMyProfile(String fullName, String phone) {
        UserProfileDto updated = put("/api/users/me", Map.of("fullName", fullName, "phone", phone), UserProfileDto.class);
        this.currentUser = updated;
        return updated;
    }

    public void changeMyPassword(String currentPassword, String newPassword) {
        post("/api/users/me/change-password", Map.of("currentPassword", currentPassword, "newPassword", newPassword), Object.class);
    }

    // ---- Public & QR ----
    public List<RestaurantPublicDto> browseRestaurants(String query) {
        String suffix = (query == null || query.isBlank()) ? "" : "?q=" + enc(query);
        return getList("/api/public/restaurants" + suffix, RestaurantPublicDto.class);
    }

    public List<MenuItemDto> searchDishes(String query) {
        return getList("/api/public/dishes/search?q=" + enc(query), MenuItemDto.class);
    }

    public List<MenuItemDto> getPublicMenu(Long restaurantId) {
        return getList("/api/public/restaurants/" + restaurantId + "/menu", MenuItemDto.class);
    }

    public List<FeedbackDto> getPublicFeedback(Long restaurantId) {
        return getList("/api/public/restaurants/" + restaurantId + "/feedback", FeedbackDto.class);
    }

    public FeedbackDto submitFeedback(Long restaurantId, String orderNumber, String type, int rating, String comment) {
        Map<String, Object> body = new java.util.LinkedHashMap<>();
        body.put("restaurantId", restaurantId);
        if (orderNumber != null && !orderNumber.isBlank()) body.put("orderNumber", orderNumber);
        body.put("type", type);
        body.put("rating", rating);
        body.put("comment", comment);
        return post("/api/feedback", body, FeedbackDto.class);
    }

    public QrResolveResponse resolveQr(String payload) {
        return get("/api/qr/resolve?payload=" + enc(payload), QrResolveResponse.class);
    }

    public byte[] fetchBytes(String path) {
        try {
            HttpRequest.Builder b = HttpRequest.newBuilder(URI.create(baseUrl + path))
                    .timeout(Duration.ofSeconds(8))
                    .GET();
            if (jwtToken != null) b.header("Authorization", "Bearer " + jwtToken);
            HttpResponse<byte[]> res = http.send(b.build(), HttpResponse.BodyHandlers.ofByteArray());
            if (res.statusCode() >= 400) {
                throw new ApiClientException("Failed to fetch binary resource (HTTP " + res.statusCode() + ")");
            }
            return res.body();
        } catch (ApiClientException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new ApiClientException("Network error: " + ex.getMessage());
        }
    }

    // ---- Orders & Payments ----
    public OrderDto placeOrder(boolean tableQrMode, Map<String, Object> payload) {
        return post(tableQrMode ? "/api/orders/table-qr" : "/api/orders/preorder", payload, OrderDto.class);
    }

    public List<OrderDto> getMyOrders() {
        return getList("/api/orders/my", OrderDto.class);
    }

    public List<OrderDto> getClaimableOrders(Long restaurantId) {
        return getList("/api/orders/claimable?restaurantId=" + restaurantId, OrderDto.class);
    }

    public OrderDto linkOrderToTable(String orderNumber, Long restaurantId, String tableNumber) {
        return post("/api/orders/" + enc(orderNumber) + "/link-table",
                Map.of("restaurantId", restaurantId, "tableNumber", tableNumber), OrderDto.class);
    }

    public OrderDto cancelOrder(String orderNumber, String reason) {
        return post("/api/orders/" + enc(orderNumber) + "/cancel",
                Map.of("reason", reason == null ? "" : reason), OrderDto.class);
    }

    public String getReceipt(String orderNumber) {
        return get("/api/orders/" + enc(orderNumber) + "/receipt", String.class);
    }

    public PaymentDto initiatePayment(String orderNumber, String method, String idempotencyKey, String payerUpiId) {
        Map<String, Object> body = new java.util.LinkedHashMap<>();
        body.put("orderNumber", orderNumber);
        body.put("method", method);
        if (idempotencyKey != null) body.put("idempotencyKey", idempotencyKey);
        if (payerUpiId != null && !payerUpiId.isBlank()) body.put("payerUpiId", payerUpiId);
        return post("/api/payments/initiate", body, PaymentDto.class);
    }

    public PaymentDto verifyDemoPayment(String paymentRef, String verificationToken) {
        return post("/api/payments/verify-demo",
                Map.of("paymentRef", paymentRef, "verificationToken", verificationToken), PaymentDto.class);
    }

    public List<PaymentDto> getMyPayments() {
        return getList("/api/payments/my", PaymentDto.class);
    }

    // ---- Chatbot & WhatsApp ----
    public ChatMessageResponse sendChatbotMessage(Long restaurantId, String sessionId, String message) {
        return post("/api/chatbot/message",
                Map.of("restaurantId", restaurantId, "sessionId", sessionId, "message", message),
                ChatMessageResponse.class);
    }

    public WhatsAppSessionDto getWhatsAppSession(Long restaurantId) {
        return get("/api/owner/restaurants/" + restaurantId + "/whatsapp", WhatsAppSessionDto.class);
    }

    public WhatsAppSessionDto startWhatsAppQr(Long restaurantId, String phoneNumber, boolean consentAccepted) {
        return post("/api/owner/restaurants/" + restaurantId + "/whatsapp/start-qr",
                Map.of("phoneNumber", phoneNumber, "consentAccepted", consentAccepted),
                WhatsAppSessionDto.class);
    }

    public WhatsAppSessionDto confirmSimulatedWhatsApp(Long restaurantId) {
        return post("/api/owner/restaurants/" + restaurantId + "/whatsapp/confirm-simulated", Map.of(), WhatsAppSessionDto.class);
    }

    public WhatsAppSessionDto disconnectWhatsApp(Long restaurantId) {
        return post("/api/owner/restaurants/" + restaurantId + "/whatsapp/disconnect", Map.of(), WhatsAppSessionDto.class);
    }

    public ChatMessageResponse simulateIncomingWhatsApp(Long restaurantId, String customerPhoneOrSession, String message) {
        return post("/api/whatsapp/simulate/incoming",
                Map.of("restaurantId", restaurantId, "customerPhoneOrSession", customerPhoneOrSession, "message", message),
                ChatMessageResponse.class);
    }

    // ---- Owner ----
    public List<RestaurantOwnerDto> getOwnerRestaurants() {
        return getList("/api/owner/restaurants", RestaurantOwnerDto.class);
    }

    public RestaurantOwnerDto registerRestaurant(Map<String, Object> body) {
        return post("/api/owner/restaurants", body, RestaurantOwnerDto.class);
    }

    public RestaurantOwnerDto updateRestaurant(Long id, Map<String, Object> body) {
        return put("/api/owner/restaurants/" + id, body, RestaurantOwnerDto.class);
    }

    public RestaurantOwnerDto updatePayout(Long id, Map<String, Object> body) {
        return put("/api/owner/restaurants/" + id + "/payout", body, RestaurantOwnerDto.class);
    }

    public RestaurantOwnerDto addTable(Long id, String tableName) {
        return post("/api/owner/restaurants/" + id + "/tables", Map.of("tableName", tableName), RestaurantOwnerDto.class);
    }

    public List<String> lookupUpiHandles(String phone, String app) {
        return getList("/api/owner/upi-lookup?phone=" + enc(phone) + "&app=" + enc(app), String.class);
    }

    public List<MenuItemDto> getOwnerMenu(Long restaurantId) {
        return getList("/api/owner/restaurants/" + restaurantId + "/menu", MenuItemDto.class);
    }

    public MenuItemDto addDish(Long restaurantId, Map<String, Object> body) {
        return post("/api/owner/restaurants/" + restaurantId + "/menu", body, MenuItemDto.class);
    }

    public MenuItemDto updateDish(Long itemId, Map<String, Object> body) {
        return put("/api/owner/menu/" + itemId, body, MenuItemDto.class);
    }

    public MenuItemDto toggleDishAvailability(Long itemId) {
        return patch("/api/owner/menu/" + itemId + "/availability", Map.of(), MenuItemDto.class);
    }

    public void deleteDish(Long itemId) {
        delete("/api/owner/menu/" + itemId);
    }

    public List<OrderDto> getOwnerOrders(Long restaurantId) {
        return getList("/api/owner/restaurants/" + restaurantId + "/orders", OrderDto.class);
    }

    public OrderDto updateOrderStatus(String orderNumber, String status) {
        return patch("/api/owner/orders/" + enc(orderNumber) + "/status", Map.of("status", status), OrderDto.class);
    }

    public SalesReportDto getSalesReport(Long restaurantId) {
        return get("/api/owner/restaurants/" + restaurantId + "/reports", SalesReportDto.class);
    }

    public UserProfileDto createKitchenStaff(Long restaurantId, Map<String, Object> body) {
        return post("/api/owner/restaurants/" + restaurantId + "/kitchen-staff", body, UserProfileDto.class);
    }

    // ---- Kitchen & Notifications ----
    public KitchenDashboardDto getKitchenDashboard(Long restaurantId, int offsetMinutes) {
        return get("/api/kitchen/restaurants/" + restaurantId + "/dashboard?offsetMinutes=" + offsetMinutes, KitchenDashboardDto.class);
    }

    public KitchenTaskDto updateKitchenTaskStatus(Long taskId, String status) {
        return patch("/api/kitchen/tasks/" + taskId + "/status", Map.of("status", status), KitchenTaskDto.class);
    }

    public List<AppNotificationDto> getMyNotifications() {
        return getList("/api/notifications", AppNotificationDto.class);
    }

    public void markNotificationRead(Long id) {
        post("/api/notifications/" + id + "/read", Map.of(), Object.class);
    }

    // ---- Admin ----
    public AdminOverviewDto getAdminOverview() { return get("/api/admin/overview", AdminOverviewDto.class); }
    public List<RestaurantOwnerDto> getAdminRestaurants(String status) {
        String s = (status == null || status.isBlank()) ? "" : "?status=" + enc(status);
        return getList("/api/admin/restaurants" + s, RestaurantOwnerDto.class);
    }
    public RestaurantOwnerDto approveRestaurant(Long id) { return post("/api/admin/restaurants/" + id + "/approve", Map.of(), RestaurantOwnerDto.class); }
    public RestaurantOwnerDto rejectRestaurant(Long id, String reason) { return post("/api/admin/restaurants/" + id + "/reject", Map.of("reason", reason), RestaurantOwnerDto.class); }
    public RestaurantOwnerDto toggleRestaurantActive(Long id, boolean active) { return patch("/api/admin/restaurants/" + id + "/active", Map.of("active", active), RestaurantOwnerDto.class); }
    public List<UserProfileDto> getAdminUsers() { return getList("/api/admin/users", UserProfileDto.class); }
    public UserProfileDto toggleUserActive(String uid, boolean active) { return patch("/api/admin/users/" + enc(uid) + "/active", Map.of("active", active), UserProfileDto.class); }
    public List<OrderDto> getAdminOrders() { return getList("/api/admin/orders", OrderDto.class); }
    public List<PaymentDto> getAdminPayments() { return getList("/api/admin/payments", PaymentDto.class); }
    public List<FeedbackDto> getAdminFeedback() { return getList("/api/admin/feedback", FeedbackDto.class); }
    public FeedbackDto resolveFeedback(Long id) { return patch("/api/admin/feedback/" + id + "/resolve", Map.of(), FeedbackDto.class); }
    public List<AuditLogDto> getAdminAuditLogs() { return getList("/api/admin/audit-logs", AuditLogDto.class); }
    public PlatformConfigDto getAdminConfig() { return get("/api/admin/config", PlatformConfigDto.class); }
    public PlatformConfigDto updateAdminConfig(Map<String, Object> body) { return put("/api/admin/config", body, PlatformConfigDto.class); }

    // ---- Internal HTTP helpers ----
    private <T> T get(String path, Class<T> clazz) {
        return send("GET", path, null, mapper.getTypeFactory().constructType(clazz));
    }

    private <T> List<T> getList(String path, Class<T> elemClass) {
        JavaType listType = mapper.getTypeFactory().constructCollectionType(List.class, elemClass);
        return send("GET", path, null, listType);
    }

    private <T> T post(String path, Object body, Class<T> clazz) {
        return send("POST", path, body, mapper.getTypeFactory().constructType(clazz));
    }

    private <T> T put(String path, Object body, Class<T> clazz) {
        return send("PUT", path, body, mapper.getTypeFactory().constructType(clazz));
    }

    private <T> T patch(String path, Object body, Class<T> clazz) {
        return send("PATCH", path, body, mapper.getTypeFactory().constructType(clazz));
    }

    private void delete(String path) {
        send("DELETE", path, null, mapper.getTypeFactory().constructType(Object.class));
    }

    private <T> T send(String method, String path, Object bodyObj, JavaType dataType) {
        try {
            HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(baseUrl + path))
                    .timeout(Duration.ofSeconds(10))
                    .header("Accept", "application/json");
            if (jwtToken != null && !jwtToken.isBlank()) {
                builder.header("Authorization", "Bearer " + jwtToken);
            }
            if (bodyObj != null) {
                String json = mapper.writeValueAsString(bodyObj);
                builder.header("Content-Type", "application/json");
                builder.method(method, HttpRequest.BodyPublishers.ofString(json));
            } else if ("POST".equals(method) || "PUT".equals(method) || "PATCH".equals(method)) {
                builder.header("Content-Type", "application/json");
                builder.method(method, HttpRequest.BodyPublishers.ofString("{}"));
            } else {
                builder.method(method, HttpRequest.BodyPublishers.noBody());
            }

            HttpResponse<String> res = http.send(builder.build(), HttpResponse.BodyHandlers.ofString());
            JavaType envType = mapper.getTypeFactory().constructParametricType(ApiEnvelope.class, dataType);
            ApiEnvelope<T> env = mapper.readValue(res.body(), envType);
            if (res.statusCode() >= 400 || env == null || !env.success()) {
                String msg = env != null && env.message() != null ? env.message() : "HTTP " + res.statusCode();
                throw new ApiClientException(msg);
            }
            return env.data();
        } catch (ApiClientException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new ApiClientException("Cannot reach Food Spot backend (" + baseUrl + "): " + ex.getMessage());
        }
    }

    private static String enc(String val) {
        return URLEncoder.encode(val == null ? "" : val, StandardCharsets.UTF_8);
    }
}
