package com.nuevocalifornia.transporte.controller;

import com.nuevocalifornia.transporte.dto.AlertaRutaRequest;
import com.nuevocalifornia.transporte.dto.AlertaRutaResponse;
import com.nuevocalifornia.transporte.service.AlertaRutaService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping("/api/v1")
public class AlertaRutaController {

    private final AlertaRutaService service;

    public AlertaRutaController(AlertaRutaService service) {
        this.service = service;
    }

    @PutMapping("/integraciones/django/incidencias/{incidenciaDjangoId}")
    public AlertaRutaResponse publicarDesdeDjango(
            @PathVariable @Positive Integer incidenciaDjangoId,
            @Valid @RequestBody AlertaRutaRequest request) {
        return service.publicar(incidenciaDjangoId, request);
    }

    @DeleteMapping("/integraciones/django/incidencias/{incidenciaDjangoId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void retirarDesdeDjango(@PathVariable @Positive Integer incidenciaDjangoId) {
        service.retirar(incidenciaDjangoId);
    }

    @GetMapping("/alertas")
    public List<AlertaRutaResponse> listarVigentes(
            @RequestParam(required = false) @Positive Integer rutaId) {
        return service.listarVigentes(rutaId);
    }
}
