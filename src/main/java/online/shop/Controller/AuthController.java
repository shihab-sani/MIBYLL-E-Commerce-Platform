package online.shop.Controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import online.shop.DTOs.AuthDtos.*;
import online.shop.ExceptionsHandler.ApiException;
import online.shop.Services.AuthService;
import online.shop.Services.TurnstileService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {
    private final AuthService authService;
    private final TurnstileService turnstileService;

    @PostMapping("/register")
    public ResponseEntity<AuthResponse> register(@Valid @RequestBody RegisterRequest req) {
        // ✅ Validate CAPTCHA first
        if (!turnstileService.validateToken(req.turnstileToken())) {
            throw ApiException.badRequest("CAPTCHA verification failed. Please try again.");
        }
        return ResponseEntity.ok(authService.register(req));
    }

    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(@Valid @RequestBody LoginRequest req) {
        // ✅ Validate CAPTCHA first
        if (!turnstileService.validateToken(req.turnstileToken())) {
            throw ApiException.badRequest("CAPTCHA verification failed. Please try again.");
        }
        return ResponseEntity.ok(authService.login(req));
    }

    @GetMapping("/me")
    public ResponseEntity<?> me(@AuthenticationPrincipal UserDetails ud) {
        if (ud == null) return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("message", "Unauthorized"));
        return ResponseEntity.ok(authService.getProfile(ud.getUsername()));
    }

    @PutMapping("/me")
    public ResponseEntity<?> updateMe(@AuthenticationPrincipal UserDetails ud, @RequestBody UpdateProfileRequest req) {
        if (ud == null) return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("message", "Unauthorized"));
        return ResponseEntity.ok(authService.updateProfile(ud.getUsername(), req));
    }

    @PostMapping("/refresh")
    public ResponseEntity<TokenRefreshResponse> refresh(@Valid @RequestBody TokenRefreshRequest req) {
        return ResponseEntity.ok(authService.refreshToken(req));
    }

    // ✅ FIX: Added logout endpoint
    @PostMapping("/logout")
    public ResponseEntity<?> logout(@RequestBody(required = false) TokenRefreshRequest req) {
        authService.logout(req != null ? req.refreshToken() : null);
        return ResponseEntity.ok(Map.of("message", "Logged out successfully"));
    }

    @PostMapping("/verify-captcha")
    public ResponseEntity<?> verifyCaptcha(@RequestBody Map<String, String> body) {
        String token = body.get("turnstileToken");
        if (!turnstileService.validateToken(token)) {
            throw ApiException.badRequest("CAPTCHA verification failed.");
        }
        return ResponseEntity.ok(Map.of("message", "CAPTCHA verified successfully"));
    }
}
