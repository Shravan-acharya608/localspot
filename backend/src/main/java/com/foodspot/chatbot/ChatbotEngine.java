package com.foodspot.chatbot;

import com.foodspot.chatbot.ChatbotDtos.ChatMessageResponse;
import com.foodspot.chatbot.ChatbotSession.Stage;
import com.foodspot.menu.MenuItem;
import com.foodspot.menu.MenuItemRepository;
import com.foodspot.orders.*;
import com.foodspot.orders.OrderDtos.OrderDto;
import com.foodspot.orders.OrderDtos.OrderItemRequest;
import com.foodspot.orders.OrderDtos.PlaceOrderRequest;
import com.foodspot.payments.PaymentDtos.InitiatePaymentRequest;
import com.foodspot.payments.PaymentDtos.PaymentDto;
import com.foodspot.payments.PaymentDtos.VerifyDemoPaymentRequest;
import com.foodspot.payments.PaymentMethod;
import com.foodspot.payments.PaymentService;
import com.foodspot.restaurants.Restaurant;
import com.foodspot.restaurants.RestaurantService;
import org.springframework.stereotype.Service;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Pure Java rule-driven Food Spot Chatbot Engine shared identically by
 * the in-app Desktop Chatbot and the Modular WhatsApp Integration.
 * Strictly isolated per restaurant/vendorId.
 */
@Service
public class ChatbotEngine {

    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("hh:mm a");
    private static final Pattern CLOCK_PATTERN = Pattern.compile("\\b(1[0-2]|0?[1-9])(?::([0-5]\\d))?\\s*(am|pm)\\b", Pattern.CASE_INSENSITIVE);
    private static final Pattern MINS_PATTERN = Pattern.compile("\\b(?:in\\s+)?(\\d{1,3})\\s*(?:m|min|mins|minutes?)\\b", Pattern.CASE_INSENSITIVE);
    private static final Pattern TABLE_PATTERN = Pattern.compile("\\btable\\s*#?\\s*([a-z0-9-]+)\\b", Pattern.CASE_INSENSITIVE);

    private static final Map<String, Integer> WORD_NUMBERS = Map.ofEntries(
            Map.entry("one", 1), Map.entry("a", 1), Map.entry("an", 1),
            Map.entry("two", 2), Map.entry("three", 3), Map.entry("four", 4),
            Map.entry("five", 5), Map.entry("six", 6), Map.entry("seven", 7),
            Map.entry("eight", 8), Map.entry("nine", 9), Map.entry("ten", 10)
    );

    private final Map<String, ChatbotSession> sessions = new ConcurrentHashMap<>();
    private final RestaurantService restaurantService;
    private final MenuItemRepository menuItemRepository;
    private final OrderService orderService;
    private final PaymentService paymentService;
    private final OrderRepository orderRepository;

    public ChatbotEngine(
            RestaurantService restaurantService,
            MenuItemRepository menuItemRepository,
            OrderService orderService,
            PaymentService paymentService,
            OrderRepository orderRepository) {
        this.restaurantService = restaurantService;
        this.menuItemRepository = menuItemRepository;
        this.orderService = orderService;
        this.paymentService = paymentService;
        this.orderRepository = orderRepository;
    }

