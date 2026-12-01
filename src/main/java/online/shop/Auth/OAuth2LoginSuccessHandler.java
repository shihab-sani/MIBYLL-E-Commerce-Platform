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
import org.springframework.transaction.annotation.Transactional;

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
    @Transactional
    public void onAuthenticationSuccess(@NonNull HttpServletRequest request, @NonNull HttpServletResponse response, Authentication authentication) throws IOException, ServletException {
        OAuth2User oAuth2User = (OAuth2User) authentication.getPrincipal();
        assert oAuth2User != null;
        String email = oAuth2User.getAttribute("email");
        String name = oAuth2User.getAttribute("name");

        // Only link/create accounts for emails Google has verified; otherwise someone could
        // sign in as an existing local account using an unverified address.
        Object verified = oAuth2User.getAttribute("email_verified");
        if (email == null || !(Boolean.TRUE.equals(verified) || "true".equals(String.valueOf(verified)))) {
            getRedirectStrategy().sendRedirect(request, response, frontendUrl + "/login?error=oauth_email_unverified");
            return;
        }
        email = email.toLowerCase();
        final String normalizedEmail = email;

        // 1. Find or create user in your database
        User user = userRepository.findByEmail(normalizedEmail).orElseGet(() -> {
            User newUser = new User();
            newUser.setEmail(normalizedEmail);
            newUser.setFullName(name != null && !name.isBlank() ? name : normalizedEmail);
            newUser.setRole(Role.ROLE_CUSTOMER);
            newUser.setPassword(passwordEncoder.encode(UUID.randomUUID().toString()));
            return userRepository.save(newUser);
        });

        UserDetails ud = userDetailsService.loadUserByUsername(user.getEmail());

        // 2. Generate Access Token
        String accessToken = jwtService.generateAccessToken(ud,
                Map.of("role", user.getRole().name(), "uid", user.getId()));

        // 3. Generate and Save Refresh Token (rotates any existing one)
        String refreshToken = refreshTokenService.issue(user);

        // 4. Redirect to frontend with BOTH tokens.
        // Tokens go in the URL fragment (#...), which browsers never send to servers or put in
        // Referer headers, so they don't end up in proxy/access logs.
        String redirectUrl = frontendUrl + "/oauth2/redirect#token="
                + URLEncoder.encode(accessToken, StandardCharsets.UTF_8)
                + "&refreshToken=" + URLEncoder.encode(refreshToken, StandardCharsets.UTF_8);
        getRedirectStrategy().sendRedirect(request, response, redirectUrl);
    }
}
