package online.shop.Auth;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import online.shop.Entity.Role;
import online.shop.Entity.User;
import online.shop.Repositories.UserRepository;
import online.shop.Services.RefreshTokenService;
import online.shop.Services.CustomUserDetailsService;
import online.shop.Services.JwtService;
import org.jspecify.annotations.NonNull;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.security.web.authentication.SimpleUrlAuthenticationSuccessHandler;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class OAuth2LoginSuccessHandler extends SimpleUrlAuthenticationSuccessHandler {
    private final UserRepository userRepository;
    private final RefreshTokenService refreshTokenService;
    private final JwtService jwtService;
    private final CustomUserDetailsService userDetailsService;
    private final PasswordEncoder passwordEncoder;

    @Value("${app.frontend.url:http://localhost:3000}")
    private String frontendUrl;

    @Override
    public void onAuthenticationSuccess(@NonNull HttpServletRequest request, @NonNull HttpServletResponse response, Authentication authentication) throws IOException, ServletException {
        OAuth2User oAuth2User = (OAuth2User) authentication.getPrincipal();
        assert oAuth2User != null;
        String email = oAuth2User.getAttribute("email");
        String name = oAuth2User.getAttribute("name");

        Object verified = oAuth2User.getAttribute("email_verified");
        if (email == null || !(Boolean.TRUE.equals(verified) || "true".equals(String.valueOf(verified)))) {
            getRedirectStrategy().sendRedirect(request, response, frontendUrl + "/login?error=oauth_email_unverified");
            return;
        }
        email = email.toLowerCase();
        final String normalizedEmail = email;

        User user = userRepository.findByEmail(normalizedEmail).orElse(null);

        if (user != null) {
            // ✅ FIX: Check oauth2Provider. If it's null, it's a local account, so block pre-hijacking.
            if (user.getOauth2Provider() == null) {
                getRedirectStrategy().sendRedirect(request, response, frontendUrl + "/login?error=email_already_registered");
                return;
            }
        } else {
            // Create new user
            user = new User();
            user.setEmail(normalizedEmail);
            user.setFullName(name != null && !name.isBlank() ? name : normalizedEmail);
            user.setRole(Role.ROLE_CUSTOMER);
            user.setOauth2Provider("google");

            // ✅ FIX: Hash the dummy password so it's not plaintext in the DB
            user.setPassword(passwordEncoder.encode(UUID.randomUUID().toString()));
            user = userRepository.save(user);
        }

        UserDetails ud = userDetailsService.loadUserByUsername(user.getEmail());

        String accessToken = jwtService.generateAccessToken(ud,
                Map.of("role", user.getRole().name(), "uid", user.getId()));

        String refreshToken = refreshTokenService.issue(user);

        String redirectUrl = frontendUrl + "/oauth2/redirect#token="
                + URLEncoder.encode(accessToken, StandardCharsets.UTF_8)
                + "&refreshToken=" + URLEncoder.encode(refreshToken, StandardCharsets.UTF_8);
        getRedirectStrategy().sendRedirect(request, response, redirectUrl);
    }
}