    public ChatMessageResponse processMessage(
            Long restaurantId,
            String rawSessionId,
            String rawMessage,
            String channel,
            String customerUid,
            String customerName,
            boolean simulatedChannel) {

        Restaurant restaurant = restaurantService.getRequiredApprovedRestaurant(restaurantId);
        List<MenuItem> menu = menuItemRepository.findByRestaurantIdAndAvailableTrueOrderByCategoryAscNameAsc(restaurant.getId());

        String sessionId = (rawSessionId == null || rawSessionId.isBlank()) ? "default" : rawSessionId.trim();
        String key = channel + "::" + restaurant.getId() + "::" + sessionId;
        ChatbotSession session = sessions.computeIfAbsent(key, k -> new ChatbotSession(k, restaurant.getId()));

        String text = rawMessage == null ? "" : rawMessage.trim();
        String lower = text.toLowerCase(Locale.ROOT);
        OrderMode orderMode = "WHATSAPP".equalsIgnoreCase(channel) ? OrderMode.WHATSAPP_BOT : OrderMode.IN_APP_CHATBOT;

        String reply;
        String paymentStatusText = null;

        if (lower.matches("^(hi|hello|hey|namaste|start|restart).*")) {
            session.resetDraft();
            reply = buildGreetingAndMenu(restaurant, menu);
        } else if (lower.contains("cancel")) {
            reply = handleCancel(session, restaurant, customerUid);
        } else if (lower.contains("status") || lower.matches(".*\\bfs-\\d+\\b.*")) {
            reply = handleStatusLookup(session, restaurant, lower);
        } else if (lower.contains("special")) {
            reply = buildSpecialsText(restaurant, menu);
        } else if (lower.contains("menu") || "1".equals(lower) && session.getStage() == Stage.IDLE) {
            reply = buildMenuText(restaurant, menu);
        } else if (lower.contains("price") || lower.contains("cost") || lower.contains("rate")) {
            reply = handlePriceQuery(restaurant, menu, lower);
        } else if (session.getStage() == Stage.AWAITING_PAYMENT) {
            if (lower.contains("pay") || lower.contains("paid") || lower.contains("upi") || lower.contains("yes") || lower.contains("done")) {
                if (lower.contains("arrival")) {
                    reply = "Order " + session.getActiveOrderNumber() + " remains Pay After Arriving (UNPAID). Please settle at the counter on arrival.";
                    paymentStatusText = "UNPAID_PAY_ON_ARRIVAL";
                    session.resetDraft();
                } else {
                    PaymentDto paid = paymentService.verifyDemoPayment(
                            new VerifyDemoPaymentRequest(session.getPendingPaymentRef(), session.getPendingVerificationToken()));
                    OrderRecord ord = orderRepository.findByOrderNumberIgnoreCase(session.getActiveOrderNumber()).orElse(null);
                    String prepMsg = ord != null ? " Kitchen prep starts at " + ord.getPrepStartTime().format(TIME_FMT) + "." : "";
                    String serveMsg = ord != null ? ord.getServingTime().format(TIME_FMT) : "selected time";
                    reply = "DEMO PAYMENT received (" + paid.paymentRef() + ")!\n"
                            + "Your order " + session.getActiveOrderNumber() + " at " + restaurant.getName()
                            + " is CONFIRMED for Today " + serveMsg + "." + prepMsg;
                    paymentStatusText = paid.status().name();
                    session.resetDraft();
                }
            } else {
                reply = "Your order " + session.getActiveOrderNumber() + " is awaiting DEMO PAYMENT.\n"
                        + "Reply 'pay' to confirm Demo UPI payment, or 'cancel' to cancel the order.";
            }
        } else if (session.getStage() == Stage.AWAITING_CONFIRMATION) {
            if (lower.matches("^(yes|y|confirm|ok|sure|proceed|book).*")) {
                reply = createOrderFromSession(session, restaurant, menu, orderMode, customerUid, customerName);
                paymentStatusText = "INITIATED";
            } else if (lower.matches("^(no|n|stop|reset).*")) {
                session.resetDraft();
                reply = "Draft order cleared. Say 'menu' or tell me what dish you would like!";
            } else {
                reply = "Please reply 'Yes' to confirm your order, or 'No' to cancel.";
            }
        } else if (session.getStage() == Stage.AWAITING_TABLE_NUMBER) {
            String tbl = extractTableNumber(text);
            if (tbl == null && text.matches("^[A-Za-z0-9-]{1,12}$")) {
                tbl = text.trim();
            }
            if (tbl == null) {
                reply = "Please enter your Table Number (available tables: " + String.join(", ", restaurant.getTablesList()) + ").";
            } else {
                session.setServiceType(ServiceType.TABLE_SERVICE);
                session.setTableNumber(tbl);
                session.setStage(Stage.AWAITING_CONFIRMATION);
                reply = buildConfirmationPrompt(session, menu);
            }
        } else if (session.getStage() == Stage.AWAITING_SERVICE_TYPE) {
            if (lower.contains("table") || lower.contains("dine")) {
                String tbl = extractTableNumber(text);
                if (tbl != null) {
                    session.setServiceType(ServiceType.TABLE_SERVICE);
                    session.setTableNumber(tbl);
                    session.setStage(Stage.AWAITING_CONFIRMATION);
                    reply = buildConfirmationPrompt(session, menu);
                } else {
                    session.setServiceType(ServiceType.TABLE_SERVICE);
                    session.setStage(Stage.AWAITING_TABLE_NUMBER);
                    reply = "Which table number are you seated at? (Tables: " + String.join(", ", restaurant.getTablesList()) + ")";
                }
            } else if (lower.contains("pickup") || lower.contains("take") || lower.contains("counter") || lower.contains("parcel")) {
                session.setServiceType(ServiceType.PICKUP);
                session.setTableNumber(null);
                session.setStage(Stage.AWAITING_CONFIRMATION);
                reply = buildConfirmationPrompt(session, menu);
            } else {
                reply = "Would you prefer 'Pickup' or 'Table' service? (For table service, e.g. reply 'Table 2').";
            }
        } else if (session.getStage() == Stage.AWAITING_SERVING_TIME) {
            LocalTime parsed = parseServingTime(lower);
            if (parsed == null) {
                reply = "Please specify when you want your food today (for example: '1 PM', '7:30 PM', or 'in 30 mins').";
            } else {
                session.setServingTime(parsed);
                session.setStage(Stage.AWAITING_SERVICE_TYPE);
                reply = "Got it — serving time Today " + parsed.format(TIME_FMT)
                        + ".\nWould you like 'Pickup' or 'Table' service? (If seated, reply e.g. 'Table 2').";
            }
        } else if (session.getStage() == Stage.AWAITING_QUANTITY) {
            Integer qty = extractQuantityOnly(lower);
            if (qty == null || qty < 1 || qty > 50) {
                reply = "Please enter a valid quantity (1 to 50) for " + session.getSelectedDishName() + ".";
            } else {
                session.setQuantity(qty);
                session.setStage(Stage.AWAITING_SERVING_TIME);
                reply = "Added " + qty + "x " + session.getSelectedDishName()
                        + ". When would you like to receive your order? (e.g., '1 PM' or 'in 30 mins')";
            }
        } else {
            // Stage.IDLE: check if user named a dish or a quick book command
            reply = handleIdleDishIntent(session, restaurant, menu, lower, text);
        }

        return new ChatMessageResponse(
                restaurant.getId(),
                restaurant.getName(),
                sessionId,
                channel,
                reply,
                session.getStage().name(),
                session.getActiveOrderNumber(),
                paymentStatusText,
                simulatedChannel
        );
    }

