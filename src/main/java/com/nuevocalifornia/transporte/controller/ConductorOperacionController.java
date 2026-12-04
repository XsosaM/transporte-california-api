package com.nuevocalifornia.transporte.controller;

import com.nuevocalifornia.transporte.dto.AlertaRutaResponse;
import com.nuevocalifornia.transporte.dto.ConductorDtos.*;
import com.nuevocalifornia.transporte.service.ConductorOperacionService;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1")
public class ConductorOperacionController {

    private final ConductorOperacionService service;

    public ConductorOperacionController(ConductorOperacionService service) {
        this.service = service;
    }

    @PostMapping("/conductor/auth/login")
    public AuthConductorResponse loginConductor(@RequestBody LoginConductorRequest request) {
        return service.loginConductor(request);
    }

    @GetMapping("/conductor/turnos-hoy")
    public List<TurnoConductorDto> getTurnosHoy(
            @RequestParam(required = false) String dni,
            Authentication authentication) {
        boolean esConductor = authentication != null && authentication.getAuthorities().stream()
                .anyMatch(a -> "ROLE_CONDUCTOR".equals(a.getAuthority()));
        String dniEfectivo = esConductor
                ? authentication.getName()
                : ((dni != null && !dni.isBlank()) ? dni : (authentication != null ? authentication.getName() : null));
        return service.obtenerTurnosHoy(dniEfectivo);
    }

    @PostMapping("/conductor/vueltas/{turnoId}/iniciar")
    public TurnoConductorDto iniciarVuelta(@PathVariable int turnoId) {
        return service.iniciarVuelta(turnoId);
    }

    @PostMapping("/conductor/vueltas/{turnoId}/finalizar")
    public ResumenVueltaDto finalizarVuelta(@PathVariable int turnoId) {
        return service.finalizarVuelta(turnoId);
    }

    @PostMapping("/conductor/posiciones")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void enviarPosiciones(@RequestBody PosicionesRequest request) {
        service.registrarPosiciones(request);
    }

    @PostMapping("/conductor/incidencias")
    @ResponseStatus(HttpStatus.CREATED)
    public AlertaRutaResponse reportarIncidencia(@RequestBody IncidenciaConductorRequest request) {
        return service.reportarIncidencia(request);
    }

    @PostMapping("/alertas/pasajero")
    @ResponseStatus(HttpStatus.CREATED)
    public AlertaRutaResponse reportarAlertaPasajero(@RequestBody IncidenciaConductorRequest request) {
        return service.reportarAlertaPasajero(request);
    }

    @PostMapping("/conductor/incidencias/{id}/cerrar")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void cerrarIncidencia(@PathVariable long id) {
        service.cerrarIncidencia(id);
    }

    @GetMapping("/unidades/posicion")
    public List<UnidadPosicionDto> listarPosicionesUnidades(
            @RequestParam(required = false) Integer rutaId) {
        return service.listarPosicionesUnidades(rutaId);
    }

    @PostMapping("/unidades/colaborativo")
    public UnidadPosicionDto registrarBusColaborativo(
            @RequestBody ColaborativoBusRequest request) {
        return service.registrarBusColaborativo(request);
    }

    @DeleteMapping("/unidades/colaborativo/{sessionKey}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void retirarBusColaborativo(@PathVariable String sessionKey) {
        service.retirarBusColaborativo(sessionKey);
    }

    @GetMapping("/unidades/pasajeros-esperando")
    public List<PasajeroEsperandoDto> listarPasajerosEsperando(
            @RequestParam(required = false) Integer rutaId) {
        return service.listarPasajerosEsperando(rutaId);
    }

    @PostMapping("/unidades/pasajeros-esperando")
    public PasajeroEsperandoDto registrarPasajeroEsperando(
            @RequestBody PasajeroEsperandoRequest request) {
        return service.registrarPasajeroEsperando(request);
    }

    @DeleteMapping("/unidades/pasajeros-esperando/{pasajeroKey}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void retirarPasajeroEsperando(@PathVariable String pasajeroKey) {
        service.retirarPasajeroEsperando(pasajeroKey);
    }

    @PostMapping("/unidades/{unidadId}/ocupacion")
    public UnidadPosicionDto actualizarOcupacionUnidad(
            @PathVariable long unidadId,
            @RequestBody OcupacionRequest request) {
        return service.actualizarOcupacionUnidad(unidadId, request != null ? request.ocupacion() : "LIBRE");
    }

    @GetMapping("/unidades/paraderos-seguros")
    public List<ParaderoSeguridadDto> listarParaderosSeguros() {
        return service.listarSeguridadParaderos();
    }

    @PostMapping("/unidades/paraderos-seguros")
    public ParaderoSeguridadDto calificarParaderoSeguro(@RequestBody ParaderoSeguridadRequest request) {
        return service.calificarParaderoSeguridad(request);
    }

    @GetMapping("/app/me")
    public UsuarioAppDto obtenerPerfilActual(Authentication authentication) {
        String nombre = authentication != null ? authentication.getName() : "Pasajero";
        return new UsuarioAppDto(1L, "PASAJERO", nombre, nombre, null, null, "PASSWORD", false);
    }
}
