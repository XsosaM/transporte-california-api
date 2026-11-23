package com.nuevocalifornia.transporte.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.nuevocalifornia.transporte.model.enums.RolUsuario;
import io.jsonwebtoken.Claims;
import org.junit.jupiter.api.Test;

class JwtServiceTest {

    private static final String SECRET = "secreto-de-prueba-con-32-caracteres-minimo";

    @Test
    void generaYValidaTokenConUsuarioRolYExpiracion() {
        JwtService service = new JwtService(SECRET, 480);
        JwtService.TokenGenerado generated = service.generarToken("admin", RolUsuario.ADMINISTRADOR);

        Claims claims = service.validarToken(generated.valor());

        assertEquals("admin", claims.getSubject());
        assertEquals("ADMINISTRADOR", claims.get("rol", String.class));
        assertEquals(28_800, generated.expiraEnSegundos());
    }

    @Test
    void rechazaSecretoJwtMenorA32Bytes() {
        assertThrows(IllegalArgumentException.class, () -> new JwtService("demasiado-corto", 480));
    }
}
