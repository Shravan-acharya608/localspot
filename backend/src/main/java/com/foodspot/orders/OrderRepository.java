package com.foodspot.orders;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface OrderRepository extends JpaRepository<OrderRecord, Long> {
    Optional<OrderRecord> findByOrderNumberIgnoreCase(String orderNumber);
    List<OrderRecord> findByCustomerUidOrderByCreatedAtDesc(String customerUid);
    List<OrderRecord> findByRestaurantIdOrderByCreatedAtDesc(Long restaurantId);
    List<OrderRecord> findAllByOrderByCreatedAtDesc();
}
