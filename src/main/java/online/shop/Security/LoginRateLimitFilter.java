package online.shop.Security;

import io.github.bucket4j.Bandwidth;
import io.github.bucket4j.Bucket;
import jakarta.servlet.*;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.time.Duration;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Per-IP rate limit for login / register / refresh / upload.
 * <p>
 * Kept in memory on purpose: the app runs as ONE instance on the free hosting plan, so a separate
 * Redis server is unnecessary. If you ever run several instances, switch back to a shared store.
 */
public class LoginRateLimitFilter implements Filter {

    private static final int LIMIT_PER_MINUTE = 10;
    private static final int MAX_TRACKED_KEYS = 10_000;
    private static final long STALE_AFTER_NANOS = Duration.ofMinutes(10).toNanos();

    private static final class Entry {
        final Bucket bucket = Bucket.builder()
                .addLimit(Bandwidth.builder().capacity(LIMIT_PER_MINUTE)
                        .refillGreedy(LIMIT_PER_MINUTE, Duration.ofMinutes(1)).build())
                .build();
        volatile long lastUsed = System.nanoTime();
    }

    private final ConcurrentHashMap<String, Entry> buckets = new ConcurrentHashMap<>();

    @Override
    public void doFilter(ServletRequest req, ServletResponse res, FilterChain chain)
            throws IOException, ServletException {

        HttpServletRequest r = (HttpServletRequest) req;
        HttpServletResponse w = (HttpServletResponse) res;
        String path = r.getRequestURI();

        boolean limited = ("POST".equalsIgnoreCase(r.getMethod()) &&
                (path.equals("/api/auth/login") || path.equals("/api/auth/register") || path.equals("/api/auth/refresh")))
                || path.startsWith("/api/upload");

        if (limited) {
            if (buckets.size() > MAX_TRACKED_KEYS) {
                long now = System.nanoTime();
                buckets.entrySet().removeIf(e -> now - e.getValue().lastUsed > STALE_AFTER_NANOS);
            }
            Entry entry = buckets.computeIfAbsent(r.getRemoteAddr() + ":" + path, k -> new Entry());
            entry.lastUsed = System.nanoTime();

            if (!entry.bucket.tryConsume(1)) {
                w.setStatus(429);
                w.setHeader("Retry-After", "60");
                w.setContentType("application/json");
                w.getWriter().write("{\"message\":\"Too many attempts. Please wait.\"}");
                return;
            }
        }
        chain.doFilter(req, res);
    }
}
