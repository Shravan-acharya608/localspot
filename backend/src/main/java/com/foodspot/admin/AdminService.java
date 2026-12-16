package com.foodspot.admin;

import com.foodspot.admin.AdminDtos.*;
import com.foodspot.admin.FeedbackEntry.FeedbackType;
import com.foodspot.common.ApiException;
import com.foodspot.common.AuditLog;
import com.foodspot.common.AuditService;
import com.foodspot.common.InputSanitizer;
import com.foodspot.config.FirebaseConfig;
import com.foodspot.notifications.NotificationService;
import com.foodspot.orders.OrderDtos.OrderDto;
import com.foodspot.orders.OrderRepository;
import com.foodspot.payments.PaymentDtos.PaymentDto;
import com.foodspot.payments.PaymentRepository;
import com.foodspot.payments.PaymentStatus;
import com.foodspot.restaurants.Restaurant;
import com.foodspot.restaurants.RestaurantDtos.RestaurantOwnerDto;
import com.foodspot.restaurants.RestaurantRepository;
import com.foodspot.restaurants.RestaurantService;
import com.foodspot.security.UserPrincipal;
import com.foodspot.users.Role;
import com.foodspot.users.UserDtos.UserProfileDto;
import com.foodspot.users.UserRepository;
import com.foodspot.users.UserService;
import com.foodspot.vendors.VendorProfile;
import com.foodspot.vendors.VendorRepository;
import com.foodspot.vendors.VendorStatus;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class AdminService {

    private final RestaurantRepository restaurantRepository;
    private final RestaurantService restaurantService;
    private final VendorRepository vendorRepository;
    private final UserRepository userRepository;
    private final UserService userService;
    private final OrderRepository orderRepository;
    private final PaymentRepository paymentRepository;
    private final FeedbackRepository feedbackRepository;
    private final PlatformConfigRepository configRepository;
    private final AuditService auditService;
    private final NotificationService notificationService;
    private final FirebaseConfig firebaseConfig;

    public AdminService(
            RestaurantRepository restaurantRepository,
            RestaurantService restaurantService,
            VendorRepository vendorRepository,
            UserRepository userRepository,
            UserService userService,
            OrderRepository orderRepository,
            PaymentRepository paymentRepository,
            FeedbackRepository feedbackRepository,
            PlatformConfigRepository configRepository,
            AuditService auditService,
            NotificationService notificationService,
            FirebaseConfig firebaseConfig) {
        this.restaurantRepository = restaurantRepository;
        this.restaurantService = restaurantService;
        this.vendorRepository = vendorRepository;
        this.userRepository = userRepository;
        this.userService = userService;
        this.orderRepository = orderRepository;
        this.paymentRepository = paymentRepository;
        this.feedbackRepository = feedbackRepository;
        this.configRepository = configRepository;
        this.auditService = auditService;
        this.notificationService = notificationService;
        this.firebaseConfig = firebaseConfig;
    }

    public AdminOverviewDto getOverview() {
        long pending = restaurantRepository.findByStatusOrderByNameAsc(VendorStatus.PENDING).size();
        long approved = restaurantRepository.findByStatusOrderByNameAsc(VendorStatus.APPROVED).size();
        double rev = paymentRepository.findAll().stream()
                .filter(p -> p.getStatus() == PaymentStatus.VERIFIED_DEMO)
                .mapToDouble(p -> p.getAmountInr())
                .sum();
        long openComplaints = feedbackRepository.findAll().stream()
                .filter(f -> f.getType() == FeedbackType.COMPLAINT && "OPEN".equalsIgnoreCase(f.getStatus()))
                .count();
        return new AdminOverviewDto(
                pending,
                approved,
                restaurantRepository.count(),
                userRepository.count(),
                orderRepository.count(),
                Math.round(rev * 100.0) / 100.0,
                openComplaints,
                feedbackRepository.count(),
                firebaseConfig.isFirestoreReady()
        );
    }

    public List<RestaurantOwnerDto> listRestaurants(VendorStatus statusFilter) {
        List<Restaurant> list = statusFilter == null
                ? restaurantRepository.findAll()
                : restaurantRepository.findByStatusOrderByNameAsc(statusFilter);
        return list.stream().map(restaurantService::toOwnerDto).toList();
    }

    @Transactional
    public RestaurantOwnerDto approveRestaurant(Long restaurantId, UserPrincipal admin) {
        Restaurant r = restaurantService.getRequiredRestaurant(restaurantId);
        r.setStatus(VendorStatus.APPROVED);
        r.setRejectionReason(null);
        restaurantRepository.save(r);

        VendorProfile v = vendorRepository.findById(r.getVendorId()).orElse(null);
        if (v != null) {
            v.setStatus(VendorStatus.APPROVED);
            v.setRejectionReason(null);
            vendorRepository.save(v);
        }

        notificationService.send(r.getOwnerUid(), r.getId(), "VENDOR_APPROVED",
                "Restaurant Approved", r.getName() + " is now live on Food Spot!");
        auditService.record(admin.getUid(), Role.ADMIN.name(), "VENDOR_APPROVED",
                "RESTAURANT", r.getRestaurantCode(), "Approved " + r.getName());
        return restaurantService.toOwnerDto(r);
    }

    @Transactional
    public RestaurantOwnerDto rejectRestaurant(Long restaurantId, String reason, UserPrincipal admin) {
        Restaurant r = restaurantService.getRequiredRestaurant(restaurantId);
        String cleanReason = InputSanitizer.cleanText(reason);
        r.setStatus(VendorStatus.REJECTED);
        r.setRejectionReason(cleanReason);
        restaurantRepository.save(r);

        VendorProfile v = vendorRepository.findById(r.getVendorId()).orElse(null);
        if (v != null) {
            v.setStatus(VendorStatus.REJECTED);
            v.setRejectionReason(cleanReason);
            vendorRepository.save(v);
        }

        notificationService.send(r.getOwnerUid(), r.getId(), "VENDOR_REJECTED",
                "Registration Rejected", r.getName() + " was rejected: " + cleanReason);
        auditService.record(admin.getUid(), Role.ADMIN.name(), "VENDOR_REJECTED",
                "RESTAURANT", r.getRestaurantCode(), cleanReason);
        return restaurantService.toOwnerDto(r);
    }

    @Transactional
    public RestaurantOwnerDto toggleRestaurantSuspended(Long restaurantId, boolean active, UserPrincipal admin) {
        Restaurant r = restaurantService.getRequiredRestaurant(restaurantId);
        VendorStatus next = active ? VendorStatus.APPROVED : VendorStatus.SUSPENDED;
        r.setStatus(next);
        restaurantRepository.save(r);

        VendorProfile v = vendorRepository.findById(r.getVendorId()).orElse(null);
        if (v != null) {
            v.setStatus(next);
            vendorRepository.save(v);
        }
        auditService.record(admin.getUid(), Role.ADMIN.name(), active ? "VENDOR_REACTIVATED" : "VENDOR_SUSPENDED",
                "RESTAURANT", r.getRestaurantCode(), r.getName());
        return restaurantService.toOwnerDto(r);
    }

    public List<UserProfileDto> listUsers() {
        return userService.listAllUsers();
    }

    public UserProfileDto toggleUserActive(String targetUid, boolean active, UserPrincipal admin) {
        return userService.toggleActive(admin.getUid(), targetUid, active);
    }

    public List<OrderDto> listAllOrders() {
        return orderRepository.findAllByOrderByCreatedAtDesc().stream().map(OrderDto::from).toList();
    }

    public List<PaymentDto> listAllPayments() {
        return paymentRepository.findAllByOrderByCreatedAtDesc().stream()
                .map(p -> PaymentDto.from(p, null, false)).toList();
    }

    public List<AuditLog> listAuditLogs() {
        return auditService.recentLogs();
    }

    public List<FeedbackDto> listAllFeedback() {
        return feedbackRepository.findAllByOrderByCreatedAtDesc().stream().map(FeedbackDto::from).toList();
    }

    public List<FeedbackDto> listPublicFeedbackForRestaurant(Long restaurantId) {
        return feedbackRepository.findByRestaurantIdAndTypeOrderByCreatedAtDesc(restaurantId, FeedbackType.FEEDBACK)
                .stream().map(FeedbackDto::from).toList();
    }

    @Transactional
    public FeedbackDto submitFeedback(CreateFeedbackRequest req, UserPrincipal actor) {
        Restaurant r = restaurantService.getRequiredApprovedRestaurant(req.restaurantId());
        FeedbackEntry entry = new FeedbackEntry(
                r.getId(),
                r.getName(),
                actor.getUid(),
                actor.getFullName(),
                req.orderNumber() == null ? null : req.orderNumber().trim(),
                req.type(),
                req.rating(),
                InputSanitizer.cleanText(req.comment())
        );
        feedbackRepository.save(entry);
        if (req.type() == FeedbackType.COMPLAINT) {
            auditService.record(actor.getUid(), actor.getRole().name(), "COMPLAINT_SUBMITTED",
                    "RESTAURANT", r.getRestaurantCode(), "Complaint #" + entry.getId());
        }
        return FeedbackDto.from(entry);
    }

    @Transactional
    public FeedbackDto resolveFeedback(Long id, UserPrincipal admin) {
        FeedbackEntry f = feedbackRepository.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Feedback entry not found."));
        f.setStatus("RESOLVED");
        feedbackRepository.save(f);
        auditService.record(admin.getUid(), Role.ADMIN.name(), "FEEDBACK_RESOLVED",
                "FEEDBACK", String.valueOf(id), "Resolved " + f.getType());
        return FeedbackDto.from(f);
    }

    public PlatformConfig getConfig() {
        return configRepository.findById(1L).orElseGet(() -> configRepository.save(new PlatformConfig()));
    }

    @Transactional
    public PlatformConfig updateConfig(UpdatePlatformConfigRequest req, UserPrincipal admin) {
        PlatformConfig cfg = getConfig();
        cfg.setGstRate(req.gstRate());
        cfg.setMaxAdvanceOrderMinutes(req.maxAdvanceOrderMinutes());
        cfg.setDemoModeEnabled(req.demoModeEnabled());
        cfg.setSupportPhone(InputSanitizer.cleanText(req.supportPhone()));
        configRepository.save(cfg);
        auditService.record(admin.getUid(), Role.ADMIN.name(), "PLATFORM_CONFIG_UPDATED",
                "CONFIG", "1", "GST=" + req.gstRate() + ", MaxAdvanceMins=" + req.maxAdvanceOrderMinutes());
        return cfg;
    }
}
