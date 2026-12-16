package com.foodspot.auth;

import com.foodspot.auth.AuthDtos.*;
import com.foodspot.common.ApiResponse;
import com.foodspot.security.UserPrincipal;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/register")
    public ApiResponse<AuthResponse> register(@Valid @RequestBody RegisterRequest request) {
        return ApiResponse.ok("Account created", authService.register(request));
    }

    @PostMapping("/login")
    public ApiResponse<AuthResponse> login(@Valid @RequestBody LoginRequest request) {
        return ApiResponse.ok("Signed in", authService.login(request));
    }

    @PostMapping("/logout")
    public ApiResponse<Void> logout(@AuthenticationPrincipal UserPrincipal principal) {
        if (principal != null) {
            authService.logout(principal.getUid(), principal.getRole().name());
        }
        return ApiResponse.ok("Signed out", null);
    }

    @PostMapping("/forgot-password")
    public ApiResponse<ForgotPasswordDemoResponse> forgotPassword(@Valid @RequestBody ForgotPasswordRequest request) {
        return ApiResponse.ok("Reset code generated", authService.forgotPassword(request));
    }

    @PostMapping("/reset-password")
    public ApiResponse<Void> resetPassword(@Valid @RequestBody ResetPasswordRequest request) {
        authService.resetPassword(request);
        return ApiResponse.ok("Password reset complete", null);
    }

    @GetMapping("/demo-accounts")
    public ApiResponse<List<DemoAccountDto>> demoAccounts() {
        return ApiResponse.ok("Demo accounts", authService.listDemoAccounts());
    }
}
