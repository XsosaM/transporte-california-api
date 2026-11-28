package com.nuevocalifornia.transporte.controller;

import com.nuevocalifornia.transporte.service.TelemetriaInteligenteService;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@CrossOrigin(origins = "*")
public class TelemetriaMicroservicioController {

    private final TelemetriaInteligenteService telemetriaService;

    public TelemetriaMicroservicioController(TelemetriaInteligenteService telemetriaService) {
        this.telemetriaService = telemetriaService;
    }

    @GetMapping({
            "/api/telemetria/estado",
            "/api/telemetria/resumen",
            "/api/v1/telemetria/estado",
            "/api/v1/telemetria/resumen",
            "/api/notificaciones/estado"
    })
    public ResponseEntity<Map<String, Object>> obtenerEstadoResumen() {
        return ResponseEntity.ok(telemetriaService.obtenerResumenTelemetria());
    }

    @PostMapping({"/api/telemetria/analizar-pulso", "/api/v1/telemetria/analizar-pulso"})
    public ResponseEntity<Map<String, Object>> analizarPulso(@RequestBody Map<String, Object> payload) {
        return ResponseEntity.ok(telemetriaService.analizarPulsoGps(payload));
    }

    @PostMapping({"/api/telemetria/analizar-demanda", "/api/v1/telemetria/analizar-demanda"})
    public ResponseEntity<Map<String, Object>> analizarDemanda(@RequestBody List<Map<String, Object>> pasajeros) {
        return ResponseEntity.ok(telemetriaService.analizarDemandaParaderos(pasajeros));
    }

    @GetMapping({"/api/telemetria/demanda-paraderos", "/api/v1/telemetria/demanda-paraderos"})
    public ResponseEntity<Map<String, Object>> obtenerDemanda() {
        return ResponseEntity.ok(telemetriaService.obtenerResumenTelemetria());
    }

    @GetMapping("/api/notificaciones/historial")
    public ResponseEntity<List<Map<String, Object>>> obtenerHistorialNotificaciones() {
        return ResponseEntity.ok(telemetriaService.obtenerHistorialNotificaciones());
    }

    @PostMapping("/api/notificaciones/incidencia")
    public ResponseEntity<Map<String, Object>> registrarIncidencia(@RequestBody Map<String, Object> payload) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(telemetriaService.registrarNotificacionManual(payload, "INCIDENCIA", "DASHBOARD_CENTRAL"));
    }

    @PostMapping("/api/notificaciones/alerta-pasajero")
    public ResponseEntity<Map<String, Object>> registrarAlertaPasajero(@RequestBody Map<String, Object> payload) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(telemetriaService.registrarNotificacionManual(payload, "ALERTA_PASAJERO", "RADAR_CONDUCTOR"));
    }
}
