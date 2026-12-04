package com.nuevocalifornia.transporte.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
public class ApiKeyFilter extends OncePerRequestFilter {

    private static final String HEADER_NAME = "X-API-Key";

    private final byte[] apiKeyBytes;
    private final byte[] djangoApiKeyBytes;

    public ApiKeyFilter(
            @Value("${app.api-key:transport_api_key_dev_9a8f7c6e5d4b3a2f1e0d9c8b7a6f5e4d}") String apiKey,
            @Value("${app.integraciones.django.api-key:django_api_key_dev_7b6e5d4c3b2a1f0e9d8c7b6a5f4e3d2c}") String djangoApiKey) {
        if (apiKey == null || apiKey.isBlank()) {
            throw new IllegalStateException("La propiedad app.security.api-key no puede estar vacía");
        }
        if (djangoApiKey == null || djangoApiKey.isBlank()) {
            throw new IllegalStateException("La propiedad app.security.django-api-key no puede estar vacía");
        }
        this.apiKeyBytes = apiKey.getBytes(StandardCharsets.UTF_8);
        this.djangoApiKeyBytes = djangoApiKey.getBytes(StandardCharsets.UTF_8);
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getServletPath();
        return !esRutaConClaveAplicacion(path);
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {

        String path = request.getServletPath();
        String method = request.getMethod();
        String provided = request.getHeader(HEADER_NAME);

        boolean valid;
        if (esRutaSoloDjango(path, method)) {
            valid = provided != null
                    && MessageDigest.isEqual(djangoApiKeyBytes, provided.getBytes(StandardCharsets.UTF_8));
        } else if (esRutaTelemetriaLectura(path, method)) {
            valid = provided != null && (
                    MessageDigest.isEqual(djangoApiKeyBytes, provided.getBytes(StandardCharsets.UTF_8))
                            || MessageDigest.isEqual(apiKeyBytes, provided.getBytes(StandardCharsets.UTF_8)));
        } else {
            valid = provided != null
                    && MessageDigest.isEqual(apiKeyBytes, provided.getBytes(StandardCharsets.UTF_8));
        }

        if (!valid) {
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            response.setCharacterEncoding(StandardCharsets.UTF_8.name());
            response.getWriter().write("{\"mensaje\":\"Clave de aplicación inválida o ausente\"}");
            return;
        }

        filterChain.doFilter(request, response);
    }

    private boolean esRutaConClaveAplicacion(String path) {
        return path.startsWith("/api/v1/rutas")
                || path.startsWith("/api/v1/paraderos")
                || path.startsWith("/api/v1/alertas")
                || path.startsWith("/api/v1/unidades")
                || path.startsWith("/api/v1/conductor")
                || path.startsWith("/api/v1/app")
                || path.startsWith("/api/telemetria")
                || path.startsWith("/api/v1/telemetria")
                || path.startsWith("/api/notificaciones")
                || path.startsWith("/api/v1/integraciones/django");
    }

    private boolean esRutaTelemetriaLectura(String path, String method) {
        return "GET".equalsIgnoreCase(method) && (
                path.startsWith("/api/telemetria")
                        || path.startsWith("/api/v1/telemetria")
                        || path.startsWith("/api/notificaciones"));
    }

    private boolean esRutaSoloDjango(String path, String method) {
        if (path.startsWith("/api/v1/integraciones/django")) {
            return true;
        }
        // Escritura directa al microservicio de telemetría/notificaciones solo permitida con clave de servidor Django
        return !"GET".equalsIgnoreCase(method) && (
                path.startsWith("/api/telemetria")
                        || path.startsWith("/api/v1/telemetria")
                        || path.startsWith("/api/notificaciones"));
    }
}
