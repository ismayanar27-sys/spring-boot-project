package com.myapp.myapp.configs;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

// public POST endpoint-lər üçün IP əsaslı sadə limit (email spam, DB doldurulması və admin parolunun sınanmasından qorunma)
@Component
public class PublicPostRateLimitFilter extends OncePerRequestFilter {

    private static final long WINDOW_MS = 10 * 60 * 1000L;     // 10 dəqiqə

    // açar: IP|yol, dəyər: {pəncərənin başlanğıcı, say}
    private final Map<String, long[]> hits = new ConcurrentHashMap<>();

    // yola görə maksimum sorğu sayı
    private int maxFor(String path) {
        // /login və /api/orders: paylaşılan IP-də (Wi-Fi, mobil operator) real istifadəçi bloklanmasın deyə 10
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
        String path = request.getRequestURI();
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
        String path = request.getRequestURI();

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
            response.setStatus(429);
            response.setCharacterEncoding(StandardCharsets.UTF_8.name());
            if (path.startsWith("/api/orders")) {
                // menu.html JSON-dakı "message" sahəsini oxuyur
                response.setContentType("application/json;charset=UTF-8");
                response.getWriter().write("{\"message\":\"Çox sorğu göndərdiniz. Bir neçə dəqiqə sonra yenidən cəhd edin.\"}");
            } else {
                response.setContentType("text/plain;charset=UTF-8");
                response.getWriter().write("ERROR: Çox sorğu göndərdiniz. Bir neçə dəqiqə sonra yenidən cəhd edin.");
            }
            return;
        }
        chain.doFilter(request, response);
    }
}