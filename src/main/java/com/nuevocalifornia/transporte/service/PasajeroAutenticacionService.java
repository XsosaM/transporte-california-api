package com.nuevocalifornia.transporte.service;

import com.nuevocalifornia.transporte.dto.LoginRequest;
import com.nuevocalifornia.transporte.dto.LoginResponse;
import com.nuevocalifornia.transporte.dto.RegistroPasajeroRequest;
import com.nuevocalifornia.transporte.model.UsuarioPasajero;
import com.nuevocalifornia.transporte.repository.UsuarioPasajeroRepository;
import com.nuevocalifornia.transporte.security.JwtService;
import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.Locale;
import java.util.regex.Pattern;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PasajeroAutenticacionService {

    private static final ZoneId LIMA = ZoneId.of("America/Lima");
    private static final Pattern TELEFONO = Pattern.compile("[0-9]{9}");
    private static final Pattern CORREO =
            Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");
    private final UsuarioPasajeroRepository repository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public PasajeroAutenticacionService(
            UsuarioPasajeroRepository repository,
            PasswordEncoder passwordEncoder,
            JwtService jwtService) {
        this.repository = repository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    @Transactional
    public LoginResponse registrar(RegistroPasajeroRequest request) {
        String identificador = request.telefonoOCorreo().trim();
        UsuarioPasajero pasajero = new UsuarioPasajero();
        if (TELEFONO.matcher(identificador).matches()) {
            if (repository.existsByTelefono(identificador)) {
                throw new CuentaPasajeroExistenteException();
            }
            pasajero.setTelefono(identificador);
        } else {
            String correo = identificador.toLowerCase(Locale.ROOT);
            if (!CORREO.matcher(correo).matches()) {
                throw new IllegalArgumentException(
                        "Ingresa un celular de 9 dígitos o un correo válido");
            }
            if (repository.existsByCorreo(correo)) {
                throw new CuentaPasajeroExistenteException();
            }
            pasajero.setCorreo(correo);
            identificador = correo;
        }

        if (request.password().getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new IllegalArgumentException("La contraseña excede el límite permitido");
        }

        OffsetDateTime ahora = OffsetDateTime.now(LIMA);
        pasajero.setPasswordHash(passwordEncoder.encode(request.password()));
        pasajero.setTerminosAceptadosEn(ahora);
        pasajero.setVersionTerminos(request.versionTerminos().trim());
        pasajero.setActivo(true);
        pasajero.setCreadoEn(ahora);
        repository.save(pasajero);
        return respuesta(identificador);
    }

    @Transactional(readOnly = true)
    public LoginResponse iniciarSesion(LoginRequest request) {
        String identificador = request.username().trim();
        UsuarioPasajero pasajero;
        if (TELEFONO.matcher(identificador).matches()) {
            pasajero = repository.findByTelefono(identificador)
                    .orElseThrow(CredencialesPasajeroInvalidasException::new);
        } else {
            pasajero = repository.findByCorreo(identificador.toLowerCase(Locale.ROOT))
                    .orElseThrow(CredencialesPasajeroInvalidasException::new);
        }

        if (!pasajero.isActivo() || !passwordEncoder.matches(request.password(), pasajero.getPasswordHash())) {
            throw new CredencialesPasajeroInvalidasException();
        }
        return respuesta(identificador);
    }

    private LoginResponse respuesta(String identificador) {
        JwtService.TokenGenerado token = jwtService.generarToken(identificador, "PASAJERO");
        return new LoginResponse(token.valor(), "Bearer", token.expiraEnSegundos(), identificador, "PASAJERO");
    }

    public static class CuentaPasajeroExistenteException extends RuntimeException {

        public CuentaPasajeroExistenteException() {
            super("Ya existe una cuenta con ese teléfono o correo");
        }
    }

    public static class CredencialesPasajeroInvalidasException extends RuntimeException {

        public CredencialesPasajeroInvalidasException() {
            super("Teléfono, correo o contraseña incorrectos");
        }
    }
}
