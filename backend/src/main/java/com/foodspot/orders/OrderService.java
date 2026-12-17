package com.foodspot.orders;

import com.foodspot.admin.PlatformConfigRepository;
import com.foodspot.common.ApiException;
import com.foodspot.common.AuditService;
import com.foodspot.common.InputSanitizer;
import com.foodspot.kitchen.KitchenScheduleService;
import com.foodspot.menu.MenuItem;
import com.foodspot.menu.MenuItemRepository;
import com.foodspot.notifications.NotificationService;
import com.foodspot.orders.OrderDtos.*;
import com.foodspot.payments.PaymentMethod;
import com.foodspot.payments.PaymentService;
import com.foodspot.payments.PaymentStatus;
import com.foodspot.restaurants.Restaurant;
import com.foodspot.restaurants.RestaurantService;
import com.foodspot.security.UserPrincipal;
import com.foodspot.users.Role;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

@Service
public class OrderService {

    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("hh:mm a");

    private final OrderRepository orderRepository;
    private final MenuItemRepository menuItemRepository;
    private final RestaurantService restaurantService;
    private final KitchenScheduleService kitchenScheduleService;
    private final PaymentService paymentService;
    private final NotificationService notificationService;
    private final AuditService auditService;
    private final PlatformConfigRepository configRepository;

    public OrderService(
            OrderRepository orderRepository,
            MenuItemRepository menuItemRepository,
            RestaurantService restaurantService,
            KitchenScheduleService kitchenScheduleService,
            PaymentService paymentService,
            NotificationService notificationService,
            AuditService auditService,
            PlatformConfigRepository configRepository) {
        this.orderRepository = orderRepository;
        this.menuItemRepository = menuItemRepository;
        this.restaurantService = restaurantService;
        this.kitchenScheduleService = kitchenScheduleService;
        this.paymentService = paymentService;
        this.notificationService = notificationService;
        this.auditService = auditService;
        this.configRepository = configRepository;
    }

