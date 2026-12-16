package com.foodspot.users;

import com.foodspot.common.ApiException;
import com.foodspot.common.AuditService;
import com.foodspot.common.InputSanitizer;
import com.foodspot.users.UserDtos.ChangePasswordRequest;
import com.foodspot.users.UserDtos.UpdateProfileRequest;
import com.foodspot.users.UserDtos.UserProfileDto;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuditService auditService;

    public UserService(UserRepository userRepository, PasswordEncoder passwordEncoder, AuditService auditService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.auditService = auditService;
    }

    public UserAccount getRequiredByUid(String uid) {
        return userRepository.findByUid(uid)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "User account not found."));
    }

    public UserProfileDto getProfile(String uid) {
        return UserProfileDto.from(getRequiredByUid(uid));
    }

    @Transactional
    public UserProfileDto updateProfile(String uid, UpdateProfileRequest req) {
        UserAccount u = getRequiredByUid(uid);
        u.setFullName(InputSanitizer.cleanText(req.fullName()));
        u.setPhone(InputSanitizer.normalizePhone(req.phone()));
        userRepository.save(u);
        auditService.record(u.getUid(), u.getRole().name(), "PROFILE_UPDATED", "USER", u.getUid(), "Updated full name/phone");
        return UserProfileDto.from(u);
    }

    @Transactional
    public void changePassword(String uid, ChangePasswordRequest req) {
        UserAccount u = getRequiredByUid(uid);
        if (!passwordEncoder.matches(req.currentPassword(), u.getPasswordHash())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Current password does not match.");
        }
        u.setPasswordHash(passwordEncoder.encode(req.newPassword()));
        userRepository.save(u);
        auditService.record(u.getUid(), u.getRole().name(), "PASSWORD_CHANGED", "USER", u.getUid(), "User changed password");
    }

    public List<UserProfileDto> listAllUsers() {
        return userRepository.findAll().stream().map(UserProfileDto::from).toList();
    }

    @Transactional
    public UserProfileDto toggleActive(String adminUid, String targetUid, boolean active) {
        UserAccount target = getRequiredByUid(targetUid);
        if (target.getRole() == Role.ADMIN) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Admin accounts cannot be suspended.");
        }
        target.setActive(active);
        userRepository.save(target);
        auditService.record(adminUid, Role.ADMIN.name(), active ? "USER_REACTIVATED" : "USER_SUSPENDED",
                "USER", target.getUid(), "Target email: " + target.getEmail());
        return UserProfileDto.from(target);
    }
}
