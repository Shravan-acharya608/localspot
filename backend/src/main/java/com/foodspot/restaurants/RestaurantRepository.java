package com.foodspot.restaurants;

import com.foodspot.vendors.VendorStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface RestaurantRepository extends JpaRepository<Restaurant, Long> {
    Optional<Restaurant> findByRestaurantCodeIgnoreCase(String restaurantCode);
    List<Restaurant> findByStatusOrderByNameAsc(VendorStatus status);
    List<Restaurant> findByStatusInOrderByCreatedAtDesc(List<VendorStatus> statuses);
    List<Restaurant> findByOwnerUidOrderByCreatedAtDesc(String ownerUid);
    boolean existsByRestaurantCodeIgnoreCase(String restaurantCode);
}
