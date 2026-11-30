package online.shop.Security;

import io.github.bucket4j.Bandwidth;
import io.github.bucket4j.Bucket;
import io.github.bucket4j.BucketConfiguration;
import io.github.bucket4j.distributed.proxy.ProxyManager;
import jakarta.servlet.*;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.time.Duration;

@Component
public class LoginRateLimitFilter implements Filter {

    private final ProxyManager<String> proxyManager;

    // Spring Boot auto-configures the Redis connection based on application.yaml
    public LoginRateLimitFilter(ProxyManager<String> proxyManager) {
        this.proxyManager = proxyManager;
    }

    @Override
    public void doFilter(ServletRequest req, ServletResponse res, FilterChain chain)
            throws IOException, ServletException {

        HttpServletRequest r = (HttpServletRequest) req;
        HttpServletResponse w = (HttpServletResponse) res;

        if ("/api/auth/login".equals(r.getRequestURI()) && "POST".equalsIgnoreCase(r.getMethod())) {
            String ip = clientIp(r);

            // 10 requests per minute per IP
            BucketConfiguration configuration = BucketConfiguration.builder()
                    .addLimit(Bandwidth.classic(10, io.github.bucket4j.Refill.greedy(10, Duration.ofMinutes(1))))
                    .build();

            Bucket bucket = proxyManager.builder().build(ip, configuration);

            if (!bucket.tryConsume(1)) {
                w.setStatus(429);
                w.setContentType("application/json");
                w.getWriter().write("{\"message\":\"Too many login attempts. Try again in a minute.\"}");
                return;
            }
        }

        chain.doFilter(req, res);
    }

    private String clientIp(HttpServletRequest r) {
        String xff = r.getHeader("X-Forwarded-For");
        return (xff != null && !xff.isBlank()) ? xff.split(",")[0].trim() : r.getRemoteAddr();
    }
}
