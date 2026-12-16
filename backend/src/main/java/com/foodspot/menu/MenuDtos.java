package com.foodspot.menu;

import jakarta.validation.constraints.*;

public final class MenuDtos {

    private MenuDtos() {}

    public record MenuItemDto(
            Long id,
            Long restaurantId,
            Long vendorId,
            String category,
            String name,
            String description,
            double priceInr,
            int prepMinutes,
            boolean veg,
            boolean available,
            boolean todaySpecial,
            String imageBase64,
            String mediaLabel
    ) {
        public static MenuItemDto from(MenuItem m) {
            return new MenuItemDto(
                    m.getId(), m.getRestaurantId(), m.getVendorId(), m.getCategory(),
                    m.getName(), m.getDescription(), m.getPriceInr(), m.getPrepMinutes(),
                    m.isVeg(), m.isAvailable(), m.isTodaySpecial(), m.getImageBase64(), m.getMediaLabel()
            );
        }
    }

    public record SaveMenuItemRequest(
            @NotBlank(message = "Category is required") String category,
            @NotBlank(message = "Dish name is required") @Size(min = 2, max = 100) String name,
            String description,
            @Positive(message = "Price must be greater than zero") double priceInr,
            @Min(value = 1, message = "Cooking duration must be at least 1 minute")
            @Max(value = 180, message = "Cooking duration must be at most 180 minutes") int prepMinutes,
            boolean veg,
            boolean available,
            boolean todaySpecial,
            String imageBase64,
            String mediaLabel
    ) {}
}