    private String handleIdleDishIntent(ChatbotSession session, Restaurant restaurant, List<MenuItem> menu, String lower, String raw) {
        if (menu.isEmpty()) {
            return restaurant.getName() + " currently has no available dishes on its menu.";
        }

        MenuItem matchedDish = findBestMatchingDish(menu, lower);
        if (matchedDish == null) {
            return "Welcome to " + restaurant.getName() + " on Food Spot! I didn't match a dish from \"" + raw + "\".\n"
                    + "Try saying:\n"
                    + "- 'Show menu'\n"
                    + "- 'What is today's special?'\n"
                    + "- '2 " + menu.get(0).getName() + "'\n"
                    + "- 'What is my order status?'";
        }

        Integer qty = extractQuantityFromPhrase(lower, matchedDish.getName());
        LocalTime time = parseServingTime(lower);
        String tbl = extractTableNumber(raw);

        session.setSelectedDishId(matchedDish.getId());
        session.setSelectedDishName(matchedDish.getName());

        if (qty == null) {
            session.setStage(Stage.AWAITING_QUANTITY);
            return "Great choice — " + matchedDish.getName() + " (Rs " + formatMoney(matchedDish.getPriceInr())
                    + ", prep " + matchedDish.getPrepMinutes() + " mins). How many?";
        }

        session.setQuantity(qty);
        if (time == null) {
            session.setStage(Stage.AWAITING_SERVING_TIME);
            return "Got it: " + qty + "x " + matchedDish.getName()
                    + ". When would you like to receive your order? (e.g. '1 PM' or 'in 30 mins')";
        }

        session.setServingTime(time);
        if (tbl != null) {
            session.setServiceType(ServiceType.TABLE_SERVICE);
            session.setTableNumber(tbl);
            session.setStage(Stage.AWAITING_CONFIRMATION);
            return buildConfirmationPrompt(session, menu);
        }
        if (lower.contains("pickup")) {
            session.setServiceType(ServiceType.PICKUP);
            session.setStage(Stage.AWAITING_CONFIRMATION);
            return buildConfirmationPrompt(session, menu);
        }

        session.setStage(Stage.AWAITING_SERVICE_TYPE);
        return "Got it: " + qty + "x " + matchedDish.getName() + " for Today " + time.format(TIME_FMT)
                + ".\nChoose 'Pickup' or 'Table' service (e.g. 'Table 2').";
    }

