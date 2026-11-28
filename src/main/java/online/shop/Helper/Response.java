package online.shop.Helper;

import lombok.RequiredArgsConstructor;
import online.shop.DTOs.AuthDtos;
import online.shop.Entity.User;
import online.shop.Services.CustomUserDetailsService;
import online.shop.Services.JwtService;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
@RequiredArgsConstructor
public class Response {
    private final JwtService jwtService;
    private final CustomUserDetailsService userDetailsService;

    public AuthDtos.AuthResponse getAuthResponse(User user) {
        UserDetails ud = userDetailsService.loadUserByUsername(user.getEmail());
        String token = jwtService.generateToken(ud,
                Map.of("role", user.getRole().name(), "uid", user.getId()));

        return new AuthDtos.AuthResponse(token, "Bearer", user.getId(), user.getFullName(),
                user.getEmail(), user.getRole().name(), user.getPhone(), user.getAddress());
    }
}
