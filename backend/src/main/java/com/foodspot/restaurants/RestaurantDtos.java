package com.foodspot.restaurants;

import com.foodspot.vendors.VendorStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.List;

public final class RestaurantDtos {

    private RestaurantDtos() {}

    public record RestaurantPublicDto(
            Long id,
            String restaurantCode,
            Long vendorId,
            String name,
            String vendorType,
            String cuisines,
            String address,
            String phone,
            String operatingHours,
            String description,
            String logoBase64,
            VendorStatus status,
            List<String> tables,
            String generalQrPayload,
            String universalTableQrPayload,
            String merchantUpiId,
            double averageRating,
            int feedbackCount
    ) {}

    public record RestaurantOwnerDto(
            Long id,
            String restaurantCode,
            Long vendorId,
            String ownerUid,
            String name,
            String vendorType,
            String cuisines,
            String address,
            String phone,
            String operatingHours,
            String description,
            String logoBase64,
            VendorStatus status,
            String rejectionReason,
            List<String> tables,
            String generalQrPayload,
            String universalTableQrPayload,
            String merchantUpiId,
            String accountHolderName,
            String maskedBankAccount,
            String ifscCode
    ) {}

    public record RegisterRestaurantRequest(
            @NotBlank(message = "Restaurant name is required") @Size(min = 2, max = 100) String name,
            @NotBlank(message = "Vendor type is required") String vendorType,
            @NotBlank(message = "Cuisines are required") String cuisines,
            @NotBlank(message = "Address is required") String address,
            @NotBlank(message = "Contact phone is required") String phone,
            String operatingHours,
            String description,
            String merchantUpiId,
            String tablesCsv
    ) {}

    public record UpdateRestaurantRequest(
            @NotBlank(message = "Restaurant name is required") String name,
            @NotBlank(message = "Vendor type is required") String vendorType,
            @NotBlank(message = "Cuisines are required") String cuisines,
            @NotBlank(message = "Address is required") String address,
            @NotBlank(message = "Phone is required") String phone,
            @NotBlank(message = "Operating hours are required") String operatingHours,
            String description,
            String logoBase64,
            String tablesCsv
    ) {}

    public record UpdatePayoutRequest(
            String merchantUpiId,
            String accountHolderName,
            String maskedBankAccount,
            String ifscCode
    ) {}

    public record AddTableRequest(
            @NotBlank(message = "Table number/label is required") String tableName
    ) {}

    public record CreateKitchenStaffRequest(
            @NotBlank(message = "Staff name is required") String fullName,
            @NotBlank(message = "Email is required") String email,
            @NotBlank(message = "Phone is required") String phone,
            @NotBlank(message = "Password is required") @Size(min = 6) String password
    ) {}
}
