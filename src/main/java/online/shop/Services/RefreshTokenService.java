package online.shop.Services;

import lombok.RequiredArgsConstructor;
import online.shop.Entity.RefreshToken;
import online.shop.Entity.User;
import online.shop.Repositories.RefreshTokenRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class RefreshTokenService {
    private final RefreshTokenRepository refreshTokenRepository;

    @Value("${app.jwt.refresh-expiration-ms}")
    private long refreshExpirationMs;

    /**
     * Each user has exactly one refresh-token row (user_id is unique). Updating that row in place
     * avoids the delete-then-insert pattern, which Hibernate flushes insert-first and which
     * therefore violates the unique constraint when a user logs in again.
     * Replacing the token value also invalidates the previous token (rotation).
     */
    @Transactional
    public String issue(User user) {
        RefreshToken refreshToken = refreshTokenRepository.findByUser(user)
                .orElseGet(() -> RefreshToken.builder().user(user).build());
        refreshToken.setToken(UUID.randomUUID().toString());
        refreshToken.setExpiryDate(Instant.now().plusMillis(refreshExpirationMs));
        user.setRefreshToken(refreshToken);
        return refreshTokenRepository.save(refreshToken).getToken();
    }
}
