package com.foodspot.payments;

import com.foodspot.common.ApiException;
import com.foodspot.common.AuditService;
import com.foodspot.kitchen.KitchenScheduleService;
import com.foodspot.notifications.NotificationService;
import com.foodspot.orders.OrderMode;
import com.foodspot.orders.OrderRecord;
import com.foodspot.orders.OrderRepository;
import com.foodspot.orders.OrderStatus;
import com.foodspot.payments.PaymentDtos.*;
import com.foodspot.restaurants.Restaurant;
import com.foodspot.restaurants.RestaurantService;
import com.foodspot.vendors.VendorProfile;
import com.foodspot.vendors.VendorService;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalTime;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

@Service
public class PaymentService {

    private final PaymentRepository paymentRepository;
    private final OrderRepository orderRepository;
    private final RestaurantService restaurantService;
    private final VendorService vendorService;
    private final KitchenScheduleService kitchenScheduleService;
    private final NotificationService notificationService;
    private final AuditService auditService;

    public PaymentService(
            PaymentRepository paymentRepository,
            OrderRepository orderRepository,
            RestaurantService restaurantService,
            VendorService vendorService,
            KitchenScheduleService kitchenScheduleService,
            NotificationService notificationService,
            AuditService auditService) {
        this.paymentRepository = paymentRepository;
        this.orderRepository = orderRepository;
        this.restaurantService = restaurantService;
        this.vendorService = vendorService;
        this.kitchenScheduleService = kitchenScheduleService;
        this.notificationService = notificationService;
        this.auditService = auditService;
    }

    @Transactional
    public PaymentDto initiatePayment(InitiatePaymentRequest req) {
        OrderRecord order = orderRepository.findByOrderNumberIgnoreCase(req.orderNumber().trim())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Order not found: " + req.orderNumber()));

        if (order.isPaid()) {
            throw new ApiException(HttpStatus.CONFLICT, "Duplicate payment blocked: order " + order.getOrderNumber() + " is already paid.");
        }
        if (order.getOrderStatus() == OrderStatus.CANCELLED) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Cannot pay for a cancelled order.");
        }
        if (!req.method().isOnlineMethod()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Use Pay After Arriving during order placement rather than online payment initiation.");
        }

        String idemp = (req.idempotencyKey() == null || req.idempotencyKey().isBlank())
                ? order.getOrderNumber() + ":" + req.method().name()
                : req.idempotencyKey().trim();

        Optional<PaymentRecord> existing = paymentRepository.findByIdempotencyKey(idemp);
        if (existing.isPresent()) {
            PaymentRecord p = existing.get();
            return PaymentDto.from(p, buildUpiDeepLink(order, p.getPaymentRef()), true);
        }

        String ref = "PAY-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT);
        String verificationToken = "VRF-" + UUID.randomUUID().toString().substring(0, 12);
        PaymentRecord record = new PaymentRecord(
                ref,
                idemp,
                order.getId(),
                order.getOrderNumber(),
                order.getRestaurantId(),
                order.getVendorId(),
                order.getCustomerUid(),
                req.method(),
                order.getTotalInr(),
                PaymentStatus.INITIATED,
                verificationToken
        );
        if (req.payerUpiId() != null && !req.payerUpiId().isBlank()) {
            record.setPayerUpiIdMasked(maskUpiId(req.payerUpiId().trim()));
        }
        paymentRepository.save(record);
        order.setPaymentMethod(req.method());
        order.setPaymentRef(ref);
        orderRepository.save(order);

