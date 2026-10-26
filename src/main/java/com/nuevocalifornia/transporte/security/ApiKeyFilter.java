package com.nuevocalifornia.transporte.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
public class ApiKeyFilter extends OncePerRequestFilter {

    private final byte[] expectedApiKey;

    public ApiKeyFilter(@Value("${app.api-key}") String expectedApiKey) {
        this.expectedApiKey = expectedApiKey.getBytes(StandardCharsets.UTF_8);
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getServletPath();
        return !(path.startsWith("/api/v1/rutas") || path.startsWith("/api/v1/paraderos"));
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {
        String suppliedApiKey = request.getHeader("X-API-Key");
        if (!StringUtils.hasText(suppliedApiKey)
                || !MessageDigest.isEqual(
                        expectedApiKey,
                        suppliedApiKey.getBytes(StandardCharsets.UTF_8))) {
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            response.setContentType("application/json");
            response.setCharacterEncoding(StandardCharsets.UTF_8.name());
            String path = request.getRequestURI()
                    .replace("\\", "\\\\")
                    .replace("\"", "\\\"");
            response.getWriter().printf(
                    "{\"timestamp\":\"%s\",\"status\":401,\"error\":\"Unauthorized\","
                            + "\"message\":\"Clave de aplicación ausente o inválida\",\"path\":\"%s\"}",
                    OffsetDateTime.now(ZoneId.of("America/Lima")),
                    path);
            return;
        }
        filterChain.doFilter(request, response);
    }
}
