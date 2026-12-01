package online.shop.Services;

import online.shop.DTOs.AuthDtos.*;
import lombok.RequiredArgsConstructor;
import online.shop.Entity.RefreshToken;
import online.shop.Entity.Role;
import online.shop.Entity.User;
import online.shop.ExceptionsHandler.ApiException;
import online.shop.Repositories.RefreshTokenRepository;
import online.shop.Repositories.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AuthService {
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final AuthenticationManager authenticationManager;
    private final CustomUserDetailsService userDetailsService;
    private final RefreshTokenRepository refreshTokenRepository;
    private final RefreshTokenService refreshTokenService;

    @Transactional
    public AuthResponse register(RegisterRequest req) {
        if (userRepository.existsByEmail(req.email().toLowerCase())) {
            throw ApiException.badRequest("Email already registered");
        }

        User user = User.builder()
                .fullName(req.fullName())
                .email(req.email().toLowerCase())
                .password(passwordEncoder.encode(req.password()))
                .phone(req.phone())
                .address(req.address())
                .country(req.country())
                .city(req.city())
                .zipCode(req.zipCode())
                .role(Role.ROLE_CUSTOMER)
                .build();

        userRepository.save(user);
        return createAuthResponse(user);
    }

    @Transactional
    public AuthResponse login(LoginRequest req) {
        authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(req.email().toLowerCase(), req.password()));

        User user = userRepository.findByEmail(req.email().toLowerCase())
                .orElseThrow(() -> ApiException.notFound("User not found"));

        return createAuthResponse(user);
    }

    @Transactional
    public TokenRefreshResponse refreshToken(TokenRefreshRequest req) {
        RefreshToken refreshToken = refreshTokenRepository.findByToken(req.refreshToken())
                .orElseThrow(() -> ApiException.badRequest("Invalid refresh token"));

        if (refreshToken.getExpiryDate().isBefore(Instant.now())) {
            refreshTokenRepository.delete(refreshToken);
            throw ApiException.badRequest("Refresh token expired. Please log in again.");
        }

        User user = refreshToken.getUser();
        UserDetails ud = userDetailsService.loadUserByUsername(user.getEmail());

        // ROTATION: issueRefreshToken replaces the token value in place, invalidating the old one
        String newAccessToken = jwtService.generateAccessToken(ud, Map.of("role", user.getRole().name(), "uid", user.getId()));
        String newRefreshToken = refreshTokenService.issue(user);

        return new TokenRefreshResponse(newAccessToken, newRefreshToken);
    }

    private AuthResponse createAuthResponse(User user) {
        UserDetails ud = userDetailsService.loadUserByUsername(user.getEmail());
        String accessToken = jwtService.generateAccessToken(ud, Map.of("role", user.getRole().name(), "uid", user.getId()));
        String refreshToken = refreshTokenService.issue(user);

        return new AuthResponse(accessToken, refreshToken, "Bearer", user.getId(),
                user.getFullName(), user.getEmail(), user.getRole().name(),
                user.getPhone(), user.getAddress());
    }

    @Transactional(readOnly = true)
    public UserProfile getProfile(String email) {
        User u = userRepository.findByEmail(email).orElseThrow(() -> ApiException.notFound("User not found"));

        // Safe fallback if role is somehow null
        String roleName = u.getRole() != null ? u.getRole().name() : "ROLE_CUSTOMER";

        return new UserProfile(u.getId(), u.getFullName(), u.getEmail(),
                u.getPhone(), u.getAddress(), u.getCountry(), u.getCity(), u.getZipCode(), roleName);
    }

    @Transactional
    public UserProfile updateProfile(String email, UpdateProfileRequest req) {
        User u = userRepository.findByEmail(email)
                .orElseThrow(() -> ApiException.notFound("User not found"));

        // ---- email change (requires the current password, like a password change) ----
        if (req.email() != null && !req.email().isBlank()
                && !req.email().equalsIgnoreCase(u.getEmail())) {
            if (req.currentPassword() == null || req.currentPassword().isBlank()
                    || !passwordEncoder.matches(req.currentPassword(), u.getPassword())) {
                throw ApiException.badRequest("Current password is required to change your email");
            }
            String newEmail = req.email().trim().toLowerCase();
            if (!newEmail.matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")) {
                throw ApiException.badRequest("Invalid email address");
            }
            if (userRepository.existsByEmail(newEmail)) {
                throw ApiException.badRequest("Email already in use");
            }
            u.setEmail(newEmail);
        }

        // ---- password change ----
        if (req.newPassword() != null && !req.newPassword().isBlank()) {
            if (req.newPassword().length() < 6) {
                throw ApiException.badRequest("Password must be at least 6 characters");
            }
            if (req.currentPassword() == null || req.currentPassword().isBlank()) {
                throw ApiException.badRequest("Current password is required");
            }
            if (!passwordEncoder.matches(req.currentPassword(), u.getPassword())) {
                throw ApiException.badRequest("Current password is incorrect");
            }
            u.setPassword(passwordEncoder.encode(req.newPassword()));
        }

        // ---- simple fields ----
        if (req.fullName() != null && !req.fullName().isBlank()) u.setFullName(req.fullName());
        if (req.phone()    != null) u.setPhone(req.phone());
        if (req.address()  != null && !req.address().isBlank()) u.setAddress(req.address());
        if (req.country()  != null) u.setCountry(req.country());
        if (req.city()     != null) u.setCity(req.city());
        if (req.zipCode()  != null) u.setZipCode(req.zipCode());

        userRepository.save(u);
        return getProfile(u.getEmail());
    }

    @Transactional(readOnly = true)
    public User getCurrentUser(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> ApiException.notFound("User not found"));
    }
}