        auditService.record(order.getCustomerUid(), "CUSTOMER", "PAYMENT_INITIATED",
                "PAYMENT", ref, "DEMO PAYMENT initiated for " + order.getOrderNumber() + " (" + req.method() + ")");
        return PaymentDto.from(record, buildUpiDeepLink(order, ref), true);
    }

    @Transactional
    public PaymentDto verifyDemoPayment(VerifyDemoPaymentRequest req) {
        PaymentRecord record = paymentRepository.findByPaymentRef(req.paymentRef().trim())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Payment reference not found."));

        if (record.getStatus() == PaymentStatus.VERIFIED_DEMO) {
            return PaymentDto.from(record, null, false);
        }
        if (record.getStatus() == PaymentStatus.REFUNDED) {
            throw new ApiException(HttpStatus.CONFLICT, "Payment was already refunded.");
        }
        if (!record.getVerificationToken().equals(req.verificationToken().trim())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Server-side payment verification failed: invalid token.");
        }

        OrderRecord order = orderRepository.findById(record.getOrderId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Linked order not found."));
        if (order.isPaid()) {
            throw new ApiException(HttpStatus.CONFLICT, "Duplicate payment verification blocked: order already paid.");
        }

        record.setStatus(PaymentStatus.VERIFIED_DEMO);
        record.setVerifiedAt(Instant.now());
        paymentRepository.save(record);

        order.setPaymentStatus(PaymentStatus.VERIFIED_DEMO);
        order.setPaymentRef(record.getPaymentRef());
        order.setPaymentMethod(record.getMethod());
        boolean startNow = order.getMode() == OrderMode.TABLE_QR_DINE_IN
                || !order.getPrepStartTime().isAfter(LocalTime.now());
        order.setOrderStatus(startNow ? OrderStatus.PREPARING : OrderStatus.SCHEDULED);
        orderRepository.save(order);

        kitchenScheduleService.scheduleForOrder(order);

        Restaurant rest = restaurantService.getRequiredRestaurant(order.getRestaurantId());
        notificationService.send(order.getCustomerUid(), rest.getId(), "PAYMENT_CONFIRMED",
                "Payment Verified (DEMO MODE)",
                "Order " + order.getOrderNumber() + " at " + rest.getName()
                        + " is confirmed for Rs " + String.format(Locale.ROOT, "%.2f", order.getTotalInr()));
        notificationService.send(rest.getOwnerUid(), rest.getId(), "NEW_PAID_ORDER",
                "New Paid Order " + order.getOrderNumber(),
                order.getCustomerName() + " paid Rs " + String.format(Locale.ROOT, "%.2f", order.getTotalInr())
                        + " (" + order.getMode().getLabel() + ")");
        auditService.record(order.getCustomerUid(), "CUSTOMER", "PAYMENT_VERIFIED_DEMO",
                "PAYMENT", record.getPaymentRef(), "Server verified demo payment for " + order.getOrderNumber());

        return PaymentDto.from(record, null, false);
    }

    @Transactional
    public PaymentDto processDemoWebhook(DemoWebhookPayload payload) {
        if (!"SUCCESS".equalsIgnoreCase(payload.gatewayStatus())) {
            PaymentRecord record = paymentRepository.findByPaymentRef(payload.paymentRef().trim())
                    .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Payment reference not found."));
            record.setStatus(PaymentStatus.FAILED);
            paymentRepository.save(record);
            return PaymentDto.from(record, null, false);
        }
        return verifyDemoPayment(new VerifyDemoPaymentRequest(payload.paymentRef(), payload.verificationToken()));
    }

    @Transactional
    public void refundPaidOrder(OrderRecord order, String reason, String actorUid, String actorRole) {
        List<PaymentRecord> list = paymentRepository.findByOrderIdOrderByCreatedAtDesc(order.getId());
        for (PaymentRecord p : list) {
            if (p.getStatus() == PaymentStatus.VERIFIED_DEMO) {
                p.setStatus(PaymentStatus.REFUNDED);
                p.setRefundReason(reason);
                paymentRepository.save(p);
                order.setPaymentStatus(PaymentStatus.REFUNDED);
                orderRepository.save(order);
                notificationService.send(order.getCustomerUid(), order.getRestaurantId(), "PAYMENT_REFUNDED",
                        "Demo Refund Processed",
                        "Refund of Rs " + String.format(Locale.ROOT, "%.2f", p.getAmountInr())
                                + " initiated for " + order.getOrderNumber() + ": " + reason);
                auditService.record(actorUid, actorRole, "PAYMENT_REFUNDED",
                        "PAYMENT", p.getPaymentRef(), reason);
            }
        }
    }

    public List<PaymentDto> getCustomerPaymentHistory(String customerUid) {
        return paymentRepository.findByCustomerUidOrderByCreatedAtDesc(customerUid).stream()
                .map(p -> PaymentDto.from(p, null, false)).toList();
    }

    private String buildUpiDeepLink(OrderRecord order, String paymentRef) {
        Restaurant r = restaurantService.getRequiredRestaurant(order.getRestaurantId());
        VendorProfile v = vendorService.getRequiredVendor(r.getVendorId());
        String upi = (v.getMerchantUpiId() == null || v.getMerchantUpiId().isBlank())
                ? "foodspot.demo@okicici" : v.getMerchantUpiId();
        String pn = URLEncoder.encode(r.getName(), StandardCharsets.UTF_8);
        String tn = URLEncoder.encode("FoodSpot " + order.getOrderNumber() + " DEMO", StandardCharsets.UTF_8);
        return "upi://pay?pa=" + upi + "&pn=" + pn
                + "&tr=" + paymentRef
                + "&tn=" + tn
                + "&am=" + String.format(Locale.ROOT, "%.2f", order.getTotalInr())
                + "&cu=INR";
    }

    private String maskUpiId(String upiId) {
        int at = upiId.indexOf('@');
        if (at <= 2) return "***" + (at >= 0 ? upiId.substring(at) : "");
        return upiId.substring(0, 2) + "***" + upiId.substring(at);
    }
}
