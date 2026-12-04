package online.shop.Services;

import lombok.RequiredArgsConstructor;
import online.shop.Entity.RefreshToken;
import online.shop.Entity.User;
import online.shop.Repositories.RefreshTokenRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.MessageDigest;
import java.time.Instant;
import java.util.Base64;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class RefreshTokenService {
    private final RefreshTokenRepository refreshTokenRepository;

    @Value("${app.jwt.refresh-expiration-ms}")
    private long refreshExpirationMs;

    @Transactional
    public String issue(User user) {
        String rawToken = UUID.randomUUID().toString();
        String hashedToken = hashToken(rawToken); // ✅ Hash before saving

        RefreshToken refreshToken = RefreshToken.builder()
                .user(user)
                .token(hashedToken)
                .expiryDate(Instant.now().plusMillis(refreshExpirationMs))
                .build();
        refreshTokenRepository.save(refreshToken);
        return rawToken; // Return raw token to the client
    }

    public String hashToken(String token) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(token.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            return Base64.getEncoder().encodeToString(hash);
        } catch (Exception e) {
            throw new RuntimeException("Failed to hash token", e);
        }
    }

    public Optional<RefreshToken> findByRawToken(String rawToken) {
        return refreshTokenRepository.findByToken(hashToken(rawToken));
    }

    @Transactional
    public void deleteByToken(String rawToken) {
        if (rawToken == null) return;
        refreshTokenRepository.findByToken(hashToken(rawToken)).ifPresent(refreshTokenRepository::delete);
    }

    @Transactional
    public void revokeAll(User user) {
        refreshTokenRepository.deleteByUser(user);
    }

    // ✅ FIX: Clean up expired tokens daily to stop the table growing infinitely
    @Scheduled(fixedRate = 86400000) // 24 hours
    @Transactional
    public void purgeExpiredTokens() {
        refreshTokenRepository.deleteByExpiryDateBefore(Instant.now());
    }
}
