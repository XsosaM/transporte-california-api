package com.nuevocalifornia.transporte.controller;

import com.nuevocalifornia.transporte.dto.UnidadRequest;
import com.nuevocalifornia.transporte.dto.UnidadResponse;
import com.nuevocalifornia.transporte.service.UnidadService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;

import java.util.List;

import org.springframework.security.core.Authentication;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import org.springframework.http.ResponseEntity;

import java.net.URI;

@Validated
@RestController
@RequestMapping("/api/v1/admin/unidades")
@SecurityRequirement(name = "BearerAuth")
public class UnidadController {

    private final UnidadService unidadService;

    public UnidadController(UnidadService unidadService) {
        this.unidadService = unidadService;
    }

    @GetMapping
    public List<UnidadResponse> listar(Authentication authentication) {
        return unidadService.listar(authentication.getName());
    }

    @GetMapping("/{id}")
    public UnidadResponse obtener(@PathVariable @Positive Integer id, Authentication authentication) {
        return unidadService.obtener(id, authentication.getName());
    }

    @PostMapping
    public ResponseEntity<UnidadResponse> crear(
            @Valid @RequestBody UnidadRequest request, Authentication authentication) {
        UnidadResponse creado = unidadService.crear(request, authentication.getName());
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(creado.id())
                .toUri();
        return ResponseEntity.created(location).body(creado);
    }

    @PutMapping("/{id}")
    public UnidadResponse actualizar(
            @PathVariable @Positive Integer id,
            @Valid @RequestBody UnidadRequest request,
            Authentication authentication) {
        return unidadService.actualizar(id, request, authentication.getName());
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> darDeBaja(
            @PathVariable @Positive Integer id, Authentication authentication) {
        unidadService.darDeBaja(id, authentication.getName());
        return ResponseEntity.noContent().build();
    }
}