    private String createOrderFromSession(
            ChatbotSession session,
            Restaurant restaurant,
            List<MenuItem> menu,
            OrderMode mode,
            String customerUid,
            String customerName) {

        PlaceOrderRequest req = new PlaceOrderRequest(
                restaurant.getId(),
                List.of(new OrderItemRequest(session.getSelectedDishId(), session.getQuantity())),
                session.getServiceType(),
                session.getTableNumber(),
                session.getServingTime() != null ? session.getServingTime().toString() : null,
                null,
                PaymentMethod.GPAY_UPI,
                "Ordered via Food Spot " + mode.getLabel(),
                customerName
        );
        OrderDto order = orderService.placeOrder(req, mode, customerUid, customerName, false);
        PaymentDto pay = paymentService.initiatePayment(
                new InitiatePaymentRequest(order.orderNumber(), PaymentMethod.GPAY_UPI, null, null));

        session.setActiveOrderNumber(order.orderNumber());
        session.setPendingPaymentRef(pay.paymentRef());
        session.setPendingVerificationToken(pay.verificationToken());
        session.setStage(Stage.AWAITING_PAYMENT);

        return "Order " + order.orderNumber() + " placed for " + order.lines().get(0).quantity() + "x "
                + order.lines().get(0).dishName() + ".\n"
                + "Total (incl. 5% GST): Rs " + formatMoney(order.totalInr()) + "\n"
                + "DEMO PAYMENT Reference: " + pay.paymentRef() + "\n"
                + "UPI Link: " + pay.upiDeepLink() + "\n\n"
                + "Please complete payment — reply 'pay' to confirm DEMO UPI payment now.";
    }

    private String buildConfirmationPrompt(ChatbotSession session, List<MenuItem> menu) {
        MenuItem item = menu.stream()
                .filter(m -> m.getId().equals(session.getSelectedDishId()))
                .findFirst().orElse(null);
        double unit = item != null ? item.getPriceInr() : 0.0;
        double sub = unit * session.getQuantity();
        double gst = Math.round(sub * 0.05 * 100.0) / 100.0;
        double total = Math.round((sub + gst) * 100.0) / 100.0;

        String serviceLabel = session.getServiceType() == ServiceType.TABLE_SERVICE
                ? "Table " + session.getTableNumber()
                : "Counter Pickup";
        return "Your order is " + session.getQuantity() + "x " + session.getSelectedDishName()
                + " (Subtotal Rs " + formatMoney(sub) + " + GST Rs " + formatMoney(gst)
                + " = Total Rs " + formatMoney(total) + ")\n"
                + "Serving: Today " + session.getServingTime().format(TIME_FMT) + " | " + serviceLabel + "\n"
                + "Confirm? (Reply 'Yes' or 'No')";
    }

    private String buildGreetingAndMenu(Restaurant r, List<MenuItem> menu) {
        return "Welcome to Food Spot — " + r.getName() + "!\n"
                + "What would you like today?\n\n"
                + buildMenuText(r, menu);
    }

    private String buildMenuText(Restaurant r, List<MenuItem> menu) {
        if (menu.isEmpty()) return r.getName() + " has no available dishes right now.";
        StringBuilder sb = new StringBuilder("Today's menu at " + r.getName() + ":\n");
        for (int i = 0; i < menu.size(); i++) {
            MenuItem m = menu.get(i);
            sb.append(i + 1).append(". ").append(m.getName())
                    .append(" - Rs ").append(formatMoney(m.getPriceInr()))
                    .append(" (Prep ").append(m.getPrepMinutes()).append("m)");
            if (m.isTodaySpecial()) sb.append(" [TODAY'S SPECIAL]");
            sb.append("\n");
        }
        sb.append("\nReply with a dish & quantity (e.g., '2 ").append(menu.get(0).getName()).append("') to order.");
        return sb.toString();
    }

