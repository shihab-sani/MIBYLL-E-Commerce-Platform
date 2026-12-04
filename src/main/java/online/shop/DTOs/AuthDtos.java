package online.shop.DTOs;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public class AuthDtos {
    public record RegisterRequest(
            @NotBlank String fullName,
            @NotBlank @Email String email,
            @NotBlank @Size(min = 8, max = 72, message = "Password must be 8-72 characters") String password,
            String phone,
            @NotBlank(message = "Address is required") String address,
            String country,
            String city,
            String zipCode,
            @NotBlank(message = "CAPTCHA verification is required") String turnstileToken
    ) {}

    public record LoginRequest(
            @NotBlank @Email String email,
            @NotBlank String password,
            @NotBlank(message = "CAPTCHA verification is required") String turnstileToken
    ) {}

    public record AuthResponse(
            String token,          // Access Token
            String refreshToken,
            String tokenType,
            UUID id,
            String fullName,
            String email,
            String role,
            String phone,
            String address
    ) {}

    public record TokenRefreshRequest(
            @NotBlank String refreshToken
    ) {}

    public record TokenRefreshResponse(
            String token,
            String refreshToken
    ) {}

    public record UserProfile(
            UUID id,
            String fullName,
            String email,
            String phone,
            String address,
            String country,
            String city,
            String zipCode,
            String role
    ) {}

    public record UpdateProfileRequest(
            String fullName,
            String email,
            String phone,
            String address,
            String country,
            String city,
            String zipCode,
            String currentPassword,
            String newPassword
    ) {}
}