    @Transactional
    public OrderDto placeOrder(
            PlaceOrderRequest req,
            OrderMode mode,
            String customerUid,
            String customerName,
            boolean bypassOnlinePaymentForSeed) {

        Restaurant restaurant = restaurantService.getRequiredApprovedRestaurant(req.restaurantId());
        double gstRate = configRepository.findById(1L).map(cfg -> cfg.getGstRate()).orElse(0.05);

        List<MenuItem> resolvedItems = new ArrayList<>();
        Map<Long, Integer> qtyMap = new LinkedHashMap<>();
        double subtotal = 0.0;
        int maxPrep = 0;

        for (OrderItemRequest itemReq : req.items()) {
            MenuItem item = menuItemRepository.findById(itemReq.menuItemId())
                    .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Menu item not found: " + itemReq.menuItemId()));
            if (!item.getRestaurantId().equals(restaurant.getId())) {
                throw new ApiException(HttpStatus.BAD_REQUEST,
                        "Vendor isolation violation: dish '" + item.getName() + "' does not belong to " + restaurant.getName());
            }
            if (!item.isAvailable()) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "Dish '" + item.getName() + "' is currently out of stock.");
            }
            qtyMap.merge(item.getId(), itemReq.quantity(), (a, b) -> Integer.sum(a, b));
            if (resolvedItems.stream().noneMatch(m -> m.getId().equals(item.getId()))) {
                resolvedItems.add(item);
            }
            subtotal += item.getPriceInr() * itemReq.quantity();
            if (item.getPrepMinutes() > maxPrep) {
                maxPrep = item.getPrepMinutes();
            }
        }

        double cleanSub = Math.round(subtotal * 100.0) / 100.0;
        double tax = Math.round(cleanSub * gstRate * 100.0) / 100.0;
        double total = Math.round((cleanSub + tax) * 100.0) / 100.0;

        ServiceType serviceType = req.serviceType() != null
                ? req.serviceType()
                : (mode == OrderMode.TABLE_QR_DINE_IN ? ServiceType.TABLE_SERVICE : ServiceType.PICKUP);

        String tableNumber = null;
        if (serviceType == ServiceType.TABLE_SERVICE || mode == OrderMode.TABLE_QR_DINE_IN) {
            if (req.tableNumber() == null || req.tableNumber().isBlank()) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "Please select a Table Number for table service.");
            }
            tableNumber = InputSanitizer.cleanText(req.tableNumber());
            serviceType = ServiceType.TABLE_SERVICE;
        }

        LocalTime servingTime = resolveServingTime(req.servingTimeIso(), req.arrivalMinutesFromNow(), mode, maxPrep);
        LocalTime prepStart = servingTime.minusMinutes(maxPrep);

        PaymentMethod payMethod = req.paymentMethod();
        PaymentStatus payStatus;
        OrderStatus orderStatus;

        if (bypassOnlinePaymentForSeed && payMethod.isOnlineMethod()) {
            payStatus = PaymentStatus.VERIFIED_DEMO;
            orderStatus = !prepStart.isAfter(LocalTime.now()) ? OrderStatus.PREPARING : OrderStatus.SCHEDULED;
        } else if (!payMethod.isOnlineMethod()) {
            payStatus = PaymentStatus.UNPAID_PAY_ON_ARRIVAL;
            orderStatus = OrderStatus.SCHEDULED;
        } else {
            payStatus = PaymentStatus.INITIATED;
            orderStatus = OrderStatus.PENDING_PAYMENT;
        }

        String orderNumber = generateOrderNumber();
        OrderRecord order = new OrderRecord(
                orderNumber,
                restaurant.getId(),
                restaurant.getVendorId(),
                restaurant.getName(),
                customerUid,
                customerName,
                mode,
                serviceType,
                tableNumber,
                servingTime,
                prepStart,
                payMethod,
                payStatus,
                orderStatus,
                cleanSub,
                tax,
                total,
                req.kitchenNote() == null ? "" : InputSanitizer.cleanText(req.kitchenNote())
        );

        for (MenuItem item : resolvedItems) {
            int qty = qtyMap.get(item.getId());
            order.getLines().add(new OrderLine(
                    order, item.getId(), item.getName(), qty, item.getPriceInr(), item.getPrepMinutes()
            ));
        }

        orderRepository.save(order);

        if (orderStatus != OrderStatus.PENDING_PAYMENT) {
            kitchenScheduleService.scheduleForOrder(order);
            notificationService.send(restaurant.getOwnerUid(), restaurant.getId(), "ORDER_RECEIVED",
                    "Order " + order.getOrderNumber() + " (" + order.getMode().getLabel() + ")",
                    customerName + " placed order (" + (order.isPaid() ? "PAID" : "UNPAID - Pay on Arrival") + ")");
        }

        auditService.record(customerUid, "CUSTOMER", "ORDER_CREATED",
                "ORDER", order.getOrderNumber(),
                restaurant.getName() + " | Mode=" + mode + " | Total=Rs " + total);

        return OrderDto.from(order);
    }

    public List<OrderDto> getCustomerOrders(String customerUid) {
        return orderRepository.findByCustomerUidOrderByCreatedAtDesc(customerUid).stream()
                .map(OrderDto::from).toList();
    }

    public List<OrderDto> getClaimableAdvanceOrders(String customerUid, Long restaurantId) {
        return orderRepository.findByCustomerUidOrderByCreatedAtDesc(customerUid).stream()
                .filter(o -> o.getRestaurantId().equals(restaurantId))
                .filter(o -> o.getTableNumber() == null || o.getTableNumber().isBlank())
                .filter(o -> o.getOrderStatus() != OrderStatus.CANCELLED
                        && o.getOrderStatus() != OrderStatus.SERVED
                        && o.getOrderStatus() != OrderStatus.PENDING_PAYMENT)
                .map(OrderDto::from)
                .toList();
    }

    @Transactional
    public OrderDto linkOrderToTable(String orderNumber, LinkTableRequest req, UserPrincipal actor) {
        OrderRecord order = orderRepository.findByOrderNumberIgnoreCase(orderNumber.trim())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Order not found: " + orderNumber));

        Restaurant rest = restaurantService.getRequiredApprovedRestaurant(req.restaurantId());
        if (!order.getRestaurantId().equals(rest.getId())) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "This order belongs to " + order.getRestaurantName() + ", not " + rest.getName() + ".");
        }

        boolean isOwnerOrAdmin = actor.getRole() == Role.ADMIN
                || (actor.getRole() == Role.OWNER && rest.getOwnerUid().equals(actor.getUid()));
        if (!isOwnerOrAdmin && !order.getCustomerUid().equals(actor.getUid())) {
            throw new ApiException(HttpStatus.FORBIDDEN,
                    "Security check: you cannot modify another customer's order.");
        }

        if (order.getOrderStatus() == OrderStatus.CANCELLED || order.getOrderStatus() == OrderStatus.SERVED) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Order is already " + order.getOrderStatus() + ".");
        }
        if (order.getOrderStatus() == OrderStatus.PENDING_PAYMENT) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Please complete payment before linking your order to a table.");
        }

        String table = InputSanitizer.cleanText(req.tableNumber());
        order.setTableNumber(table);
        order.setServiceType(ServiceType.TABLE_SERVICE);
        orderRepository.save(order);

        kitchenScheduleService.updateTableNumber(order.getId(), table);
        notificationService.send(rest.getOwnerUid(), rest.getId(), "TABLE_LINKED",
                "Pre-Order Arrived at Table " + table,
                order.getOrderNumber() + " (" + order.getCustomerName() + ") checked in at Table " + table);
        auditService.record(actor.getUid(), actor.getRole().name(), "ORDER_LINKED_TO_TABLE",
                "ORDER", order.getOrderNumber(), "Table " + table);

        return OrderDto.from(order);
    }

    @Transactional
    public OrderDto cancelOrder(String orderNumber, String reason, UserPrincipal actor) {
        OrderRecord order = orderRepository.findByOrderNumberIgnoreCase(orderNumber.trim())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Order not found: " + orderNumber));

        Restaurant rest = restaurantService.getRequiredRestaurant(order.getRestaurantId());
        boolean isOwnerOrAdmin = actor.getRole() == Role.ADMIN
                || (actor.getRole() == Role.OWNER && rest.getOwnerUid().equals(actor.getUid()));
        if (!isOwnerOrAdmin && !order.getCustomerUid().equals(actor.getUid())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "You cannot cancel another customer's order.");
        }

        if (order.getOrderStatus() == OrderStatus.CANCELLED) {
            throw new ApiException(HttpStatus.CONFLICT, "Order is already cancelled.");
        }
        if (actor.getRole() == Role.CUSTOMER && (order.getOrderStatus() == OrderStatus.PREPARING
                || order.getOrderStatus() == OrderStatus.READY
                || order.getOrderStatus() == OrderStatus.SERVED)) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "Cancellation blocked: kitchen preparation has already started (" + order.getOrderStatus() + ").");
        }

        String cleanReason = (reason == null || reason.isBlank()) ? "Cancelled by user before preparation" : InputSanitizer.cleanText(reason);
        order.setOrderStatus(OrderStatus.CANCELLED);
        order.setCancellationReason(cleanReason);
        orderRepository.save(order);

        kitchenScheduleService.cancelTasksForOrder(order.getId());
        if (order.isPaid()) {
            paymentService.refundPaidOrder(order, cleanReason, actor.getUid(), actor.getRole().name());
        }

        notificationService.send(rest.getOwnerUid(), rest.getId(), "ORDER_CANCELLED",
                "Order " + order.getOrderNumber() + " Cancelled", cleanReason);
        auditService.record(actor.getUid(), actor.getRole().name(), "ORDER_CANCELLED",
                "ORDER", order.getOrderNumber(), cleanReason);

        return OrderDto.from(order);
    }

    public List<OrderDto> getOrdersForOwnerRestaurant(Long restaurantId, UserPrincipal actor) {
        Restaurant r = restaurantService.getRequiredRestaurant(restaurantId);
        restaurantService.assertOwnerOrAdmin(r, actor);
        return orderRepository.findByRestaurantIdOrderByCreatedAtDesc(restaurantId).stream()
                .map(OrderDto::from).toList();
    }

    @Transactional
    public OrderDto updateOrderStatusByOwner(String orderNumber, OrderStatus status, UserPrincipal actor) {
        OrderRecord order = orderRepository.findByOrderNumberIgnoreCase(orderNumber.trim())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Order not found."));
        Restaurant r = restaurantService.getRequiredRestaurant(order.getRestaurantId());
        if (actor.getRole() == Role.KITCHEN_STAFF) {
            kitchenScheduleService.assertKitchenAccess(r, actor);
        } else {
            restaurantService.assertOwnerOrAdmin(r, actor);
        }
        order.setOrderStatus(status);
        orderRepository.save(order);
        notificationService.send(order.getCustomerUid(), r.getId(), "ORDER_STATUS_UPDATE",
                "Order " + order.getOrderNumber() + " is " + status,
                r.getName() + " updated your order status to " + status);
        return OrderDto.from(order);
    }

    public SalesReportDto buildSalesReport(Long restaurantId, UserPrincipal actor) {
        Restaurant r = restaurantService.getRequiredRestaurant(restaurantId);
        restaurantService.assertOwnerOrAdmin(r, actor);
        List<OrderRecord> all = orderRepository.findByRestaurantIdOrderByCreatedAtDesc(restaurantId);

        int paidCount = 0;
        int unpaidArrivalCount = 0;
        int cancelledCount = 0;
        double paidRevenue = 0;
        double pendingArrival = 0;

        Map<String, int[]> dishQty = new LinkedHashMap<>();
        Map<String, Double> dishRev = new LinkedHashMap<>();

        for (OrderRecord o : all) {
            if (o.getOrderStatus() == OrderStatus.CANCELLED) {
                cancelledCount++;
                continue;
            }
            if (o.isPaid()) {
                paidCount++;
                paidRevenue += o.getTotalInr();
            } else if (o.getPaymentStatus() == PaymentStatus.UNPAID_PAY_ON_ARRIVAL) {
                unpaidArrivalCount++;
                pendingArrival += o.getTotalInr();
            }
            for (OrderLine l : o.getLines()) {
                dishQty.computeIfAbsent(l.getDishName(), k -> new int[1])[0] += l.getQuantity();
                dishRev.merge(l.getDishName(), l.getLineTotalInr(), (a, b) -> Double.sum(a, b));
            }
        }

        List<DishSalesRow> topDishes = dishQty.entrySet().stream()
                .map(e -> new DishSalesRow(e.getKey(), e.getValue()[0],
                        Math.round(dishRev.getOrDefault(e.getKey(), 0.0) * 100.0) / 100.0))
                .sorted((a, b) -> Integer.compare(b.quantitySold(), a.quantitySold()))
                .toList();

        return new SalesReportDto(
                r.getId(),
                r.getName(),
                all.size(),
                paidCount,
                unpaidArrivalCount,
                cancelledCount,
                Math.round(paidRevenue * 100.0) / 100.0,
                Math.round(pendingArrival * 100.0) / 100.0,
                topDishes
        );
    }

    public String getFormattedReceipt(String orderNumber, UserPrincipal actor) {
        OrderRecord order = orderRepository.findByOrderNumberIgnoreCase(orderNumber.trim())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Order not found."));

        if (!order.getCustomerUid().startsWith("guest") && !order.getCustomerUid().startsWith("wa_guest")) {
            if (actor == null) {
                throw new ApiException(HttpStatus.UNAUTHORIZED, "Sign in to view this order receipt.");
            }
            Restaurant rest = restaurantService.getRequiredRestaurant(order.getRestaurantId());
            boolean allowed = actor.getRole() == Role.ADMIN
                    || order.getCustomerUid().equals(actor.getUid())
                    || rest.getOwnerUid().equals(actor.getUid());
            if (!allowed) {
                throw new ApiException(HttpStatus.FORBIDDEN, "Not authorized to view this receipt.");
            }
        }

        StringBuilder sb = new StringBuilder();
        sb.append("========================================\n");
        sb.append("          FOOD SPOT TAX RECEIPT         \n");
        sb.append("========================================\n");
        sb.append("Restaurant : ").append(order.getRestaurantName()).append("\n");
        sb.append("Order No.  : ").append(order.getOrderNumber()).append("\n");
        sb.append("Mode       : ").append(order.getMode().getLabel()).append("\n");
        sb.append("Service    : ").append(order.getServiceType().getLabel()).append("\n");
        sb.append("Customer   : ").append(order.getCustomerName()).append("\n");
        if (order.getTableNumber() != null && !order.getTableNumber().isBlank()) {
            sb.append("Table No.  : ").append(order.getTableNumber()).append("\n");
        }
        sb.append("Serve Time : Today ").append(order.getServingTime().format(TIME_FMT)).append("\n");
        sb.append("Prep Start : ").append(order.getPrepStartTime().format(TIME_FMT)).append("\n");
        sb.append("Payment    : ").append(order.getPaymentMethod().getLabel())
                .append(" [").append(order.getPaymentStatus()).append("]\n");
        if (order.getPaymentRef() != null) {
            sb.append("Pay Ref    : ").append(order.getPaymentRef()).append("\n");
        }
        sb.append("----------------------------------------\n");
        for (OrderLine l : order.getLines()) {
            sb.append(String.format(Locale.ROOT, "%dx %-21s Rs %7.2f%n", l.getQuantity(), l.getDishName(), l.getLineTotalInr()));
        }
        sb.append("----------------------------------------\n");
        sb.append(String.format(Locale.ROOT, "Subtotal               Rs %10.2f%n", order.getSubtotalInr()));
        sb.append(String.format(Locale.ROOT, "GST                    Rs %10.2f%n", order.getTaxInr()));
        sb.append(String.format(Locale.ROOT, "TOTAL                  Rs %10.2f%n", order.getTotalInr()));
        sb.append("========================================\n");
        sb.append("Mode: LOCAL DEMO (No live gateway charge)\n");
        return sb.toString();
    }

    private LocalTime resolveServingTime(String iso, Integer minsFromNow, OrderMode mode, int maxPrep) {
        if (iso != null && !iso.isBlank()) {
            try {
                return LocalTime.parse(iso.trim());
            } catch (Exception ignored) {}
        }
        if (minsFromNow != null && minsFromNow >= 5) {
            return LocalTime.now().plusMinutes(Math.min(480, minsFromNow));
        }
        return mode == OrderMode.TABLE_QR_DINE_IN
                ? LocalTime.now().plusMinutes(Math.max(10, maxPrep))
                : LocalTime.now().plusMinutes(Math.max(25, maxPrep + 5));
    }

    private synchronized String generateOrderNumber() {
        long count = orderRepository.count() + 101;
        String candidate = "FS-" + count;
        while (orderRepository.findByOrderNumberIgnoreCase(candidate).isPresent()) {
            count++;
            candidate = "FS-" + count;
        }
        return candidate;
    }
}
