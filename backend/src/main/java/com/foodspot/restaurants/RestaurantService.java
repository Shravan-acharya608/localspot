package com.foodspot.restaurants;

import com.foodspot.admin.FeedbackEntry;
import com.foodspot.admin.FeedbackRepository;
import com.foodspot.common.ApiException;
import com.foodspot.common.AuditService;
import com.foodspot.common.InputSanitizer;
import com.foodspot.menu.MenuItem;
import com.foodspot.menu.MenuItemRepository;
import com.foodspot.restaurants.RestaurantDtos.*;
import com.foodspot.security.UserPrincipal;
import com.foodspot.users.Role;
import com.foodspot.users.UserAccount;
import com.foodspot.users.UserDtos.UserProfileDto;
import com.foodspot.users.UserRepository;
import com.foodspot.vendors.VendorProfile;
import com.foodspot.vendors.VendorRepository;
import com.foodspot.vendors.VendorService;
import com.foodspot.vendors.VendorStatus;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Service
public class RestaurantService {

    private final RestaurantRepository restaurantRepository;
    private final VendorRepository vendorRepository;
    private final VendorService vendorService;
    private final MenuItemRepository menuItemRepository;
    private final FeedbackRepository feedbackRepository;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuditService auditService;

    public RestaurantService(
            RestaurantRepository restaurantRepository,
            VendorRepository vendorRepository,
            VendorService vendorService,
            MenuItemRepository menuItemRepository,
            FeedbackRepository feedbackRepository,
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            AuditService auditService) {
        this.restaurantRepository = restaurantRepository;
        this.vendorRepository = vendorRepository;
        this.vendorService = vendorService;
        this.menuItemRepository = menuItemRepository;
        this.feedbackRepository = feedbackRepository;
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.auditService = auditService;
    }

    public Restaurant getRequiredRestaurant(Long id) {
        return restaurantRepository.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Restaurant not found."));
    }

