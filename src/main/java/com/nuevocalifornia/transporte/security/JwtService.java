package com.nuevocalifornia.transporte.security;

import com.nuevocalifornia.transporte.model.enums.RolUsuario;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import javax.crypto.SecretKey;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class JwtService {

    private static final String ROLE_CLAIM = "rol";
    private final SecretKey signingKey;
    private final long expirationMillis;

    public JwtService(
            @Value("${app.jwt.secret}") String secret,
            @Value("${app.jwt.expiracion-minutos:480}") long expirationMinutes) {
        if (secret == null || secret.getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new IllegalArgumentException("JWT_SECRET debe tener al menos 32 bytes");
        }
        if (expirationMinutes <= 0) {
            throw new IllegalArgumentException("La expiración JWT debe ser mayor que cero");
        }
        this.signingKey = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.expirationMillis = Math.multiplyExact(expirationMinutes, 60_000L);
    }

    public TokenGenerado generarToken(String username, RolUsuario rol) {
        return generarToken(username, rol.name());
    }

    public TokenGenerado generarToken(String username, String rol) {
        Instant ahora = Instant.now();
        Instant expiracion = ahora.plusMillis(expirationMillis);
        String token = Jwts.builder()
                .subject(username)
                .claim(ROLE_CLAIM, rol)
                .issuedAt(Date.from(ahora))
                .expiration(Date.from(expiracion))
                .signWith(signingKey)
                .compact();
        return new TokenGenerado(token, expirationMillis / 1000);
    }

    public Claims validarToken(String token) {
        return Jwts.parser()
                .verifyWith(signingKey)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    public record TokenGenerado(String valor, long expiraEnSegundos) {
    }
}
