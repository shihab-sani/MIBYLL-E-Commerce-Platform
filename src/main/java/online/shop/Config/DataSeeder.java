package online.shop.Config;

import lombok.RequiredArgsConstructor;
import online.shop.Entity.Role;
import online.shop.Entity.User;
import online.shop.Repositories.UserRepository;
import org.jspecify.annotations.NonNull;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class DataSeeder implements CommandLineRunner {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    // ✅ FIX: Read admin credentials from environment variables
    @Value("${APP_ADMIN_EMAIL:}")
    private String adminEmail;

    @Value("${APP_ADMIN_PASSWORD:}")
    private String adminPassword;

    @Override
    public void run(@NonNull String... args) {

        // ✅ FIX: Only seed if the database is completely empty AND env vars are provided
        if (userRepository.count() == 0) {

            if (adminEmail != null && !adminEmail.isBlank() && adminPassword != null && !adminPassword.isBlank()) {
                userRepository.save(User.builder()
                        .fullName("Site Admin")
                        .email(adminEmail.trim().toLowerCase())
                        .password(passwordEncoder.encode(adminPassword))
                        .role(Role.ROLE_ADMIN)
                        .build());
                System.out.println(">> ✅ Bootstrapped initial Admin account: " + adminEmail);
            } else {
                System.out.println(">> ⚠️ No users found, but APP_ADMIN_EMAIL / APP_ADMIN_PASSWORD are not set. System has no admin.");
            }
        }
    }
}
