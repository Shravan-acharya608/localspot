package com.foodspot.orders;

import com.foodspot.payments.PaymentMethod;
import com.foodspot.payments.PaymentStatus;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

import java.time.Instant;
import java.time.LocalTime;
import java.util.List;

public final class OrderDtos {

    private OrderDtos() {}

    public record OrderItemRequest(
            @NotNull(message = "Menu item ID is required") Long menuItemId,
            @Min(value = 1, message = "Quantity must be at least 1")
            @Max(value = 50, message = "Quantity must be at most 50") int quantity
    ) {}

    public record PlaceOrderRequest(
            @NotNull(message = "Restaurant ID is required") Long restaurantId,
            @NotEmpty(message = "Cart cannot be empty") List<@Valid OrderItemRequest> items,
            ServiceType serviceType,
            String tableNumber,
            String servingTimeIso,
            Integer arrivalMinutesFromNow,
            @NotNull(message = "Payment method is required") PaymentMethod paymentMethod,
            String kitchenNote,
            String guestName
    ) {}

    public record LinkTableRequest(
            @NotNull(message = "Restaurant ID is required") Long restaurantId,
            @NotBlank(message = "Table number is required") String tableNumber
    ) {}

    public record CancelOrderRequest(
            String reason
    ) {}

    public record UpdateOrderStatusRequest(
            @NotNull(message = "New order status is required") OrderStatus status
    ) {}

    public record OrderLineDto(
            Long id,
            Long menuItemId,
            String dishName,
            int quantity,
            double unitPriceInr,
            int prepMinutes,
            double lineTotalInr
    ) {
        public static OrderLineDto from(OrderLine l) {
            return new OrderLineDto(
                    l.getId(), l.getMenuItemId(), l.getDishName(),
                    l.getQuantity(), l.getUnitPriceInr(), l.getPrepMinutes(), l.getLineTotalInr()
            );
        }
    }

    public record OrderDto(
            Long id,
            String orderNumber,
            Long restaurantId,
            Long vendorId,
            String restaurantName,
            String customerUid,
            String customerName,
            OrderMode mode,
            ServiceType serviceType,
            String tableNumber,
            LocalTime servingTime,
            LocalTime prepStartTime,
            PaymentMethod paymentMethod,
            PaymentStatus paymentStatus,
            String paymentRef,
            OrderStatus orderStatus,
            double subtotalInr,
            double taxInr,
            double totalInr,
            String kitchenNote,
            String cancellationReason,
            List<OrderLineDto> lines,
            Instant createdAt
    ) {
        public static OrderDto from(OrderRecord o) {
            return new OrderDto(
                    o.getId(), o.getOrderNumber(), o.getRestaurantId(), o.getVendorId(),
                    o.getRestaurantName(), o.getCustomerUid(), o.getCustomerName(),
                    o.getMode(), o.getServiceType(), o.getTableNumber(),
                    o.getServingTime(), o.getPrepStartTime(), o.getPaymentMethod(),
                    o.getPaymentStatus(), o.getPaymentRef(), o.getOrderStatus(),
                    o.getSubtotalInr(), o.getTaxInr(), o.getTotalInr(),
                    o.getKitchenNote(), o.getCancellationReason(),
                    o.getLines().stream().map(OrderLineDto::from).toList(),
                    o.getCreatedAt()
            );
        }
    }

    public record DishSalesRow(String dishName, int quantitySold, double revenueInr) {}

    public record SalesReportDto(
            Long restaurantId,
            String restaurantName,
            int totalOrders,
            int paidOrders,
            int unpaidPayOnArrivalOrders,
            int cancelledOrders,
            double totalPaidRevenueInr,
            double totalPendingArrivalInr,
            List<DishSalesRow> topDishes
    ) {}
}