    public Restaurant getRequiredApprovedRestaurant(Long id) {
        Restaurant r = getRequiredRestaurant(id);
        if (r.getStatus() != VendorStatus.APPROVED) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Restaurant is not currently active/approved.");
        }
        return r;
    }

    public Restaurant getRequiredByCode(String code) {
        return restaurantRepository.findByRestaurantCodeIgnoreCase(code.trim())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Unknown restaurant identifier: " + code));
    }

    public void assertOwnerOrAdmin(Restaurant r, UserPrincipal actor) {
        if (actor.getRole() == Role.ADMIN) return;
        if (actor.getRole() != Role.OWNER || !r.getOwnerUid().equals(actor.getUid())) {
            throw new ApiException(HttpStatus.FORBIDDEN,
                    "Vendor isolation violation: you do not own restaurant '" + r.getName() + "'.");
        }
    }

    public List<RestaurantPublicDto> browseApproved(String query) {
        String q = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        List<Restaurant> approved = restaurantRepository.findByStatusOrderByNameAsc(VendorStatus.APPROVED);
        List<RestaurantPublicDto> results = new ArrayList<>();
        for (Restaurant r : approved) {
            if (!q.isEmpty()) {
                boolean matchesRest = r.getName().toLowerCase(Locale.ROOT).contains(q)
                        || r.getCuisines().toLowerCase(Locale.ROOT).contains(q)
                        || r.getAddress().toLowerCase(Locale.ROOT).contains(q);
                boolean matchesDish = menuItemRepository.findByRestaurantIdAndAvailableTrueOrderByCategoryAscNameAsc(r.getId())
                        .stream().anyMatch(d -> d.getName().toLowerCase(Locale.ROOT).contains(q)
                                || d.getCategory().toLowerCase(Locale.ROOT).contains(q));
                if (!matchesRest && !matchesDish) {
                    continue;
                }
            }
            results.add(toPublicDto(r));
        }
        return results;
    }

    public RestaurantPublicDto getPublicDetail(Long id) {
        return toPublicDto(getRequiredApprovedRestaurant(id));
    }

    public RestaurantPublicDto getPublicDetailByCode(String code) {
        Restaurant r = getRequiredByCode(code);
        if (r.getStatus() != VendorStatus.APPROVED) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Restaurant '" + r.getName() + "' is not currently approved.");
        }
        return toPublicDto(r);
    }

    public List<MenuItem> searchDishesAcrossApproved(String query) {
        String q = query == null ? "" : query.trim();
        if (q.isEmpty()) return List.of();
        Set<Long> approvedIds = new HashSet<>();
        for (Restaurant r : restaurantRepository.findByStatusOrderByNameAsc(VendorStatus.APPROVED)) {
            approvedIds.add(r.getId());
        }
        return menuItemRepository.findByNameContainingIgnoreCaseAndAvailableTrue(q)
                .stream()
                .filter(m -> approvedIds.contains(m.getRestaurantId()))
                .toList();
    }

    public List<RestaurantOwnerDto> getOwnerRestaurants(UserPrincipal actor) {
        List<Restaurant> list = actor.getRole() == Role.ADMIN
                ? restaurantRepository.findAll()
                : restaurantRepository.findByOwnerUidOrderByCreatedAtDesc(actor.getUid());
        return list.stream().map(this::toOwnerDto).toList();
    }

    @Transactional
    public RestaurantOwnerDto registerRestaurant(UserPrincipal actor, RegisterRestaurantRequest req) {
        if (actor.getRole() != Role.OWNER && actor.getRole() != Role.ADMIN) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Only Restaurant Owner accounts can register venues.");
        }
        String cleanName = InputSanitizer.cleanText(req.name());
        String baseSlug = InputSanitizer.slugify(cleanName, "vendor");
        String code = baseSlug;
        int suffix = 2;
        while (restaurantRepository.existsByRestaurantCodeIgnoreCase(code)) {
            code = baseSlug + "-" + suffix++;
        }

        String vendorCode = "VND-" + code.toUpperCase(Locale.ROOT);
        VendorProfile vendor = new VendorProfile(
                vendorCode,
                actor.getId(),
                actor.getUid(),
                cleanName,
                InputSanitizer.normalizePhone(req.phone())
        );
        if (req.merchantUpiId() != null && !req.merchantUpiId().isBlank()) {
            vendor.setMerchantUpiId(req.merchantUpiId().trim());
        }
        vendor.setStatus(VendorStatus.PENDING);
        vendorRepository.save(vendor);

        Restaurant restaurant = new Restaurant(
                code,
                vendor.getId(),
                actor.getUid(),
                cleanName,
                InputSanitizer.cleanText(req.vendorType()),
                InputSanitizer.cleanText(req.cuisines()),
                InputSanitizer.cleanText(req.address()),
                InputSanitizer.normalizePhone(req.phone()),
                req.operatingHours() == null || req.operatingHours().isBlank() ? "08:00 AM - 10:30 PM" : req.operatingHours().trim(),
                req.description() == null || req.description().isBlank()
                        ? "Fresh local dishes with advance ordering and table QR service on Food Spot."
                        : req.description().trim(),
                VendorStatus.PENDING
        );
        if (req.tablesCsv() != null && !req.tablesCsv().isBlank()) {
            restaurant.setTablesCsv(req.tablesCsv().trim());
        }
        restaurantRepository.save(restaurant);

        auditService.record(actor.getUid(), actor.getRole().name(), "RESTAURANT_REGISTERED",
                "RESTAURANT", restaurant.getRestaurantCode(), "Submitted pending vendor approval: " + cleanName);
        return toOwnerDto(restaurant);
    }

    @Transactional
    public RestaurantOwnerDto updateRestaurant(Long id, UserPrincipal actor, UpdateRestaurantRequest req) {
        Restaurant r = getRequiredRestaurant(id);
        assertOwnerOrAdmin(r, actor);

        r.setName(InputSanitizer.cleanText(req.name()));
        r.setVendorType(InputSanitizer.cleanText(req.vendorType()));
        r.setCuisines(InputSanitizer.cleanText(req.cuisines()));
        r.setAddress(InputSanitizer.cleanText(req.address()));
        r.setPhone(InputSanitizer.normalizePhone(req.phone()));
        r.setOperatingHours(InputSanitizer.cleanText(req.operatingHours()));
        if (req.description() != null) {
            r.setDescription(InputSanitizer.cleanText(req.description()));
        }
        if (req.logoBase64() != null && !req.logoBase64().isBlank()) {
            r.setLogoBase64(req.logoBase64().trim());
        }
        if (req.tablesCsv() != null && !req.tablesCsv().isBlank()) {
            r.setTablesCsv(req.tablesCsv().trim());
        }
        restaurantRepository.save(r);

        VendorProfile v = vendorService.getRequiredVendor(r.getVendorId());
        v.setBusinessName(r.getName());
        v.setPhone(r.getPhone());
        vendorRepository.save(v);

        auditService.record(actor.getUid(), actor.getRole().name(), "RESTAURANT_UPDATED",
                "RESTAURANT", r.getRestaurantCode(), "Updated restaurant profile");
        return toOwnerDto(r);
    }

    @Transactional
    public RestaurantOwnerDto updatePayout(Long id, UserPrincipal actor, UpdatePayoutRequest req) {
        Restaurant r = getRequiredRestaurant(id);
        assertOwnerOrAdmin(r, actor);

        VendorProfile v = vendorService.getRequiredVendor(r.getVendorId());
        v.setMerchantUpiId(req.merchantUpiId() == null ? "" : req.merchantUpiId().trim());
        v.setAccountHolderName(req.accountHolderName() == null ? "" : InputSanitizer.cleanText(req.accountHolderName()));
        v.setMaskedBankAccount(req.maskedBankAccount() == null ? "" : InputSanitizer.cleanText(req.maskedBankAccount()));
        v.setIfscCode(req.ifscCode() == null ? "" : req.ifscCode().trim().toUpperCase(Locale.ROOT));
        vendorRepository.save(v);

        auditService.record(actor.getUid(), actor.getRole().name(), "PAYOUT_CONFIG_UPDATED",
                "VENDOR", v.getVendorCode(), "Updated merchant UPI/bank settlement profile");
        return toOwnerDto(r);
    }

    @Transactional
    public RestaurantOwnerDto addTable(Long id, UserPrincipal actor, String tableName) {
        Restaurant r = getRequiredRestaurant(id);
        assertOwnerOrAdmin(r, actor);
        String clean = InputSanitizer.cleanText(tableName).replace(",", "");
        if (clean.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Table number cannot be empty.");
        }
        List<String> current = new ArrayList<>(r.getTablesList());
        if (!current.contains(clean)) {
            current.add(clean);
            r.setTablesCsv(String.join(",", current));
            restaurantRepository.save(r);
        }
        return toOwnerDto(r);
    }

    @Transactional
    public UserProfileDto createKitchenStaff(Long restaurantId, UserPrincipal actor, CreateKitchenStaffRequest req) {
        Restaurant r = getRequiredRestaurant(restaurantId);
        assertOwnerOrAdmin(r, actor);
        String email = InputSanitizer.normalizeEmail(req.email());
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new ApiException(HttpStatus.CONFLICT, "An account with this email already exists.");
        }
        UserAccount staff = new UserAccount(
                "u_kit_" + UUID.randomUUID().toString().substring(0, 8),
                InputSanitizer.cleanText(req.fullName()),
                email,
                InputSanitizer.normalizePhone(req.phone()),
                passwordEncoder.encode(req.password()),
                Role.KITCHEN_STAFF
        );
        staff.setAssignedRestaurantId(r.getId());
        userRepository.save(staff);

        auditService.record(actor.getUid(), actor.getRole().name(), "KITCHEN_STAFF_CREATED",
                "USER", staff.getUid(), "Assigned to restaurant " + r.getRestaurantCode());
        return UserProfileDto.from(staff);
    }

    public RestaurantPublicDto toPublicDto(Restaurant r) {
        VendorProfile v = vendorRepository.findById(r.getVendorId()).orElse(null);
        List<FeedbackEntry> feedbacks = feedbackRepository.findByRestaurantIdAndTypeOrderByCreatedAtDesc(
                r.getId(), FeedbackEntry.FeedbackType.FEEDBACK);
        double avg = feedbacks.isEmpty() ? 0.0
                : Math.round(feedbacks.stream().mapToInt(f -> f.getRating()).average().orElse(0.0) * 10.0) / 10.0;
        return new RestaurantPublicDto(
                r.getId(), r.getRestaurantCode(), r.getVendorId(), r.getName(),
                r.getVendorType(), r.getCuisines(), r.getAddress(), r.getPhone(),
                r.getOperatingHours(), r.getDescription(), r.getLogoBase64(),
                r.getStatus(), r.getTablesList(),
                r.getGeneralQrPayload(), r.getUniversalTableQrPayload(),
                v != null ? v.getMerchantUpiId() : "",
                avg, feedbacks.size()
        );
    }

    public RestaurantOwnerDto toOwnerDto(Restaurant r) {
        VendorProfile v = vendorRepository.findById(r.getVendorId()).orElse(null);
        return new RestaurantOwnerDto(
                r.getId(), r.getRestaurantCode(), r.getVendorId(), r.getOwnerUid(), r.getName(),
                r.getVendorType(), r.getCuisines(), r.getAddress(), r.getPhone(),
                r.getOperatingHours(), r.getDescription(), r.getLogoBase64(),
                r.getStatus(), r.getRejectionReason(), r.getTablesList(),
                r.getGeneralQrPayload(), r.getUniversalTableQrPayload(),
                v != null ? v.getMerchantUpiId() : "",
                v != null ? v.getAccountHolderName() : "",
                v != null ? v.getMaskedBankAccount() : "",
                v != null ? v.getIfscCode() : ""
        );
    }
}
