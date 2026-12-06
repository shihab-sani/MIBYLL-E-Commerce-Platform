package online.shop.Services;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;

import java.util.Map;

@Service
public class TurnstileService {

    // ✅ FIX: Added a default test key fallback to prevent startup crash
    @Value("${CLOUDFLARE_TURNSTILE_SECRET_KEY:1x0000000000000000000000000000000AA}")
    private String secretKey;

    private final RestClient restClient;
    private static final String VERIFY_URL = "https://challenges.cloudflare.com/turnstile/v0/siteverify";

    public TurnstileService() {
        // Configure timeouts to prevent thread exhaustion if Cloudflare is down
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(5000); // 5 seconds
        requestFactory.setReadTimeout(5000);    // 5 seconds

        // ✅ FIX: Use RestClient instead of the deprecated RestTemplate
        this.restClient = RestClient.builder()
                .requestFactory(requestFactory)
                .build();
    }

    public boolean validateToken(String token, String clientIp) {
        if (token == null || token.isBlank()) return false;

        MultiValueMap<String, String> requestBody = new LinkedMultiValueMap<>();
        requestBody.add("secret", secretKey);
        requestBody.add("response", token);
        requestBody.add("remoteip", clientIp);

        try {
            @SuppressWarnings("unchecked")
            Map<String, Object> response = restClient.post()
                    .uri(VERIFY_URL)
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED) // ✅ Important for form data
                    .body(requestBody)
                    .retrieve()
                    .body(Map.class);

            if (response != null && Boolean.TRUE.equals(response.get("success"))) {
                return true;
            }
        } catch (Exception e) {
            System.err.println("Turnstile verification failed: " + e.getMessage());
        }
        return false;
    }
}
