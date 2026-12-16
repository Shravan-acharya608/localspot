package com.foodspot.users;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.Instant;

public final class UserDtos {

    private UserDtos() {}

    public record UserProfileDto(
            Long id,
            String uid,
            String fullName,
            String email,
            String phone,
            Role role,
            boolean active,
            Long assignedRestaurantId,
            Instant createdAt
    ) {
        public static UserProfileDto from(UserAccount u) {
            return new UserProfileDto(
                    u.getId(), u.getUid(), u.getFullName(), u.getEmail(),
                    u.getPhone(), u.getRole(), u.isActive(), u.getAssignedRestaurantId(), u.getCreatedAt()
            );
        }
    }

    public record UpdateProfileRequest(
            @NotBlank(message = "Full name is required") @Size(min = 2, max = 80) String fullName,
            @NotBlank(message = "Phone number is required") @Size(min = 8, max = 20) String phone
    ) {}

    public record ChangePasswordRequest(
            @NotBlank(message = "Current password is required") String currentPassword,
            @NotBlank(message = "New password is required") @Size(min = 6, max = 64) String newPassword
    ) {}
}
