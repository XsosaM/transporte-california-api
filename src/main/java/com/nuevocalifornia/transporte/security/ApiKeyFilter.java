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

        String provided = request.getHeader(HEADER_NAME);
        byte[] expected = esRutaDeDjango(request.getServletPath()) ? djangoApiKeyBytes : apiKeyBytes;

        if (provided == null
                || !MessageDigest.isEqual(expected, provided.getBytes(StandardCharsets.UTF_8))) {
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
                || esRutaDeDjango(path);
    }

    private boolean esRutaDeDjango(String path) {
        return path.startsWith("/api/v1/integraciones/django");
    }
}
