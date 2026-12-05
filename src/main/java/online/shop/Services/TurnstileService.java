package online.shop.Services;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestTemplate;

import java.util.Map;

@Service
public class TurnstileService {
    @Value("${CLOUDFLARE_TURNSTILE_SECRET_KEY}")
    private String secretKey;

    private final RestTemplate restTemplate;
    private static final String VERIFY_URL = "https://challenges.cloudflare.com/turnstile/v0/siteverify";

    public TurnstileService() {
        // ✅ FIX: Add timeouts to prevent thread exhaustion if Cloudflare is down
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(5000); // 5 seconds
        factory.setReadTimeout(5000);    // 5 seconds
        this.restTemplate = new RestTemplate(factory);
    }

    // ✅ FIX: Accept client IP
    public boolean validateToken(String token, String clientIp) {
        if (token == null || token.isBlank()) return false;

        MultiValueMap<String, String> requestBody = new LinkedMultiValueMap<>();
        requestBody.add("secret", secretKey);
        requestBody.add("response", token);
        requestBody.add("remoteip", clientIp);

        try {
            @SuppressWarnings("unchecked")
            Map<String, Object> response = restTemplate.postForObject(VERIFY_URL, requestBody, Map.class);
            if (response != null && Boolean.TRUE.equals(response.get("success"))) {
                return true;
            }
        } catch (Exception e) {
            System.err.println("Turnstile verification failed: " + e.getMessage());
        }
        return false; // ✅ Fail closed
    }
}
