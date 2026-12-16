package com.foodspot.users;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface UserRepository extends JpaRepository<UserAccount, Long> {
    Optional<UserAccount> findByEmailIgnoreCase(String email);
    Optional<UserAccount> findByUid(String uid);
    boolean existsByEmailIgnoreCase(String email);
    List<UserAccount> findByRole(Role role);
    List<UserAccount> findByAssignedRestaurantId(Long restaurantId);
}
