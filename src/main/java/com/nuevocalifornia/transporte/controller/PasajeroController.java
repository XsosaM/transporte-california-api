package com.nuevocalifornia.transporte.controller;

import com.nuevocalifornia.transporte.dto.BuscarRutasRequest;
import com.nuevocalifornia.transporte.dto.CoordenadasRutaResponse;
import com.nuevocalifornia.transporte.dto.ParaderoCercanoResponse;
import com.nuevocalifornia.transporte.dto.ParaderoResponse;
import com.nuevocalifornia.transporte.dto.PaginaResponse;
import com.nuevocalifornia.transporte.dto.RutaResumenResponse;
import com.nuevocalifornia.transporte.dto.RutaSugeridaResponse;
import com.nuevocalifornia.transporte.service.PasajeroService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
import java.util.List;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping("/api/v1")
@SecurityRequirement(name = "ApiKeyAuth")
public class PasajeroController {

    private final PasajeroService pasajeroService;

    public PasajeroController(PasajeroService pasajeroService) {
        this.pasajeroService = pasajeroService;
    }

    @GetMapping("/rutas")
    public PaginaResponse<RutaResumenResponse> listarRutas(
            @RequestParam(required = false) @Positive Integer empresaId,
            @RequestParam(required = false) @Positive Integer lineaId,
            @PageableDefault(size = 20) Pageable pageable) {
        if (pageable.getPageSize() > 100) {
            throw new IllegalArgumentException("El tamaño máximo de página es 100");
        }
        return PaginaResponse.desde(pasajeroService.listarRutas(empresaId, lineaId, pageable));
    }

    @GetMapping("/rutas/{id}/coordenadas")
    public CoordenadasRutaResponse obtenerCoordenadas(@PathVariable("id") @Positive Integer rutaId) {
        return pasajeroService.obtenerCoordenadas(rutaId);
    }

    @GetMapping("/paraderos")
    public List<ParaderoResponse> listarParaderos(
            @RequestParam(required = false) @Positive Integer rutaId) {
        return pasajeroService.listarParaderos(rutaId);
    }

    @GetMapping("/paraderos/cercanos")
    public List<ParaderoCercanoResponse> paraderosCercanos(
            @RequestParam @DecimalMin("-90.0") @DecimalMax("90.0") double lat,
            @RequestParam @DecimalMin("-180.0") @DecimalMax("180.0") double lng,
            @RequestParam(defaultValue = "3") @Min(1) @Max(50) int limite) {
        return pasajeroService.paraderosCercanos(lat, lng, limite);
    }

    @PostMapping("/rutas/buscar")
    public List<RutaSugeridaResponse> buscarRutas(@Valid @RequestBody BuscarRutasRequest request) {
        return pasajeroService.buscarRutas(request);
    }
}
