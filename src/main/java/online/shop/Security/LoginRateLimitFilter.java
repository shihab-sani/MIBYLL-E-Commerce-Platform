package online.shop.Security;

import io.github.bucket4j.Bandwidth;
import io.github.bucket4j.BucketConfiguration;
import io.github.bucket4j.distributed.proxy.ProxyManager;
import io.github.bucket4j.redis.lettuce.cas.LettuceBasedProxyManager;
import io.lettuce.core.RedisClient;
import io.lettuce.core.RedisURI;
import io.lettuce.core.api.StatefulRedisConnection;
import io.lettuce.core.codec.ByteArrayCodec;
import io.lettuce.core.codec.RedisCodec;
import io.lettuce.core.codec.StringCodec;
import jakarta.servlet.*;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.time.Duration;

public class LoginRateLimitFilter implements Filter {

    private final ProxyManager<String> proxyManager;

    // ✅ Removed @Value annotations since we pass these directly from SecurityConfig
    public LoginRateLimitFilter(String redisHost, int redisPort, String redisPassword) {
        RedisURI.Builder uriBuilder = RedisURI.builder().withHost(redisHost).withPort(redisPort);
        if (redisPassword != null && !redisPassword.isBlank()) {
            uriBuilder.withPassword(redisPassword.toCharArray());
        }

        RedisClient redisClient = RedisClient.create(uriBuilder.build());
        StatefulRedisConnection<String, byte[]> connection = redisClient.connect(RedisCodec.of(StringCodec.UTF8, ByteArrayCodec.INSTANCE));
        this.proxyManager = LettuceBasedProxyManager.builderFor(connection).build();
    }

    @Override
    public void doFilter(ServletRequest req, ServletResponse res, FilterChain chain)
            throws IOException, ServletException {

        HttpServletRequest r = (HttpServletRequest) req;
        HttpServletResponse w = (HttpServletResponse) res;
        String path = r.getRequestURI();

        if (("POST".equalsIgnoreCase(r.getMethod()) &&
                (path.equals("/api/auth/login") || path.equals("/api/auth/register") || path.equals("/api/auth/refresh")))
                || path.startsWith("/api/upload")) {

            String ip = r.getRemoteAddr();

            BucketConfiguration configuration = BucketConfiguration.builder()
                    .addLimit(Bandwidth.builder().capacity(10).refillGreedy(10, Duration.ofMinutes(1)).build())
                    .build();

            var bucket = proxyManager.builder().build(ip + ":" + path, configuration);

            if (!bucket.tryConsume(1)) {
                w.setStatus(429);
                w.setContentType("application/json");
                w.getWriter().write("{\"message\":\"Too many attempts. Please wait.\"}");
                return;
            }
        }
        chain.doFilter(req, res);
    }
}
