package com.foodspot.restaurants;

import com.foodspot.common.ApiResponse;
import com.foodspot.restaurants.RestaurantDtos.*;
import com.foodspot.security.UserPrincipal;
import com.foodspot.users.UserDtos.UserProfileDto;
import com.foodspot.vendors.VendorService;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/owner")
public class OwnerRestaurantController {

    private final RestaurantService restaurantService;
    private final VendorService vendorService;

    public OwnerRestaurantController(RestaurantService restaurantService, VendorService vendorService) {
        this.restaurantService = restaurantService;
        this.vendorService = vendorService;
    }

    @GetMapping("/restaurants")
    public ApiResponse<List<RestaurantOwnerDto>> myRestaurants(@AuthenticationPrincipal UserPrincipal actor) {
        return ApiResponse.ok("Owner restaurants", restaurantService.getOwnerRestaurants(actor));
    }

    @PostMapping("/restaurants")
    public ApiResponse<RestaurantOwnerDto> registerRestaurant(
            @AuthenticationPrincipal UserPrincipal actor,
            @Valid @RequestBody RegisterRestaurantRequest request) {
        return ApiResponse.ok("Restaurant submitted for Admin approval", restaurantService.registerRestaurant(actor, request));
    }

    @PutMapping("/restaurants/{id}")
    public ApiResponse<RestaurantOwnerDto> updateRestaurant(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal actor,
            @Valid @RequestBody UpdateRestaurantRequest request) {
        return ApiResponse.ok("Restaurant profile updated", restaurantService.updateRestaurant(id, actor, request));
    }

    @PutMapping("/restaurants/{id}/payout")
    public ApiResponse<RestaurantOwnerDto> updatePayout(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal actor,
            @RequestBody UpdatePayoutRequest request) {
        return ApiResponse.ok("Payout settings saved", restaurantService.updatePayout(id, actor, request));
    }

    @PostMapping("/restaurants/{id}/tables")
    public ApiResponse<RestaurantOwnerDto> addTable(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal actor,
            @Valid @RequestBody AddTableRequest request) {
        return ApiResponse.ok("Table added", restaurantService.addTable(id, actor, request.tableName()));
    }

    @PostMapping("/restaurants/{id}/kitchen-staff")
    public ApiResponse<UserProfileDto> createKitchenStaff(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal actor,
            @Valid @RequestBody CreateKitchenStaffRequest request) {
        return ApiResponse.ok("Kitchen staff account created", restaurantService.createKitchenStaff(id, actor, request));
    }

    @GetMapping("/upi-lookup")
    public ApiResponse<List<String>> lookupUpiHandles(
            @RequestParam String phone,
            @RequestParam(defaultValue = "AUTO") String app) {
        return ApiResponse.ok("Suggested UPI handles", vendorService.suggestUpiHandlesFromMobile(phone, app));
    }
}
