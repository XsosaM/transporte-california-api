package com.nuevocalifornia.transporte.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.nuevocalifornia.transporte.dto.LoginRequest;
import com.nuevocalifornia.transporte.dto.LoginResponse;
import com.nuevocalifornia.transporte.security.JwtService;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

class AutenticacionServiceTest {

    @Test
    void loginDevuelveJwtYRolDelUsuarioAutenticado() {
        AuthenticationManager authenticationManager = mock(AuthenticationManager.class);
        JwtService jwtService = new JwtService("secreto-de-prueba-con-32-caracteres-minimo", 480);
        when(authenticationManager.authenticate(any())).thenReturn(
                UsernamePasswordAuthenticationToken.authenticated(
                        "admin",
                        null,
                        java.util.List.of(new SimpleGrantedAuthority("ROLE_ADMINISTRADOR"))));

        AutenticacionService service = new AutenticacionService(authenticationManager, jwtService);
        LoginResponse response = service.iniciarSesion(new LoginRequest("admin", "contrasena"));

        assertEquals("Bearer", response.tipoToken());
        assertEquals("admin", response.username());
        assertEquals("ADMINISTRADOR", response.rol());
        assertEquals(28_800, response.expiraEnSegundos());
        assertEquals("admin", jwtService.validarToken(response.token()).getSubject());
    }
}
