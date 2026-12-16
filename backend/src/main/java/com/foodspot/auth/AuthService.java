package com.foodspot.auth;

import com.foodspot.auth.AuthDtos.*;
import com.foodspot.common.ApiException;
import com.foodspot.common.AuditService;
import com.foodspot.common.InputSanitizer;
import com.foodspot.security.JwtService;
import com.foodspot.users.Role;
import com.foodspot.users.UserAccount;
import com.foodspot.users.UserDtos.UserProfileDto;
import com.foodspot.users.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
public class AuthService {

    private static final SecureRandom RANDOM = new SecureRandom();

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final AuditService auditService;

    public AuthService(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            JwtService jwtService,
            AuditService auditService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.auditService = auditService;
    }

    @Transactional
    public AuthResponse register(RegisterRequest req) {
        if (req.role() == Role.ADMIN || req.role() == Role.KITCHEN_STAFF) {
            throw new ApiException(HttpStatus.FORBIDDEN,
                    "Self-registration is restricted to Customer or Restaurant Owner accounts.");
        }
        String email = InputSanitizer.normalizeEmail(req.email());
        Optional<UserAccount> existing = userRepository.findByEmailIgnoreCase(email);
        if (existing.isPresent()) {
            UserAccount ex = existing.get();
            if (ex.getRole() != req.role()) {
                throw new ApiException(HttpStatus.CONFLICT,
                        "Exclusive Role Rule: this email is already registered as "
                                + ex.getRole().getDisplayName() + " and cannot hold a second role.");
            }
            throw new ApiException(HttpStatus.CONFLICT, "An account with this email already exists.");
        }

        String uid = "u_" + UUID.randomUUID().toString().substring(0, 10);
        UserAccount created = new UserAccount(
                uid,
                InputSanitizer.cleanText(req.fullName()),
                email,
                InputSanitizer.normalizePhone(req.phone()),
                passwordEncoder.encode(req.password()),
                req.role()
        );
        userRepository.save(created);
        auditService.record(created.getUid(), created.getRole().name(), "USER_REGISTERED",
                "USER", created.getUid(), "Registered exclusive role " + created.getRole());

        String token = jwtService.generateToken(created);
        return new AuthResponse(token, UserProfileDto.from(created));
    }

    public AuthResponse login(LoginRequest req) {
        String email = InputSanitizer.normalizeEmail(req.email());
        UserAccount user = userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Invalid email or password."));

        if (!user.isActive()) {
            throw new ApiException(HttpStatus.FORBIDDEN,
                    "Your account has been suspended by Platform Admin. Please contact support.");
        }
        if (!passwordEncoder.matches(req.password(), user.getPasswordHash())) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Invalid email or password.");
        }

        auditService.record(user.getUid(), user.getRole().name(), "USER_LOGIN",
                "USER", user.getUid(), "Authenticated via local JWT");
        return new AuthResponse(jwtService.generateToken(user), UserProfileDto.from(user));
    }

    public void logout(String uid, String role) {
        if (uid != null && !uid.isBlank()) {
            auditService.record(uid, role, "USER_LOGOUT", "USER", uid, "Session signed out");
        }
    }

    @Transactional
    public ForgotPasswordDemoResponse forgotPassword(ForgotPasswordRequest req) {
        String email = InputSanitizer.normalizeEmail(req.email());
        UserAccount user = userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "No account found with that email."));

        String code = String.format("%06d", RANDOM.nextInt(1_000_000));
        user.setResetCode(code);
        user.setResetCodeExpiresAt(Instant.now().plusSeconds(900));
        userRepository.save(user);
        auditService.record(user.getUid(), user.getRole().name(), "PASSWORD_RESET_REQUESTED",
                "USER", user.getUid(), "Generated local demo reset code");

        return new ForgotPasswordDemoResponse(
                user.getEmail(),
                code,
                "LOCAL DEMO MODE: No email server configured. Use this reset code within 15 minutes."
        );
    }

    @Transactional
    public void resetPassword(ResetPasswordRequest req) {
        String email = InputSanitizer.normalizeEmail(req.email());
        UserAccount user = userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Account not found."));

        if (user.getResetCode() == null || user.getResetCodeExpiresAt() == null
                || user.getResetCodeExpiresAt().isBefore(Instant.now())
                || !user.getResetCode().equals(req.resetCode().trim())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid or expired reset code.");
        }

        user.setPasswordHash(passwordEncoder.encode(req.newPassword()));
        user.setResetCode(null);
        user.setResetCodeExpiresAt(null);
        userRepository.save(user);
        auditService.record(user.getUid(), user.getRole().name(), "PASSWORD_RESET_COMPLETED",
                "USER", user.getUid(), "Password updated via reset flow");
    }

    public List<DemoAccountDto> listDemoAccounts() {
        return List.of(
                new DemoAccountDto("Customer (Riya Sharma)", "riya@foodspot.demo", "Demo@123", Role.CUSTOMER, "Browse, preorder, QR table dine-in & chatbot"),
                new DemoAccountDto("Owner — Vendor A (Ramesh Kumar)", "ramesh@foodspot.demo", "Demo@123", Role.OWNER, "Spice Garden (Masala Dosa, Idli, Meals, Biryani)"),
                new DemoAccountDto("Owner — Vendor B (Salim Khan)", "salim@foodspot.demo", "Demo@123", Role.OWNER, "Coastal Biryani Corner (Chicken Biryani, Fried Rice, Parotta)"),
                new DemoAccountDto("Kitchen Staff (Karthik Chef)", "kitchen@foodspot.demo", "Demo@123", Role.KITCHEN_STAFF, "Assigned to Spice Garden hands-free prep display"),
                new DemoAccountDto("Platform Admin (Shravan Admin)", "admin@foodspot.demo", "Admin@123", Role.ADMIN, "Vendor approvals, user moderation, orders, config")
        );
    }
}
