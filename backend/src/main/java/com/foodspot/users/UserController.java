package com.foodspot.users;

import com.foodspot.common.ApiResponse;
import com.foodspot.security.UserPrincipal;
import com.foodspot.users.UserDtos.ChangePasswordRequest;
import com.foodspot.users.UserDtos.UpdateProfileRequest;
import com.foodspot.users.UserDtos.UserProfileDto;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/users")
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping("/me")
    public ApiResponse<UserProfileDto> me(@AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.ok("Profile loaded", userService.getProfile(principal.getUid()));
    }

    @PutMapping("/me")
    public ApiResponse<UserProfileDto> updateMe(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody UpdateProfileRequest request) {
        return ApiResponse.ok("Profile updated", userService.updateProfile(principal.getUid(), request));
    }

    @PostMapping("/me/change-password")
    public ApiResponse<Void> changePassword(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody ChangePasswordRequest request) {
        userService.changePassword(principal.getUid(), request);
        return ApiResponse.ok("Password changed successfully", null);
    }
}
