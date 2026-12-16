package com.foodspot.vendors;

import com.foodspot.common.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

@Service
public class VendorService {

    private final VendorRepository vendorRepository;

    public VendorService(VendorRepository vendorRepository) {
        this.vendorRepository = vendorRepository;
    }

    public VendorProfile getRequiredVendor(Long vendorId) {
        return vendorRepository.findById(vendorId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Vendor not found."));
    }

    public void assertVendorOwnership(VendorProfile vendor, String actorUid, boolean isAdmin) {
        if (isAdmin) return;
        if (!vendor.getOwnerUid().equals(actorUid)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Vendor isolation check failed: you do not own this vendor.");
        }
    }

    public List<String> suggestUpiHandlesFromMobile(String rawPhone, String appChoice) {
        String digits = rawPhone == null ? "" : rawPhone.replaceAll("[^0-9]", "");
        if (digits.length() == 12 && digits.startsWith("91")) {
            digits = digits.substring(2);
        } else if (digits.length() == 11 && digits.startsWith("0")) {
            digits = digits.substring(1);
        }
        if (!digits.matches("^[6-9]\\d{9}$")) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Enter a valid 10-digit Indian mobile number starting with 6-9.");
        }
        String app = appChoice == null ? "AUTO" : appChoice.toUpperCase(Locale.ROOT);
        List<String> handles = new ArrayList<>();
        if (app.contains("PHONEPE") || "AUTO".equals(app)) {
            handles.add(digits + "@ybl");
            handles.add(digits + "@ibl");
            handles.add(digits + "@axl");
        }
        if (app.contains("GPAY") || app.contains("GOOGLE") || "AUTO".equals(app)) {
            handles.add(digits + "@okicici");
            handles.add(digits + "@oksbi");
            handles.add(digits + "@okhdfcbank");
            handles.add(digits + "@okaxis");
        }
        if (app.contains("PAYTM") || "AUTO".equals(app)) {
            handles.add(digits + "@ptsbi");
            handles.add(digits + "@pthdfc");
            handles.add(digits + "@paytm");
        }
        if (app.contains("BHIM") || "AUTO".equals(app)) {
            handles.add(digits + "@upi");
        }
        return handles;
    }
}
