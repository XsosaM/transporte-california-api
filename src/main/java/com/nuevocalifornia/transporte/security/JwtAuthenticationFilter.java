package com.nuevocalifornia.transporte.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private static final List<String> ROLES_VALIDOS =
            List.of("ADMINISTRADOR", "DESPACHADOR", "INSPECTOR", "PASAJERO", "CONDUCTOR");
    private final JwtService jwtService;

    public JwtAuthenticationFilter(JwtService jwtService) {
        this.jwtService = jwtService;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getServletPath();
        if (path.startsWith("/api/v1/conductor/posiciones")
                || path.startsWith("/api/v1/conductor/auth/")
                || path.startsWith("/api/v1/unidades")
                || path.startsWith("/api/v1/rutas")
                || path.startsWith("/api/v1/paraderos")
                || path.startsWith("/api/v1/alertas")
                || path.startsWith("/api/v1/integraciones/")) {
            return true;
        }
        return !StringUtils.hasText(request.getHeader("Authorization"));
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {
        String header = request.getHeader("Authorization");
        if (header != null && header.startsWith("Bearer ")) {
            try {
                Claims claims = jwtService.validarToken(header.substring(7).trim());
                String username = claims.getSubject();
                String role = claims.get("rol", String.class);
                if (StringUtils.hasText(username) && ROLES_VALIDOS.contains(role)) {
                    var authentication = new UsernamePasswordAuthenticationToken(
                            username,
                            null,
                            List.of(new SimpleGrantedAuthority("ROLE_" + role)));
                    SecurityContextHolder.getContext().setAuthentication(authentication);
                }
            } catch (JwtException | IllegalArgumentException exception) {
                SecurityContextHolder.clearContext();
            }
        }
        filterChain.doFilter(request, response);
    }
}
