package com.library.auth.service;

import com.library.auth.dto.ChangePasswordRequest;
import com.library.auth.dto.LoginRequest;
import com.library.auth.dto.LoginResponse;
import com.library.auth.dto.RegisterRequest;
import com.library.auth.dto.UpdateMeRequest;
import com.library.auth.jwt.JwtService;
import com.library.common.ApiException;
import com.library.common.validation.PasswordValidator;
import com.library.user.dto.UserResponse;
import com.library.user.entity.Role;
import com.library.user.entity.User;
import com.library.user.entity.UserStatus;
import com.library.user.repository.UserRepository;
import java.util.Locale;
import java.util.Optional;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Registration, login and the signed-in user's own profile and password (F01). */
@Service
@Transactional
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    /** Checked against when the email is unknown, so both failures take about as long. */
    private final String dummyHash;

    public AuthService(UserRepository userRepository, PasswordEncoder passwordEncoder, JwtService jwtService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.dummyHash = passwordEncoder.encode("not-a-real-password-1");
    }

    public UserResponse register(RegisterRequest request) {
        String email = normalizeEmail(request.email());
        if (userRepository.existsByEmail(email)) {
            throw emailExists();
        }
        User user = new User();
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setFullName(request.fullName().trim());
        user.setPhone(request.phone());
        user.setRole(Role.MEMBER);
        user.setStatus(UserStatus.ACTIVE);
        user.setMustChangePassword(false);
        try {
            return UserResponse.from(userRepository.saveAndFlush(user));
        } catch (DataIntegrityViolationException ex) {
            // Two registrations with the same email at the same time: the unique index wins.
            throw emailExists();
        }
    }

    @Transactional(readOnly = true)
    public LoginResponse login(LoginRequest request) {
        Optional<User> found = userRepository.findByEmail(normalizeEmail(request.email()));
        boolean passwordOk = matches(request.password(), found.map(User::getPasswordHash).orElse(dummyHash))
                && found.isPresent();
        if (!passwordOk) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS", "Invalid email or password");
        }
        User user = found.get();
        if (user.getStatus() == UserStatus.DEACTIVATED) {
            throw ApiException.forbidden("ACCOUNT_DEACTIVATED", "Account is deactivated");
        }
        return new LoginResponse(jwtService.issue(user), LoginResponse.BEARER, jwtService.expiresInSeconds(),
                UserResponse.from(user));
    }

    @Transactional(readOnly = true)
    public UserResponse me(Long userId) {
        return UserResponse.from(load(userId));
    }

    public UserResponse updateMe(Long userId, UpdateMeRequest request) {
        User user = load(userId);
        user.setFullName(request.fullName().trim());
        user.setPhone(request.phone());
        return UserResponse.from(userRepository.saveAndFlush(user));
    }

    /** Checks the current password, stores the new hash and clears {@code mustChangePassword}. */
    public void changePassword(Long userId, ChangePasswordRequest request) {
        User user = load(userId);
        if (!matches(request.currentPassword(), user.getPasswordHash())) {
            throw ApiException.forbidden("WRONG_PASSWORD", "Current password is incorrect");
        }
        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        user.setMustChangePassword(false);
    }

    private User load(Long userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED",
                        "Authentication required"));
    }

    private boolean matches(String raw, String hash) {
        return PasswordValidator.fitsBcrypt(raw) && passwordEncoder.matches(raw, hash);
    }

    private static String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    private static ApiException emailExists() {
        return ApiException.conflict("EMAIL_EXISTS", "Email already registered");
    }
}