    private String buildSpecialsText(Restaurant r, List<MenuItem> menu) {
        List<MenuItem> specials = menu.stream().filter(m -> m.isTodaySpecial()).toList();
        if (specials.isEmpty()) specials = menu.stream().limit(2).toList();
        StringBuilder sb = new StringBuilder("Today's Specials at " + r.getName() + ":\n");
        for (MenuItem m : specials) {
            sb.append("- ").append(m.getName()).append(" (Rs ").append(formatMoney(m.getPriceInr()))
                    .append(", ready in ").append(m.getPrepMinutes()).append(" mins)\n");
        }
        return sb.toString();
    }

    private String handlePriceQuery(Restaurant r, List<MenuItem> menu, String lower) {
        MenuItem specific = findBestMatchingDish(menu, lower);
        if (specific != null) {
            return specific.getName() + " at " + r.getName() + " costs Rs " + formatMoney(specific.getPriceInr())
                    + " (prep time: " + specific.getPrepMinutes() + " mins).";
        }
        return buildMenuText(r, menu);
    }

    private String handleStatusLookup(ChatbotSession session, Restaurant r, String lower) {
        Matcher m = Pattern.compile("\\b(fs-\\d+)\\b", Pattern.CASE_INSENSITIVE).matcher(lower);
        String target = m.find() ? m.group(1).toUpperCase(Locale.ROOT) : session.getActiveOrderNumber();
        if (target == null) {
            return "No recent order in this chat. Tell me your order number (e.g., 'status FS-101') or place a new order!";
        }
        OrderRecord order = orderRepository.findByOrderNumberIgnoreCase(target).orElse(null);
        if (order == null || !order.getRestaurantId().equals(r.getId())) {
            return "Order " + target + " was not found at " + r.getName() + ".";
        }
        return "Order " + order.getOrderNumber() + " (" + r.getName() + ")\n"
                + "Order Status: " + order.getOrderStatus() + "\n"
                + "Payment: " + order.getPaymentStatus() + " | Total: Rs " + formatMoney(order.getTotalInr()) + "\n"
                + "Serving Time: Today " + order.getServingTime().format(TIME_FMT)
                + " (Prep Start: " + order.getPrepStartTime().format(TIME_FMT) + ")"
                + (order.getTableNumber() != null ? "\nTable: " + order.getTableNumber() : "");
    }

    private String handleCancel(ChatbotSession session, Restaurant r, String customerUid) {
        if (session.getStage() != Stage.IDLE && session.getStage() != Stage.AWAITING_PAYMENT) {
            session.resetDraft();
            return "Cancelled your draft order. Say 'menu' anytime to start again.";
        }
        if (session.getActiveOrderNumber() != null) {
            OrderRecord order = orderRepository.findByOrderNumberIgnoreCase(session.getActiveOrderNumber()).orElse(null);
            if (order != null && order.getRestaurantId().equals(r.getId())
                    && (order.getOrderStatus() == OrderStatus.PENDING_PAYMENT
                    || order.getOrderStatus() == OrderStatus.PLACED
                    || order.getOrderStatus() == OrderStatus.SCHEDULED)) {
                order.setOrderStatus(OrderStatus.CANCELLED);
                order.setCancellationReason("Cancelled via Food Spot Chatbot before preparation");
                orderRepository.save(order);
                if (order.isPaid()) {
                    paymentService.refundPaidOrder(order, "Chatbot cancellation before prep", customerUid, "CUSTOMER");
                }
                session.setActiveOrderNumber(null);
                session.resetDraft();
                return "Order " + order.getOrderNumber() + " has been cancelled before preparation"
                        + (order.getPaymentStatus() == com.foodspot.payments.PaymentStatus.REFUNDED ? " and your demo payment was refunded." : ".");
            }
        }
        return "Nothing active to cancel, or preparation has already started.";
    }

