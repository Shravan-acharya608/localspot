package com.foodspot.auth;

import com.foodspot.users.Role;
import com.foodspot.users.UserDtos.UserProfileDto;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public final class AuthDtos {

    private AuthDtos() {}

    public record RegisterRequest(
            @NotBlank(message = "Full name is required") @Size(min = 2, max = 80) String fullName,
            @NotBlank(message = "Email is required") @Email(message = "Valid email required") String email,
            @NotBlank(message = "Phone is required") @Size(min = 8, max = 20) String phone,
            @NotBlank(message = "Password is required") @Size(min = 6, max = 64) String password,
            @NotNull(message = "Role is required") Role role
    ) {}

    public record LoginRequest(
            @NotBlank(message = "Email is required") String email,
            @NotBlank(message = "Password is required") String password
    ) {}

    public record ForgotPasswordRequest(
            @NotBlank(message = "Email is required") @Email(message = "Valid email required") String email
    ) {}

    public record ResetPasswordRequest(
            @NotBlank(message = "Email is required") @Email(message = "Valid email required") String email,
            @NotBlank(message = "Reset code is required") String resetCode,
            @NotBlank(message = "New password is required") @Size(min = 6, max = 64) String newPassword
    ) {}

    public record AuthResponse(
            String token,
            UserProfileDto user
    ) {}

    public record DemoAccountDto(
            String label,
            String email,
            String demoPassword,
            Role role,
            String notes
    ) {}

    public record ForgotPasswordDemoResponse(
            String email,
            String demoResetCode,
            String notice
    ) {}
}
