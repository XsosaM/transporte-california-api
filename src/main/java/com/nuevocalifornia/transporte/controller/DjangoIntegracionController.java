package com.nuevocalifornia.transporte.controller;

import com.nuevocalifornia.transporte.service.DjangoIntegracionService;
import com.nuevocalifornia.transporte.service.DjangoIntegracionService.ConductorSyncRequest;
import com.nuevocalifornia.transporte.service.DjangoIntegracionService.TurnoSyncRequest;
import com.nuevocalifornia.transporte.service.DjangoIntegracionService.UnidadSyncRequest;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/integraciones/django")
public class DjangoIntegracionController {

    private final DjangoIntegracionService service;

    public DjangoIntegracionController(DjangoIntegracionService service) {
        this.service = service;
    }

    @GetMapping("/sincronizacion")
    public Map<String, Object> obtenerEstadoSincronizacion() {
        return service.obtenerEstadoSincronizacion();
    }

    @GetMapping("/incidencias")
    public List<Map<String, Object>> listarIncidencias() {
        return service.listarIncidencias();
    }

    @PostMapping("/unidades")
    public Map<String, Object> sincronizarUnidad(@RequestBody UnidadSyncRequest request) {
        return service.sincronizarUnidad(request);
    }

    @PostMapping("/conductores")
    public Map<String, Object> sincronizarConductor(@RequestBody ConductorSyncRequest request) {
        return service.sincronizarConductor(request);
    }

    @PostMapping("/turnos")
    public Map<String, Object> sincronizarTurno(@RequestBody TurnoSyncRequest request) {
        return service.sincronizarTurno(request);
    }

    @DeleteMapping("/conductores/{dni}")
    public Map<String, Object> eliminarConductor(@PathVariable String dni) {
        return service.eliminarConductor(dni);
    }

    @DeleteMapping("/unidades/{placa}")
    public Map<String, Object> eliminarUnidad(@PathVariable String placa) {
        return service.eliminarUnidad(placa);
    }

    @DeleteMapping("/turnos")
    public Map<String, Object> eliminarTurno(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fecha,
            @RequestParam String driverDni,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.TIME) LocalTime horaSalida) {
        return service.eliminarTurno(fecha, driverDni, horaSalida);
    }

    @PostMapping("/restablecer-operacion")
    public Map<String, Object> restablecerOperacionHoy() {
        return service.restablecerOperacionHoy();
    }
}
