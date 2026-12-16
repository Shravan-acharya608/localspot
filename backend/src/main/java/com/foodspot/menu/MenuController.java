package com.foodspot.menu;

import com.foodspot.common.ApiResponse;
import com.foodspot.menu.MenuDtos.MenuItemDto;
import com.foodspot.menu.MenuDtos.SaveMenuItemRequest;
import com.foodspot.security.UserPrincipal;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
public class MenuController {

    private final MenuService menuService;

    public MenuController(MenuService menuService) {
        this.menuService = menuService;
    }

    @GetMapping("/api/public/restaurants/{restaurantId}/menu")
    public ApiResponse<List<MenuItemDto>> publicMenu(@PathVariable Long restaurantId) {
        return ApiResponse.ok("Menu loaded", menuService.getPublicMenu(restaurantId));
    }

    @GetMapping("/api/owner/restaurants/{restaurantId}/menu")
    public ApiResponse<List<MenuItemDto>> ownerMenu(
            @PathVariable Long restaurantId,
            @AuthenticationPrincipal UserPrincipal actor) {
        return ApiResponse.ok("Owner menu loaded", menuService.getOwnerMenu(restaurantId, actor));
    }

    @PostMapping("/api/owner/restaurants/{restaurantId}/menu")
    public ApiResponse<MenuItemDto> addDish(
            @PathVariable Long restaurantId,
            @AuthenticationPrincipal UserPrincipal actor,
            @Valid @RequestBody SaveMenuItemRequest request) {
        return ApiResponse.ok("Dish added", menuService.addDish(restaurantId, actor, request));
    }

    @PutMapping("/api/owner/menu/{itemId}")
    public ApiResponse<MenuItemDto> updateDish(
            @PathVariable Long itemId,
            @AuthenticationPrincipal UserPrincipal actor,
            @Valid @RequestBody SaveMenuItemRequest request) {
        return ApiResponse.ok("Dish updated", menuService.updateDish(itemId, actor, request));
    }

    @PatchMapping("/api/owner/menu/{itemId}/availability")
    public ApiResponse<MenuItemDto> toggleAvailability(
            @PathVariable Long itemId,
            @AuthenticationPrincipal UserPrincipal actor) {
        return ApiResponse.ok("Availability updated", menuService.toggleAvailability(itemId, actor));
    }

    @DeleteMapping("/api/owner/menu/{itemId}")
    public ApiResponse<Void> deleteDish(
            @PathVariable Long itemId,
            @AuthenticationPrincipal UserPrincipal actor) {
        menuService.deleteDish(itemId, actor);
        return ApiResponse.ok("Dish removed", null);
    }
}
