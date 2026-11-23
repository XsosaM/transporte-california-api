package com.nuevocalifornia.transporte.controller;

import com.nuevocalifornia.transporte.dto.LoginRequest;
import com.nuevocalifornia.transporte.dto.LoginResponse;
import com.nuevocalifornia.transporte.dto.RegistroPasajeroRequest;
import com.nuevocalifornia.transporte.service.AutenticacionService;
import com.nuevocalifornia.transporte.service.PasajeroAutenticacionService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final AutenticacionService autenticacionService;
    private final PasajeroAutenticacionService pasajeroAutenticacionService;

    public AuthController(
            AutenticacionService autenticacionService,
            PasajeroAutenticacionService pasajeroAutenticacionService) {
        this.autenticacionService = autenticacionService;
        this.pasajeroAutenticacionService = pasajeroAutenticacionService;
    }

    @PostMapping("/login")
    public LoginResponse iniciarSesion(@Valid @RequestBody LoginRequest request) {
        return autenticacionService.iniciarSesion(request);
    }

    @PostMapping("/pasajeros/registro")
    @ResponseStatus(HttpStatus.CREATED)
    public LoginResponse registrarPasajero(@Valid @RequestBody RegistroPasajeroRequest request) {
        return pasajeroAutenticacionService.registrar(request);
    }

    @PostMapping("/pasajeros/login")
    public LoginResponse iniciarSesionPasajero(@Valid @RequestBody LoginRequest request) {
        return pasajeroAutenticacionService.iniciarSesion(request);
    }
}
