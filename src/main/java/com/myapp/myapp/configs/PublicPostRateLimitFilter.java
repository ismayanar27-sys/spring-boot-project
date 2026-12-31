package com.myapp.myapp.configs;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

// filter Spring Security-dən ƏVVƏL işləsin, yoxsa POST /login bura çatmır
@Slf4j //
@Order(Ordered.HIGHEST_PRECEDENCE + 10)
@Component
public class PublicPostRateLimitFilter extends OncePerRequestFilter {

    private static final long WINDOW_MS = 10 * 60 * 1000L;     // 10 dəqiqə

    // açar: IP|yol, dəyər: {pəncərənin başlanğıcı, say}
    private final Map<String, long[]> hits = new ConcurrentHashMap<>();

    // yola görə maksimum sorğu sayı
    private int maxFor(String path) {
        // /login və /api/orders: paylaşılan IP-də real istifadəçi bloklanmasın deyə 10
        if (path.equals("/login") || path.equals("/api/orders")) {
            return 10;
        }
        return 5; // /contact, /book-a-table
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        if (!"POST".equalsIgnoreCase(request.getMethod())) {
            return true;
        }
        String path = request.getServletPath(); // DÜZƏLDİLDİ: decode olunmuş yol
        return !(path.equals("/contact")
                || path.equals("/book-a-table")
                || path.equals("/api/orders")
                || path.equals("/login"));   // admin parolunu sınamaqdan qoruyur
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        long now = System.currentTimeMillis();
        String path = request.getServletPath(); // DÜZƏLDİLDİ

        // köhnə qeydləri təmizləyir (yaddaş şişməsin)
        if (hits.size() > 10_000) {
            hits.entrySet().removeIf(e -> now - e.getValue()[0] > WINDOW_MS);
        }

        String key = request.getRemoteAddr() + "|" + path;
        long[] window = hits.compute(key, (k, v) ->
                (v == null || now - v[0] > WINDOW_MS)
                        ? new long[]{now, 1}
                        : new long[]{v[0], v[1] + 1});

        if (window[1] > maxFor(path)) {
            // bloklanmanı loga yazır
            log.warn("Sorğu limiti aşıldı. ip={}, path={}", request.getRemoteAddr(), path);

            response.setStatus(429);
            response.setCharacterEncoding(StandardCharsets.UTF_8.name());
            if (path.equals("/api/orders")) {
                response.setContentType("application/json;charset=UTF-8");
                response.getWriter().write("{\"message\":\"Çox sorğu göndərdiniz. Bir neçə dəqiqə sonra yenidən cəhd edin.\"}");
            } else {
                response.setContentType("text/plain;charset=UTF-8");
                // login səhifəsində "ERROR:" görünməsin
                String prefix = path.equals("/login") ? "" : "ERROR: ";
                response.getWriter().write(prefix + "Çox sorğu göndərdiniz. Bir neçə dəqiqə sonra yenidən cəhd edin.");
            }
            return;
        }
        chain.doFilter(request, response);
    }
}