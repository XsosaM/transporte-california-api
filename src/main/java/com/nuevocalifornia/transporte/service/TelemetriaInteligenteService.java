package com.nuevocalifornia.transporte.service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedDeque;
import java.util.concurrent.atomic.AtomicLong;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import tools.jackson.databind.ObjectMapper;

/**
 * Cliente y Motor del Microservicio de Telemetría Inteligente, ETA Dinámico y Detección Automática en Ruta.
 * Si el nodo externo (:8081 o TELEMETRIA_MS_URL) está activo, delega vía HTTP REST con timeout corto (500ms);
 * de lo contrario, aplica el patrón Circuit Breaker ejecutando el motor de telemetría en memoria sin bloquear ni fallar.
 */
@Service
public class TelemetriaInteligenteService {

    private static final Logger log = LoggerFactory.getLogger(TelemetriaInteligenteService.class);
    private static final ZoneId LIMA = ZoneId.of("America/Lima");

    private final String externalMsUrl;
    private final HttpClient httpClient;
    private final ObjectMapper objectMapper;

    private final Map<String, Deque<PulsoGps>> ventanaPorUnidad = new ConcurrentHashMap<>();
    private final Map<String, Instant> ultimaAlertaPorClave = new ConcurrentHashMap<>();
    private volatile Map<String, Map<String, Object>> demandaPorParadero = new ConcurrentHashMap<>();
    private final Deque<Map<String, Object>> historialNotificaciones = new ConcurrentLinkedDeque<>();
    private final AtomicLong pulsosProcesadosTotal = new AtomicLong(0);
    private final AtomicLong anomaliasDetectadasTotal = new AtomicLong(0);
    private volatile Instant circuitOpenUntil = Instant.EPOCH;

    public record PulsoGps(
            double lat,
            double lng,
            double velocidadKmh,
            double distanciaParaderoM,
            String proximoParadero,
            Instant timestamp
    ) {}

