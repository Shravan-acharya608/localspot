package com.foodspot.menu;

import com.foodspot.common.ApiException;
import com.foodspot.common.AuditService;
import com.foodspot.common.InputSanitizer;
import com.foodspot.menu.MenuDtos.MenuItemDto;
import com.foodspot.menu.MenuDtos.SaveMenuItemRequest;
import com.foodspot.restaurants.Restaurant;
import com.foodspot.restaurants.RestaurantService;
import com.foodspot.security.UserPrincipal;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class MenuService {

    private final MenuItemRepository menuItemRepository;
    private final RestaurantService restaurantService;
    private final AuditService auditService;

    public MenuService(
            MenuItemRepository menuItemRepository,
            RestaurantService restaurantService,
            AuditService auditService) {
        this.menuItemRepository = menuItemRepository;
        this.restaurantService = restaurantService;
        this.auditService = auditService;
    }

    public List<MenuItemDto> getPublicMenu(Long restaurantId) {
        restaurantService.getRequiredApprovedRestaurant(restaurantId);
        return menuItemRepository.findByRestaurantIdOrderByCategoryAscNameAsc(restaurantId)
                .stream().map(MenuItemDto::from).toList();
    }

    public List<MenuItemDto> getOwnerMenu(Long restaurantId, UserPrincipal actor) {
        Restaurant r = restaurantService.getRequiredRestaurant(restaurantId);
        restaurantService.assertOwnerOrAdmin(r, actor);
        return menuItemRepository.findByRestaurantIdOrderByCategoryAscNameAsc(restaurantId)
                .stream().map(MenuItemDto::from).toList();
    }

    @Transactional
    public MenuItemDto addDish(Long restaurantId, UserPrincipal actor, SaveMenuItemRequest req) {
        Restaurant r = restaurantService.getRequiredRestaurant(restaurantId);
        restaurantService.assertOwnerOrAdmin(r, actor);

        MenuItem item = new MenuItem(
                r.getId(),
                r.getVendorId(),
                InputSanitizer.cleanText(req.category()),
                InputSanitizer.cleanText(req.name()),
                req.description() == null ? "" : InputSanitizer.cleanText(req.description()),
                Math.round(req.priceInr() * 100.0) / 100.0,
                req.prepMinutes(),
                req.veg(),
                req.todaySpecial(),
                req.mediaLabel() == null || req.mediaLabel().isBlank() ? "Fresh Kitchen Dish" : req.mediaLabel().trim()
        );
        item.setAvailable(req.available());
        if (req.imageBase64() != null && !req.imageBase64().isBlank()) {
            item.setImageBase64(req.imageBase64().trim());
        }
        menuItemRepository.save(item);
        auditService.record(actor.getUid(), actor.getRole().name(), "DISH_ADDED",
                "MENU_ITEM", String.valueOf(item.getId()), r.getName() + ": " + item.getName());
        return MenuItemDto.from(item);
    }

    @Transactional
    public MenuItemDto updateDish(Long itemId, UserPrincipal actor, SaveMenuItemRequest req) {
        MenuItem item = menuItemRepository.findById(itemId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Menu item not found."));
        Restaurant r = restaurantService.getRequiredRestaurant(item.getRestaurantId());
        restaurantService.assertOwnerOrAdmin(r, actor);

        item.setCategory(InputSanitizer.cleanText(req.category()));
        item.setName(InputSanitizer.cleanText(req.name()));
        item.setDescription(req.description() == null ? "" : InputSanitizer.cleanText(req.description()));
        item.setPriceInr(Math.round(req.priceInr() * 100.0) / 100.0);
        item.setPrepMinutes(req.prepMinutes());
        item.setVeg(req.veg());
        item.setAvailable(req.available());
        item.setTodaySpecial(req.todaySpecial());
        if (req.mediaLabel() != null && !req.mediaLabel().isBlank()) {
            item.setMediaLabel(req.mediaLabel().trim());
        }
        if (req.imageBase64() != null && !req.imageBase64().isBlank()) {
            item.setImageBase64(req.imageBase64().trim());
        }
        menuItemRepository.save(item);
        return MenuItemDto.from(item);
    }

    @Transactional
    public MenuItemDto toggleAvailability(Long itemId, UserPrincipal actor) {
        MenuItem item = menuItemRepository.findById(itemId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Menu item not found."));
        Restaurant r = restaurantService.getRequiredRestaurant(item.getRestaurantId());
        restaurantService.assertOwnerOrAdmin(r, actor);
        item.setAvailable(!item.isAvailable());
        menuItemRepository.save(item);
        return MenuItemDto.from(item);
    }

    @Transactional
    public void deleteDish(Long itemId, UserPrincipal actor) {
        MenuItem item = menuItemRepository.findById(itemId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Menu item not found."));
        Restaurant r = restaurantService.getRequiredRestaurant(item.getRestaurantId());
        restaurantService.assertOwnerOrAdmin(r, actor);
        menuItemRepository.delete(item);
        auditService.record(actor.getUid(), actor.getRole().name(), "DISH_DELETED",
                "MENU_ITEM", String.valueOf(itemId), "Removed " + item.getName());
    }
}
