package com.foodspot.vendors;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface VendorRepository extends JpaRepository<VendorProfile, Long> {
    Optional<VendorProfile> findByVendorCode(String vendorCode);
    List<VendorProfile> findByOwnerUid(String ownerUid);
    List<VendorProfile> findByStatus(VendorStatus status);
}