    private MenuItem findBestMatchingDish(List<MenuItem> menu, String lower) {
        // 1. Exact/substring match
        MenuItem best = null;
        int bestScore = 0;
        String normalizedInput = lower.replaceAll("[^a-z0-9\\s]", " ");
        String[] words = normalizedInput.split("\\s+");

        // Check quick numbered selection when user types "book 1 x2 30m"
        Matcher bookNum = Pattern.compile("(?:book|order|item|#)\\s*(\\d+)").matcher(lower);
        if (bookNum.find()) {
            int idx = Integer.parseInt(bookNum.group(1)) - 1;
            if (idx >= 0 && idx < menu.size()) {
                return menu.get(idx);
            }
        }

        for (MenuItem item : menu) {
            String dishLower = item.getName().toLowerCase(Locale.ROOT);
            if (normalizedInput.contains(dishLower)) {
                return item;
            }
            String[] dishWords = dishLower.split("\\s+");
            int score = 0;
            for (String dw : dishWords) {
                if (dw.length() < 3) continue;
                for (String uw : words) {
                    String singularUw = uw.endsWith("s") && uw.length() > 3 ? uw.substring(0, uw.length() - 1) : uw;
                    if (dw.equals(uw) || dw.equals(singularUw) || dw.startsWith(singularUw) && singularUw.length() >= 4) {
                        score += dw.length();
                    }
                }
            }
            if (score > bestScore) {
                bestScore = score;
                best = item;
            }
        }
        return bestScore >= 4 ? best : null;
    }

    private Integer extractQuantityFromPhrase(String lower, String dishName) {
        Matcher xQty = Pattern.compile("x\\s*(\\d{1,2})\\b").matcher(lower);
        if (xQty.find()) {
            return clampQty(Integer.parseInt(xQty.group(1)));
        }
        String withoutTime = CLOCK_PATTERN.matcher(lower).replaceAll(" ");
        withoutTime = MINS_PATTERN.matcher(withoutTime).replaceAll(" ");
        withoutTime = TABLE_PATTERN.matcher(withoutTime).replaceAll(" ");
        withoutTime = withoutTime.replaceAll("(?:book|order|item|#)\\s*\\d+", " ");

        Matcher num = Pattern.compile("\\b(\\d{1,2})\\b").matcher(withoutTime);
        if (num.find()) {
            return clampQty(Integer.parseInt(num.group(1)));
        }
        for (String token : withoutTime.split("\\s+")) {
            if (WORD_NUMBERS.containsKey(token) && !token.equals("a") && !token.equals("an")) {
                return WORD_NUMBERS.get(token);
            }
        }
        return null;
    }

    private Integer extractQuantityOnly(String lower) {
        Matcher m = Pattern.compile("\\b(\\d{1,2})\\b").matcher(lower);
        if (m.find()) return Integer.parseInt(m.group(1));
        for (String token : lower.split("\\s+")) {
            if (WORD_NUMBERS.containsKey(token)) return WORD_NUMBERS.get(token);
        }
        return null;
    }

    private int clampQty(int q) {
        return Math.max(1, Math.min(20, q));
    }

    private LocalTime parseServingTime(String lower) {
        Matcher mins = MINS_PATTERN.matcher(lower);
        if (mins.find()) {
            int m = Math.max(5, Math.min(480, Integer.parseInt(mins.group(1))));
            return LocalTime.now().plusMinutes(m);
        }
        Matcher clock = CLOCK_PATTERN.matcher(lower);
        if (clock.find()) {
            int hour = Integer.parseInt(clock.group(1));
            int minute = clock.group(2) != null ? Integer.parseInt(clock.group(2)) : 0;
            String ampm = clock.group(3).toLowerCase(Locale.ROOT);
            if ("pm".equals(ampm) && hour < 12) hour += 12;
            if ("am".equals(ampm) && hour == 12) hour = 0;
            return LocalTime.of(hour, minute);
        }
        Matcher hhmm24 = Pattern.compile("\\b([01]?\\d|2[0-3]):([0-5]\\d)\\b").matcher(lower);
        if (hhmm24.find()) {
            return LocalTime.of(Integer.parseInt(hhmm24.group(1)), Integer.parseInt(hhmm24.group(2)));
        }
        return null;
    }

    private String extractTableNumber(String raw) {
        Matcher m = TABLE_PATTERN.matcher(raw);
        return m.find() ? m.group(1).toUpperCase(Locale.ROOT) : null;
    }

    private String formatMoney(double val) {
        return String.format(Locale.ROOT, "%.2f", val);
    }
}
