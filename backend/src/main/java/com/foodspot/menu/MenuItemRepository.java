package com.foodspot.menu;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface MenuItemRepository extends JpaRepository<MenuItem, Long> {
    List<MenuItem> findByRestaurantIdOrderByCategoryAscNameAsc(Long restaurantId);
    List<MenuItem> findByRestaurantIdAndAvailableTrueOrderByCategoryAscNameAsc(Long restaurantId);
    List<MenuItem> findByNameContainingIgnoreCaseAndAvailableTrue(String query);
}
