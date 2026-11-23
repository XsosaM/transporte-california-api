package com.nuevocalifornia.transporte.service;

import com.nuevocalifornia.transporte.dto.LoginRequest;
import com.nuevocalifornia.transporte.dto.LoginResponse;
import com.nuevocalifornia.transporte.model.enums.RolUsuario;
import com.nuevocalifornia.transporte.security.JwtService;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.stereotype.Service;

@Service
public class AutenticacionService {

    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;

    public AutenticacionService(AuthenticationManager authenticationManager, JwtService jwtService) {
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
    }

    public LoginResponse iniciarSesion(LoginRequest request) {
        Authentication authentication;
        try {
            authentication = authenticationManager.authenticate(
                    UsernamePasswordAuthenticationToken.unauthenticated(
                            request.username().trim(), request.password()));
        } catch (DisabledException exception) {
            throw new UsuarioInactivoException();
        } catch (BadCredentialsException exception) {
            throw new CredencialesInvalidasException();
        }

        String rolAutorizado = authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .filter(authority -> authority != null && authority.startsWith("ROLE_"))
                .map(authority -> authority.substring("ROLE_".length()))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("El usuario autenticado no tiene un rol válido"));
        RolUsuario rol = RolUsuario.valueOf(rolAutorizado);
        JwtService.TokenGenerado token = jwtService.generarToken(authentication.getName(), rol);
        return new LoginResponse(token.valor(), "Bearer", token.expiraEnSegundos(), authentication.getName(), rol.name());
    }

    public static class CredencialesInvalidasException extends RuntimeException {

        public CredencialesInvalidasException() {
            super("Usuario o contraseña incorrectos");
        }
    }
}