    public TelemetriaInteligenteService(
            @Value("${app.telemetria.ms-url:}") String externalMsUrl,
            ObjectMapper objectMapper) {
        this.externalMsUrl = externalMsUrl != null ? externalMsUrl.trim() : "";
        this.objectMapper = objectMapper;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofMillis(450))
                .build();
    }

    @SuppressWarnings("unchecked")
    public Map<String, Object> analizarPulsoGps(Map<String, Object> payload) {
        // 1. Intentar delegar al microservicio externo (:8081) si está configurado, con Circuit Breaker real (cooldown 60s)
        Instant ahoraCb = Instant.now();
        if (!externalMsUrl.isEmpty() && ahoraCb.isAfter(circuitOpenUntil)) {
            try {
                String jsonBody = objectMapper.writeValueAsString(payload);
                HttpRequest req = HttpRequest.newBuilder()
                        .uri(URI.create(externalMsUrl.replaceAll("/+$", "") + "/api/telemetria/analizar-pulso"))
                        .timeout(Duration.ofMillis(500))
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString(jsonBody))
                        .build();
                HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
                if (resp.statusCode() >= 200 && resp.statusCode() < 300) {
                    return objectMapper.readValue(resp.body(), Map.class);
                }
                circuitOpenUntil = ahoraCb.plusSeconds(60);
            } catch (Exception ignored) {
                // Circuit Breaker OPEN por 60s para no bloquear el pool de conexiones
                circuitOpenUntil = ahoraCb.plusSeconds(60);
            }
        }

        // 2. Ejecución del Motor de Telemetría Inteligente
        pulsosProcesadosTotal.incrementAndGet();

        String unidadKey = String.valueOf(payload.getOrDefault("turnoId", payload.getOrDefault("placa", "unidad-1")));
        String placa = String.valueOf(payload.getOrDefault("placa", "T4A-812"));
        String conductor = String.valueOf(payload.getOrDefault("conductor", "Conductor en servicio"));
        String letra = String.valueOf(payload.getOrDefault("letra", "A"));
        String sentido = String.valueOf(payload.getOrDefault("sentido", "IDA"));
        int rutaId = toInt(payload.get("rutaId"), 1);
        double lat = toDouble(payload.get("lat"), -8.1116);
        double lng = toDouble(payload.get("lng"), -79.0287);
        double velocidadKmh = Math.max(0.0, toDouble(payload.get("velocidadKmh"), 20.0));
        double distanciaParaderoM = Math.max(0.0, toDouble(payload.get("distanciaParaderoM"), 350.0));
        String proximoParadero = String.valueOf(payload.getOrDefault("proximoParadero", "Paradero en ruta"));

        Instant ahora = Instant.now();
        Deque<PulsoGps> ventana = ventanaPorUnidad.computeIfAbsent(unidadKey, k -> new ConcurrentLinkedDeque<>());
        ventana.addLast(new PulsoGps(lat, lng, velocidadKmh, distanciaParaderoM, proximoParadero, ahora));
        while (ventana.size() > 10) {
            ventana.pollFirst();
        }

        double sumaVel = 0.0;
        int conteoVel = 0;
        int pulsosLentosConsecutivos = 0;
        for (PulsoGps p : ventana) {
            if (Duration.between(p.timestamp(), ahora).getSeconds() <= 120) {
                sumaVel += p.velocidadKmh();
                conteoVel++;
                if (p.velocidadKmh() <= 5.5) {
                    pulsosLentosConsecutivos++;
                } else {
                    pulsosLentosConsecutivos = 0;
                }
            }
        }
        double velPromedioVentana = conteoVel > 0 ? (sumaVel / conteoVel) : velocidadKmh;
        double velEfectivaCalculo = velPromedioVentana > 4.5 ? velPromedioVentana : (velocidadKmh > 4.5 ? velocidadKmh : 18.0);

        double factorHorario = calcularFactorHoraPunta(LocalTime.now(LIMA));
        double velAjustadaMMin = (velEfectivaCalculo * 1000.0 / 60.0) / factorHorario;
        int etaDinamicoMin = Math.max(1, (int) Math.ceil(distanciaParaderoM / Math.max(80.0, velAjustadaMMin)));

        String nivelTrafico;
        if (conteoVel >= 2 && velPromedioVentana < 8.0) {
            nivelTrafico = "TRAFICO_PESADO";
        } else if (velPromedioVentana < 18.0 || factorHorario > 1.15) {
            nivelTrafico = "MODERADO";
        } else {
            nivelTrafico = "FLUIDO";
        }

        Map<String, Object> alertaAutomatica = null;
        if (velocidadKmh > 58.0 && puedeEmitirAlerta(unidadKey + ":VELOCIDAD", ahora)) {
            anomaliasDetectadasTotal.incrementAndGet();
            String titulo = "Exceso de velocidad detectado - Línea " + letra + " (Unidad " + placa + ")";
            String desc = String.format(Locale.US,
                    "Telemetría automática detectó circulación a %.0f km/h cerca de %s (%s).",
                    velocidadKmh, proximoParadero, sentido);
            alertaAutomatica = registrarAlertaAutomatica(rutaId, "safety", "high", "EXCESO_VELOCIDAD", titulo, desc, placa, conductor);
        }
        if (pulsosLentosConsecutivos >= 4 && puedeEmitirAlerta(unidadKey + ":TRAFICO", ahora)) {
            anomaliasDetectadasTotal.incrementAndGet();
            String titulo = "Congestión vehicular detectada - Línea " + letra + " (" + sentido + ")";
            String desc = String.format(Locale.US,
                    "Tráfico lento sostenido (%.1f km/h) detectado automáticamente cerca de %s.",
                    velPromedioVentana, proximoParadero);
            Map<String, Object> a = registrarAlertaAutomatica(rutaId, "delay", "medium", "TRAFICO_PESADO", titulo, desc, placa, conductor);
            if (alertaAutomatica == null) alertaAutomatica = a;
        }
        if (distanciaParaderoM > 1600.0 && puedeEmitirAlerta(unidadKey + ":DESVIO", ahora)) {
            anomaliasDetectadasTotal.incrementAndGet();
            String titulo = "Posible desvío de corredor - Línea " + letra + " (Unidad " + placa + ")";
            String desc = String.format(Locale.US,
                    "La unidad se encuentra a %.0f m del paradero oficial más cercano (%s).",
                    distanciaParaderoM, proximoParadero);
            Map<String, Object> a = registrarAlertaAutomatica(rutaId, "route", "medium", "DESVIO", titulo, desc, placa, conductor);
            if (alertaAutomatica == null) alertaAutomatica = a;
        }

        Map<String, Object> respuesta = new LinkedHashMap<>();
        respuesta.put("unidadKey", unidadKey);
        respuesta.put("placa", placa);
        respuesta.put("rutaId", rutaId);
        respuesta.put("letra", letra);
        respuesta.put("velocidadActualKmh", Math.round(velocidadKmh * 10.0) / 10.0);
        respuesta.put("velocidadPromedioVentanaKmh", Math.round(velPromedioVentana * 10.0) / 10.0);
        respuesta.put("factorHoraPunta", factorHorario);
        respuesta.put("nivelTrafico", nivelTrafico);
        respuesta.put("etaDinamicoMin", etaDinamicoMin);
        respuesta.put("proximoParadero", proximoParadero);
        respuesta.put("alertaGenerada", alertaAutomatica != null);
        if (alertaAutomatica != null) {
            respuesta.put("alerta", alertaAutomatica);
        }
        return respuesta;
    }

    public Map<String, Object> analizarDemandaParaderos(List<Map<String, Object>> pasajeros) {
        Map<String, Map<String, Object>> nuevaDemanda = new ConcurrentHashMap<>();
        Map<String, Integer> conteoPorParadero = new LinkedHashMap<>();
        Map<String, String> lineaPorParadero = new LinkedHashMap<>();

        if (pasajeros != null) {
            for (Map<String, Object> p : pasajeros) {
                String paradero = String.valueOf(p.getOrDefault("paraderoNombre", "En corredor de ruta"));
                int cant = Math.max(1, toInt(p.get("cantidadPersonas"), 1));
                String letra = String.valueOf(p.getOrDefault("letra", "A"));
                conteoPorParadero.merge(paradero, cant, Integer::sum);
                lineaPorParadero.putIfAbsent(paradero, letra);
            }
        }

        List<Map<String, Object>> hotspots = new ArrayList<>();
        String paraderoMayor = "Sin cola activa";
        int maxPasajeros = 0;

        for (Map.Entry<String, Integer> entry : conteoPorParadero.entrySet()) {
            String nombre = entry.getKey();
            int total = entry.getValue();
            String nivel = total >= 4 ? "ALTA_DEMANDA" : (total >= 2 ? "DEMANDA_MODERADA" : "NORMAL");

            Map<String, Object> item = new LinkedHashMap<>();
            item.put("paradero", nombre);
            item.put("pasajerosEsperando", total);
            item.put("lineaPrincipal", lineaPorParadero.getOrDefault(nombre, "A"));
            item.put("nivelDemanda", nivel);
            hotspots.add(item);
            nuevaDemanda.put(nombre, item);

            if (total > maxPasajeros) {
                maxPasajeros = total;
                paraderoMayor = nombre + " (" + total + " pas.)";
            }
        }

        this.demandaPorParadero = nuevaDemanda;

        hotspots.sort((a, b) -> Integer.compare(
                toInt(b.get("pasajerosEsperando"), 0),
                toInt(a.get("pasajerosEsperando"), 0)));

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("paraderosConDemanda", hotspots.size());
        res.put("totalPasajerosEnVia", conteoPorParadero.values().stream().mapToInt(Integer::intValue).sum());
        res.put("paraderoMayorDemanda", paraderoMayor);
        res.put("hotspots", hotspots);
        return res;
    }

    public Map<String, Object> obtenerResumenTelemetria() {
        Instant ahora = Instant.now();
        ventanaPorUnidad.entrySet().removeIf(e -> {
            PulsoGps ult = e.getValue().peekLast();
            return ult == null || Duration.between(ult.timestamp(), ahora).getSeconds() > 120;
        });
        ultimaAlertaPorClave.entrySet().removeIf(e ->
                Duration.between(e.getValue(), ahora).getSeconds() > 600);

        double sumaVel = 0.0;
        int unidadesActivas = 0;
        for (Deque<PulsoGps> d : ventanaPorUnidad.values()) {
            PulsoGps ult = d.peekLast();
            if (ult != null) {
                sumaVel += ult.velocidadKmh();
                unidadesActivas++;
            }
        }
        double velFlota = unidadesActivas > 0 ? Math.round((sumaVel / unidadesActivas) * 10.0) / 10.0 : 0.0;
        double factorHorario = calcularFactorHoraPunta(LocalTime.now(LIMA));

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("servicio", "Microservicio de Telemetría Inteligente, ETA Dinámico y Anomalías");
        res.put("version", "2.0.0");
        res.put("status", "UP");
        res.put("unidadesAnalizadasEnVivo", unidadesActivas);
        res.put("velocidadPromedioFlotaKmh", velFlota);
        res.put("factorHoraPuntaTrujillo", factorHorario);
        res.put("estadoTraficoCorredor", factorHorario > 1.15 ? "HORA_PUNTA" : "NORMAL");
        res.put("pulsosProcesadosTotal", pulsosProcesadosTotal.get());
        res.put("anomaliasDetectadasTotal", anomaliasDetectadasTotal.get());
        res.put("demandaParaderos", new ArrayList<>(demandaPorParadero.values()));
        res.put("ultimasNotificaciones", historialNotificaciones.stream().limit(15).toList());
        return res;
    }

    public List<Map<String, Object>> obtenerHistorialNotificaciones() {
        return new ArrayList<>(historialNotificaciones);
    }

    public Map<String, Object> registrarNotificacionManual(Map<String, Object> payload, String tipoDefecto, String canalDefecto) {
        String id = UUID.randomUUID().toString().substring(0, 8);
        Map<String, Object> notif = new LinkedHashMap<>();
        notif.put("id", id);
        notif.put("tipo", payload.getOrDefault("tipo", tipoDefecto));
        notif.put("titulo", payload.getOrDefault("titulo", "Alerta Operativa: " + payload.getOrDefault("tipo", tipoDefecto)));
        notif.put("mensaje", payload.getOrDefault("descripcion", payload.getOrDefault("mensaje", "Evento registrado por microservicio")));
        notif.put("placa", payload.getOrDefault("placa", "T4A-812"));
        notif.put("conductor", payload.getOrDefault("conductor", "En servicio"));
        notif.put("severidad", payload.getOrDefault("severidad", "MEDIA"));
        notif.put("canal", canalDefecto);
        notif.put("timestamp", LocalDateTime.now(LIMA).toString());
        notif.put("estado", "EMITIDA");

        historialNotificaciones.addFirst(notif);
        while (historialNotificaciones.size() > 100) {
            historialNotificaciones.pollLast();
        }
        return notif;
    }

    private double calcularFactorHoraPunta(LocalTime horaLima) {
        int minDia = horaLima.getHour() * 60 + horaLima.getMinute();
        boolean puntaManana = minDia >= (7 * 60) && minDia <= (9 * 60);
        boolean puntaMediodia = minDia >= (12 * 60 + 30) && minDia <= (14 * 60 + 30);
        boolean puntaNoche = minDia >= (18 * 60) && minDia <= (20 * 60 + 30);
        if (puntaManana || puntaNoche) return 1.28;
        if (puntaMediodia) return 1.16;
        return 1.0;
    }

    private boolean puedeEmitirAlerta(String clave, Instant ahora) {
        final boolean[] permitida = {false};
        ultimaAlertaPorClave.compute(clave, (k, previa) -> {
            if (previa != null && Duration.between(previa, ahora).getSeconds() < 180) {
                return previa;
            }
            permitida[0] = true;
            return ahora;
        });
        return permitida[0];
    }

    private Map<String, Object> registrarAlertaAutomatica(
            int rutaId,
            String categoria,
            String severidad,
            String tipo,
            String titulo,
            String descripcion,
            String placa,
            String conductor) {
        Map<String, Object> notifPayload = new LinkedHashMap<>();
        notifPayload.put("tipo", tipo);
        notifPayload.put("titulo", titulo);
        notifPayload.put("descripcion", descripcion);
        notifPayload.put("placa", placa);
        notifPayload.put("conductor", conductor);
        notifPayload.put("severidad", severidad.toUpperCase(Locale.ROOT));
        Map<String, Object> notif = registrarNotificacionManual(notifPayload, tipo, "TELEMETRIA_AUTOMATICA");

        log.info("[TELEMETRIA INTELIGENTE] >>> Alerta automática generada: {} | {}", titulo, descripcion);

        Map<String, Object> alerta = new LinkedHashMap<>();
        alerta.put("idNotificacion", notif.get("id"));
        alerta.put("rutaId", rutaId);
        alerta.put("categoria", categoria);
        alerta.put("severidad", severidad);
        alerta.put("tipo", tipo);
        alerta.put("titulo", titulo);
        alerta.put("descripcion", descripcion);
        return alerta;
    }

    private static double toDouble(Object val, double def) {
        if (val instanceof Number n) return n.doubleValue();
        if (val != null) {
            try { return Double.parseDouble(String.valueOf(val)); } catch (Exception ignored) {}
        }
        return def;
    }

    private static int toInt(Object val, int def) {
        if (val instanceof Number n) return n.intValue();
        if (val != null) {
            try { return Integer.parseInt(String.valueOf(val)); } catch (Exception ignored) {}
        }
        return def;
    }
}
