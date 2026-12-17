package com.foodspot.orders;

import com.foodspot.common.ApiException;
import com.foodspot.common.ApiResponse;
import com.foodspot.orders.OrderDtos.*;
import com.foodspot.security.UserPrincipal;
import com.foodspot.users.Role;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
public class OrderController {

    private final OrderService orderService;

    public OrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    private void assertCustomerOnly(UserPrincipal actor, String action) {
        if (actor == null || actor.getRole() != Role.CUSTOMER) {
            throw new ApiException(HttpStatus.FORBIDDEN,
                    "One account = one role: only Customer accounts can " + action + ".");
        }
    }

    @PostMapping("/api/orders/preorder")
    public ApiResponse<OrderDto> placePreOrder(
            @AuthenticationPrincipal UserPrincipal actor,
            @Valid @RequestBody PlaceOrderRequest request) {
        assertCustomerOnly(actor, "place advance orders");
        OrderDto dto = orderService.placeOrder(
                request, OrderMode.EN_ROUTE_PREORDER, actor.getUid(), actor.getFullName(), false);
        return ApiResponse.ok("Pre-order created", dto);
    }

    @PostMapping("/api/orders/table-qr")
    public ApiResponse<OrderDto> placeTableQrOrder(
            @AuthenticationPrincipal UserPrincipal actor,
            @Valid @RequestBody PlaceOrderRequest request) {
        if (actor != null && actor.getRole() != Role.CUSTOMER) {
            throw new ApiException(HttpStatus.FORBIDDEN,
                    "One account = one role: Owner, Kitchen Staff, and Admin accounts cannot place personal Table QR orders while signed in. Sign out for guest ordering or use a Customer account.");
        }
        String uid = actor != null ? actor.getUid() : "guest_" + UUID.randomUUID().toString().substring(0, 6);
        String name = actor != null ? actor.getFullName()
                : (request.guestName() != null && !request.guestName().isBlank()
                ? request.guestName().trim() : "Walk-In Guest (Table " + request.tableNumber() + ")");
        OrderDto dto = orderService.placeOrder(
                request, OrderMode.TABLE_QR_DINE_IN, uid, name, false);
        return ApiResponse.ok("Table QR order created", dto);
    }

    @GetMapping("/api/orders/my")
    public ApiResponse<List<OrderDto>> myOrders(@AuthenticationPrincipal UserPrincipal actor) {
        assertCustomerOnly(actor, "view personal customer orders");
        return ApiResponse.ok("Customer orders", orderService.getCustomerOrders(actor.getUid()));
    }

    @GetMapping("/api/orders/claimable")
    public ApiResponse<List<OrderDto>> claimableOrders(
            @RequestParam Long restaurantId,
            @AuthenticationPrincipal UserPrincipal actor) {
        assertCustomerOnly(actor, "claim customer pre-orders");
        return ApiResponse.ok("Claimable advance orders",
                orderService.getClaimableAdvanceOrders(actor.getUid(), restaurantId));
    }

    @PostMapping("/api/orders/{orderNumber}/link-table")
    public ApiResponse<OrderDto> linkTable(
            @PathVariable String orderNumber,
            @Valid @RequestBody LinkTableRequest request,
            @AuthenticationPrincipal UserPrincipal actor) {
        return ApiResponse.ok("Pre-order linked to Table " + request.tableNumber(),
                orderService.linkOrderToTable(orderNumber, request, actor));
    }

    @PostMapping("/api/orders/{orderNumber}/cancel")
    public ApiResponse<OrderDto> cancelOrder(
            @PathVariable String orderNumber,
            @RequestBody(required = false) CancelOrderRequest request,
            @AuthenticationPrincipal UserPrincipal actor) {
        String reason = request == null ? null : request.reason();
        return ApiResponse.ok("Order cancelled", orderService.cancelOrder(orderNumber, reason, actor));
    }

    @GetMapping("/api/orders/{orderNumber}/receipt")
    public ApiResponse<String> receipt(
            @PathVariable String orderNumber,
            @AuthenticationPrincipal UserPrincipal actor) {
        return ApiResponse.ok("Receipt", orderService.getFormattedReceipt(orderNumber, actor));
    }

    @GetMapping("/api/owner/restaurants/{restaurantId}/orders")
    public ApiResponse<List<OrderDto>> ownerOrders(
            @PathVariable Long restaurantId,
            @AuthenticationPrincipal UserPrincipal actor) {
        return ApiResponse.ok("Restaurant orders", orderService.getOrdersForOwnerRestaurant(restaurantId, actor));
    }

    @PatchMapping("/api/owner/orders/{orderNumber}/status")
    public ApiResponse<OrderDto> updateOrderStatus(
            @PathVariable String orderNumber,
            @Valid @RequestBody UpdateOrderStatusRequest request,
            @AuthenticationPrincipal UserPrincipal actor) {
        return ApiResponse.ok("Order status updated",
                orderService.updateOrderStatusByOwner(orderNumber, request.status(), actor));
    }

    @GetMapping("/api/owner/restaurants/{restaurantId}/reports")
    public ApiResponse<SalesReportDto> salesReport(
            @PathVariable Long restaurantId,
            @AuthenticationPrincipal UserPrincipal actor) {
        return ApiResponse.ok("Sales report", orderService.buildSalesReport(restaurantId, actor));
    }
}
