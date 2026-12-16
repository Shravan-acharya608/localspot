package com.foodspot.payments;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface PaymentRepository extends JpaRepository<PaymentRecord, Long> {
    Optional<PaymentRecord> findByPaymentRef(String paymentRef);
    Optional<PaymentRecord> findByIdempotencyKey(String idempotencyKey);
    List<PaymentRecord> findByOrderIdOrderByCreatedAtDesc(Long orderId);
    List<PaymentRecord> findByCustomerUidOrderByCreatedAtDesc(String customerUid);
    List<PaymentRecord> findAllByOrderByCreatedAtDesc();
}
