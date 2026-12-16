package com.foodspot.restaurants;

import com.foodspot.common.ApiResponse;
import com.foodspot.menu.MenuDtos.MenuItemDto;
import com.foodspot.restaurants.RestaurantDtos.RestaurantPublicDto;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
public class PublicRestaurantController {

    private final RestaurantService restaurantService;

    public PublicRestaurantController(RestaurantService restaurantService) {
        this.restaurantService = restaurantService;
    }

    @GetMapping("/")
    public ApiResponse<Map<String, Object>> apiRoot() {
        return ApiResponse.ok("Food Spot Java Backend is running", Map.of(
                "application", "Food Spot REST API",
                "mode", "LOCAL_DEMO",
                "frontend", "Native JavaFX Desktop App (run-desktop.bat / run-foodspot.bat)",
                "healthEndpoint", "/actuator/health",
                "publicRestaurantsEndpoint", "/api/public/restaurants"
        ));
    }

    @GetMapping("/api/public/restaurants")
    public ApiResponse<List<RestaurantPublicDto>> listApproved(@RequestParam(required = false) String q) {
        return ApiResponse.ok("Approved restaurants", restaurantService.browseApproved(q));
    }

    @GetMapping("/api/public/restaurants/{id}")
    public ApiResponse<RestaurantPublicDto> getRestaurant(@PathVariable Long id) {
        return ApiResponse.ok("Restaurant details", restaurantService.getPublicDetail(id));
    }

    @GetMapping("/api/public/restaurants/by-code/{code}")
    public ApiResponse<RestaurantPublicDto> getByCode(@PathVariable String code) {
        return ApiResponse.ok("Restaurant details", restaurantService.getPublicDetailByCode(code));
    }

    @GetMapping("/api/public/dishes/search")
    public ApiResponse<List<MenuItemDto>> searchDishes(@RequestParam String q) {
        List<MenuItemDto> list = restaurantService.searchDishesAcrossApproved(q)
                .stream().map(MenuItemDto::from).toList();
        return ApiResponse.ok("Matching dishes", list);
    }
}
