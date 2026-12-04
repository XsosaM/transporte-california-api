package com.nuevocalifornia.transporte.service;

import com.nuevocalifornia.transporte.dto.ConductorDtos.UnidadPosicionDto;
import java.sql.Date;
import java.sql.Time;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
public class DjangoIntegracionService {

    private final NamedParameterJdbcTemplate jdbc;
    private final PasswordEncoder passwordEncoder;
    private final ConductorOperacionService conductorOperacionService;

    public DjangoIntegracionService(
            NamedParameterJdbcTemplate jdbc,
            PasswordEncoder passwordEncoder,
            ConductorOperacionService conductorOperacionService) {
        this.jdbc = jdbc;
        this.passwordEncoder = passwordEncoder;
        this.conductorOperacionService = conductorOperacionService;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void asegurarEsquemaUsuariosConductores() {
        try {
            Integer maxLen = jdbc.queryForObject("""
                    SELECT character_maximum_length
                    FROM information_schema.columns
                    WHERE table_name = 'usuarios_conductores' AND column_name = 'username'
                    """, new MapSqlParameterSource(), Integer.class);
            if (maxLen != null && maxLen < 120) {
                jdbc.getJdbcOperations().execute(
                        "ALTER TABLE usuarios_conductores ALTER COLUMN username TYPE VARCHAR(120)");
            }
        } catch (Exception ignored) {
            // Ya soporta correos/usuarios largos o no requiere migración
        }
    }

    public record UnidadSyncRequest(
            String unitCode,
            String plate,
            Integer capacity,
            LocalDate soatExpiry,
            LocalDate technicalReviewExpiry,
            String status) {
    }

    public record ConductorSyncRequest(
            String documentNumber,
            String fullName,
            String phone,
            String licenseNumber,
            LocalDate licenseExpiry,
            String status,
            String appUsername,
            String appPassword) {
    }

    public record TurnoSyncRequest(
            LocalDate serviceDate,
            String routeCode,
            Integer rutaId,
            String driverDni,
            String vehiclePlate,
            LocalTime plannedDeparture,
            LocalTime estimatedArrival,
            LocalTime actualDeparture,
            LocalTime actualArrival,
            String status) {
    }

    @Transactional(readOnly = true)
    public Map<String, Object> obtenerEstadoSincronizacion() {
        List<Map<String, Object>> rutas = jdbc.queryForList("""
                SELECT r.id, l.letra_identificador, upper(r.sentido) AS sentido,
                       l.letra_identificador || '-' || upper(r.sentido) AS codigo,
                       'Línea ' || l.letra_identificador || ' (' || initcap(r.sentido) || ')' AS nombre,
                       l.color_ruta AS color, r.tarifa_regular, r.activa,
                       round((ST_Length(r.geom_trazado::geography) / 1000.0)::numeric, 2) AS distancia_km
                FROM rutas r
                JOIN lineas l ON l.id = r.linea_id
                ORDER BY r.id
                """, new MapSqlParameterSource());

        List<Map<String, Object>> paraderos = jdbc.queryForList("""
                SELECT rp.ruta_id, rp.orden, p.id AS paradero_id, p.nombre, p.referencia,
                       round(ST_Y(p.geom_ubicacion)::numeric, 6) AS latitud,
                       round(ST_X(p.geom_ubicacion)::numeric, 6) AS longitud
                FROM ruta_paraderos rp
                JOIN paraderos p ON p.id = rp.paradero_id
                ORDER BY rp.ruta_id, rp.orden
                """, new MapSqlParameterSource());

        List<Map<String, Object>> unidades = jdbc.queryForList("""
                SELECT id, numero_padron, placa, capacidad_pasajeros,
                       fecha_soat_vencimiento, fecha_revision_tecnica_vencimiento, estado
                FROM unidades
                ORDER BY id
                """, new MapSqlParameterSource());

        List<Map<String, Object>> conductores = jdbc.queryForList("""
                SELECT p.id, p.dni, p.nombres, p.apellidos, p.numero_licencia,
                       p.licencia_categoria, p.licencia_vencimiento, p.telefono, p.estado,
                       uc.username AS app_username
                FROM personal p
                LEFT JOIN usuarios_conductores uc ON uc.personal_id = p.id
                WHERE p.rol = 'Conductor'
                ORDER BY p.id
                """, new MapSqlParameterSource());

        List<Map<String, Object>> turnos = jdbc.queryForList("""
                SELECT pt.id, pt.ruta_id, l.letra_identificador || '-' || upper(r.sentido) AS ruta_codigo,
                       u.placa AS unidad_placa, p.dni AS conductor_dni,
                       pt.fecha, pt.hora_salida_programada, pt.hora_llegada_estimada,
                       pt.hora_salida_real, pt.hora_llegada_real, pt.estado
                FROM programacion_turnos pt
                JOIN rutas r ON r.id = pt.ruta_id
                JOIN lineas l ON l.id = r.linea_id
                JOIN unidades u ON u.id = pt.unidad_id
                JOIN personal p ON p.id = pt.personal_id
                ORDER BY pt.fecha DESC, pt.hora_salida_programada ASC
                LIMIT 100
                """, new MapSqlParameterSource());

        List<Map<String, Object>> incidencias = listarIncidencias();
        List<UnidadPosicionDto> posiciones = conductorOperacionService.listarPosicionesUnidades(null);
        var pasajerosEsperando = conductorOperacionService.listarPasajerosEsperando(null);

        return Map.of(
                "rutas", rutas,
                "paraderos", paraderos,
                "unidades", unidades,
                "conductores", conductores,
                "turnos", turnos,
                "incidencias", incidencias,
                "posicionesEnVivo", posiciones,
                "pasajerosEsperando", pasajerosEsperando);
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listarIncidencias() {
        return jdbc.queryForList("""
                SELECT a.id, a.incidencia_django_id, a.ruta_id,
                       l.letra_identificador || '-' || upper(r.sentido) AS ruta_codigo,
                       a.categoria, a.severidad, a.titulo, a.descripcion,
                       a.ubicacion, a.vigente_desde, a.vigente_hasta, a.activa,
                       a.creado_en, a.actualizado_en
                FROM alertas_ruta a
                JOIN rutas r ON r.id = a.ruta_id
                JOIN lineas l ON l.id = r.linea_id
                ORDER BY a.actualizado_en DESC, a.id DESC
                LIMIT 100
                """, new MapSqlParameterSource());
    }

    @Transactional
    public Map<String, Object> sincronizarUnidad(UnidadSyncRequest req) {
        String placa = req.plate() != null ? req.plate().trim().toUpperCase(Locale.ROOT) : "";
        String padron = StringUtils.hasText(req.unitCode()) ? req.unitCode().trim() : "01";
        if (padron.length() > 10) padron = padron.substring(0, 10);
        if (placa.length() > 10) placa = placa.substring(0, 10);

        String estadoBd = switch (req.status() != null ? req.status().toLowerCase(Locale.ROOT) : "active") {
            case "maintenance", "en mantenimiento" -> "En mantenimiento";
            case "inactive", "inactiva", "de baja" -> "De baja";
            case "suspended", "suspendido" -> "Suspendido";
            default -> "Activo";
        };

        LocalDate soat = req.soatExpiry() != null ? req.soatExpiry() : LocalDate.now().plusYears(1);
        LocalDate rev = req.technicalReviewExpiry() != null ? req.technicalReviewExpiry() : LocalDate.now().plusYears(1);
        int cap = req.capacity() != null && req.capacity() > 0 ? req.capacity() : 30;

        List<Integer> existentes = jdbc.queryForList(
                "SELECT id FROM unidades WHERE upper(placa) = :placa LIMIT 1",
                new MapSqlParameterSource("placa", placa),
                Integer.class);

        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("padron", padron)
                .addValue("placa", placa)
                .addValue("cap", cap)
                .addValue("soat", Date.valueOf(soat))
                .addValue("rev", Date.valueOf(rev))
                .addValue("estado", estadoBd);

        Integer id;
        if (!existentes.isEmpty()) {
            id = existentes.getFirst();
            params.addValue("id", id);
            jdbc.update("""
                    UPDATE unidades
                    SET numero_padron = :padron,
                        capacidad_pasajeros = :cap,
                        fecha_soat_vencimiento = :soat,
                        fecha_revision_tecnica_vencimiento = :rev,
                        estado = :estado
                    WHERE id = :id
                    """, params);
        } else {
            id = jdbc.queryForObject("""
                    INSERT INTO unidades (
                        empresa_id, linea_id, numero_padron, placa,
                        capacidad_pasajeros, fecha_soat_vencimiento,
                        fecha_revision_tecnica_vencimiento, estado
                    ) VALUES (1, 1, :padron, :placa, :cap, :soat, :rev, :estado)
                    RETURNING id
                    """, params, Integer.class);
        }
        if (id != null && !"Activo".equalsIgnoreCase(estadoBd)) {
            jdbc.update("""
                    UPDATE programacion_turnos
                    SET estado = 'Cancelado',
                        hora_llegada_real = COALESCE(hora_llegada_real, CURRENT_TIME)
                    WHERE unidad_id = :uid
                      AND estado IN ('Programado', 'En curso')
                    """, new MapSqlParameterSource("uid", id));
            conductorOperacionService.retirarPosicionPorUnidad(id.longValue());
        }
        return Map.of("id", id != null ? id : 0, "placa", placa, "estado", estadoBd);
    }

    @Transactional
    public Map<String, Object> sincronizarConductor(ConductorSyncRequest req) {
        String dni = req.documentNumber() != null ? req.documentNumber().replaceAll("[^0-9]", "") : "";
        if (dni.length() > 8) dni = dni.substring(0, 8);
        while (dni.length() < 8) dni = "0" + dni;

        String fullName = StringUtils.hasText(req.fullName()) ? req.fullName().trim() : "Conductor Nuevo";
        String nombres = fullName;
        String apellidos = "California";
        int spaceIdx = fullName.indexOf(' ');
        if (spaceIdx > 0) {
            nombres = fullName.substring(0, spaceIdx).trim();
            apellidos = fullName.substring(spaceIdx + 1).trim();
        }

        String estadoBd = switch (req.status() != null ? req.status().toLowerCase(Locale.ROOT) : "active") {
            case "suspended", "suspendido" -> "Suspendido";
            case "inactive", "inactivo", "baja" -> "Baja";
            default -> "Activo";
        };

        String licNum = StringUtils.hasText(req.licenseNumber()) ? req.licenseNumber().trim() : ("Q" + dni);
        if (licNum.length() > 20) licNum = licNum.substring(0, 20);
        LocalDate licVenc = req.licenseExpiry() != null ? req.licenseExpiry() : LocalDate.now().plusYears(2);
        String tel = StringUtils.hasText(req.phone()) ? req.phone().trim() : "900000000";

        List<Integer> existentes = jdbc.queryForList(
                "SELECT id FROM personal WHERE dni = :dni LIMIT 1",
                new MapSqlParameterSource("dni", dni),
                Integer.class);

        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("dni", dni)
                .addValue("nombres", nombres)
                .addValue("apellidos", apellidos)
                .addValue("licNum", licNum)
                .addValue("licVenc", Date.valueOf(licVenc))
                .addValue("tel", tel)
                .addValue("estado", estadoBd);

        Integer personalId;
        if (!existentes.isEmpty()) {
            personalId = existentes.getFirst();
            params.addValue("id", personalId);
            jdbc.update("""
                    UPDATE personal
                    SET nombres = :nombres,
                        apellidos = :apellidos,
                        rol = 'Conductor',
                        numero_licencia = :licNum,
                        licencia_categoria = COALESCE(licencia_categoria, 'A-IIIb'),
                        licencia_vencimiento = :licVenc,
                        telefono = :tel,
                        estado = :estado
                    WHERE id = :id
                    """, params);
        } else {
            personalId = jdbc.queryForObject("""
                    INSERT INTO personal (
                        empresa_id, dni, nombres, apellidos, rol,
                        numero_licencia, licencia_categoria, licencia_vencimiento,
                        telefono, estado
                    ) VALUES (1, :dni, :nombres, :apellidos, 'Conductor', :licNum, 'A-IIIb', :licVenc, :tel, :estado)
                    RETURNING id
                    """, params, Integer.class);
        }

        String usernameAsignado = StringUtils.hasText(req.appUsername())
                ? req.appUsername().trim().toLowerCase(Locale.ROOT)
                : dni;
        if (usernameAsignado.length() > 120) {
            usernameAsignado = usernameAsignado.substring(0, 120);
        }
        String passwordAsignado = StringUtils.hasText(req.appPassword())
                ? req.appPassword()
                : null;
        boolean cuentaActiva = "Activo".equalsIgnoreCase(estadoBd);

        if (personalId != null) {
            List<Integer> cuentas = jdbc.queryForList(
                    "SELECT id FROM usuarios_conductores WHERE personal_id = :pid LIMIT 1",
                    new MapSqlParameterSource("pid", personalId),
                    Integer.class);
            if (cuentas.isEmpty()) {
                String claveInicial = passwordAsignado != null ? passwordAsignado : dni;
                jdbc.update("""
                        INSERT INTO usuarios_conductores (personal_id, username, password_hash, activo, creado_en, actualizado_en)
                        VALUES (:pid, :username, :hash, :activo, now(), now())
                        """, new MapSqlParameterSource()
                        .addValue("pid", personalId)
                        .addValue("username", usernameAsignado)
                        .addValue("hash", passwordEncoder.encode(claveInicial))
                        .addValue("activo", cuentaActiva));
            } else {
                Integer ucId = cuentas.getFirst();
                if (passwordAsignado != null) {
                    jdbc.update("""
                            UPDATE usuarios_conductores
                            SET username = CASE WHEN :hasCustomUser THEN :username ELSE username END,
                                password_hash = :hash,
                                activo = :activo,
                                actualizado_en = now()
                            WHERE id = :ucId
                            """, new MapSqlParameterSource()
                            .addValue("ucId", ucId)
                            .addValue("hasCustomUser", StringUtils.hasText(req.appUsername()))
                            .addValue("username", usernameAsignado)
                            .addValue("hash", passwordEncoder.encode(passwordAsignado))
                            .addValue("activo", cuentaActiva));
                } else {
                    jdbc.update("""
                            UPDATE usuarios_conductores
                            SET username = CASE WHEN :hasCustomUser THEN :username ELSE username END,
                                activo = :activo,
                                actualizado_en = now()
                            WHERE id = :ucId
                            """, new MapSqlParameterSource()
                            .addValue("ucId", ucId)
                            .addValue("hasCustomUser", StringUtils.hasText(req.appUsername()))
                            .addValue("username", usernameAsignado)
                            .addValue("activo", cuentaActiva));
                }
            }
        }

        if (personalId != null && !cuentaActiva) {
            jdbc.update("""
                    UPDATE programacion_turnos
                    SET estado = 'Cancelado',
                        hora_llegada_real = COALESCE(hora_llegada_real, CURRENT_TIME)
                    WHERE personal_id = :pid
                      AND estado IN ('Programado', 'En curso')
                    """, new MapSqlParameterSource("pid", personalId));
        }

        return Map.of(
                "id", personalId != null ? personalId : 0,
                "dni", dni,
                "appUsername", usernameAsignado,
                "estado", estadoBd);
    }

    @Transactional
    public Map<String, Object> sincronizarTurno(TurnoSyncRequest req) {
        LocalDate fecha = req.serviceDate() != null ? req.serviceDate() : LocalDate.now();
        LocalTime salProg = req.plannedDeparture() != null ? req.plannedDeparture().withSecond(0).withNano(0) : LocalTime.of(7, 0);
        LocalTime llegEst = req.estimatedArrival() != null && req.estimatedArrival().isAfter(salProg)
                ? req.estimatedArrival().withSecond(0).withNano(0)
                : salProg.plusMinutes(55);

        Integer rutaId = resolverRutaId(req.rutaId(), req.routeCode());
        Integer unidadId = resolverUnidadId(req.vehiclePlate());
        Integer personalId = resolverPersonalId(req.driverDni());

        String estadoBd = switch (req.status() != null ? req.status().toLowerCase(Locale.ROOT) : "scheduled") {
            case "in_progress", "en curso", "en ruta" -> "En curso";
            case "completed", "completado", "finalizado" -> "Completado";
            case "cancelled", "cancelado" -> "Cancelado";
            case "incidencia" -> "Incidencia";
            default -> "Programado";
        };

        List<Integer> existentes = jdbc.queryForList("""
                SELECT id FROM programacion_turnos
                WHERE fecha = :fecha AND personal_id = :personalId AND hora_salida_programada = :salProg
                LIMIT 1
                """, new MapSqlParameterSource()
                .addValue("fecha", Date.valueOf(fecha))
                .addValue("personalId", personalId)
                .addValue("salProg", Time.valueOf(salProg)),
                Integer.class);

        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("rutaId", rutaId)
                .addValue("unidadId", unidadId)
                .addValue("personalId", personalId)
                .addValue("fecha", Date.valueOf(fecha))
                .addValue("salProg", Time.valueOf(salProg))
                .addValue("llegEst", Time.valueOf(llegEst))
                .addValue("salReal", req.actualDeparture() != null ? Time.valueOf(req.actualDeparture().withNano(0)) : null)
                .addValue("llegReal", req.actualArrival() != null ? Time.valueOf(req.actualArrival().withNano(0)) : null)
                .addValue("estado", estadoBd);

        Integer turnoId;
        if (!existentes.isEmpty()) {
            turnoId = existentes.getFirst();
            params.addValue("id", turnoId);
            jdbc.update("""
                    UPDATE programacion_turnos
                    SET ruta_id = :rutaId,
                        unidad_id = :unidadId,
                        hora_llegada_estimada = :llegEst,
                        hora_salida_real = COALESCE(:salReal, hora_salida_real),
                        hora_llegada_real = COALESCE(:llegReal, hora_llegada_real),
                        estado = :estado
                    WHERE id = :id
                    """, params);
        } else {
            turnoId = jdbc.queryForObject("""
                    INSERT INTO programacion_turnos (
                        ruta_id, unidad_id, personal_id, fecha,
                        hora_salida_programada, hora_llegada_estimada,
                        hora_salida_real, hora_llegada_real, estado
                    ) VALUES (
                        :rutaId, :unidadId, :personalId, :fecha,
                        :salProg, :llegEst, :salReal, :llegReal, :estado
                    ) RETURNING id
                    """, params, Integer.class);
        }

        if (turnoId != null && "En curso".equals(estadoBd)) {
            conductorOperacionService.iniciarVuelta(turnoId);
        } else if (turnoId != null && "Completado".equals(estadoBd)) {
            conductorOperacionService.finalizarVuelta(turnoId);
        } else if (turnoId != null && "Cancelado".equals(estadoBd)) {
            conductorOperacionService.finalizarTurnoEnMemoria(turnoId);
        }

        return Map.of("turnoId", turnoId != null ? turnoId : 0, "estado", estadoBd);
    }

    @Transactional
    public Map<String, Object> restablecerOperacionHoy() {
        LocalDate hoy = LocalDate.now(java.time.ZoneId.of("America/Lima"));
        int alertasEliminadas = jdbc.update(
                "DELETE FROM alertas_ruta WHERE incidencia_django_id >= 900000",
                new MapSqlParameterSource());
        int turnosRestablecidos = jdbc.update("""
                UPDATE programacion_turnos
                SET estado = 'Programado',
                    hora_salida_real = NULL,
                    hora_llegada_real = NULL
                WHERE fecha = :hoy
                """, new MapSqlParameterSource("hoy", Date.valueOf(hoy)));
        conductorOperacionService.limpiarPosicionesYTurnosFinalizados();
        return Map.of(
                "fecha", hoy.toString(),
                "alertasAutomaticasEliminadas", alertasEliminadas,
                "turnosRestablecidos", turnosRestablecidos);
    }

    private Integer resolverRutaId(Integer rutaId, String routeCode) {
        if (rutaId != null) {
            List<Integer> ids = jdbc.queryForList(
                    "SELECT id FROM rutas WHERE id = :id AND activa = true",
                    new MapSqlParameterSource("id", rutaId), Integer.class);
            if (!ids.isEmpty()) return ids.getFirst();
        }
        if (StringUtils.hasText(routeCode)) {
            String code = routeCode.trim().toUpperCase(Locale.ROOT);
            List<Integer> ids = jdbc.queryForList("""
                    SELECT r.id FROM rutas r
                    JOIN lineas l ON l.id = r.linea_id
                    WHERE r.activa = true
                      AND (upper(l.letra_identificador || '-' || r.sentido) = :code
                           OR upper(l.letra_identificador) = :code)
                    ORDER BY r.id LIMIT 1
                    """, new MapSqlParameterSource("code", code), Integer.class);
            if (!ids.isEmpty()) return ids.getFirst();
        }
        return jdbc.queryForObject("SELECT id FROM rutas WHERE activa = true ORDER BY id LIMIT 1",
                new MapSqlParameterSource(), Integer.class);
    }

    private Integer resolverUnidadId(String plate) {
        if (StringUtils.hasText(plate)) {
            List<Integer> ids = jdbc.queryForList(
                    "SELECT id FROM unidades WHERE upper(placa) = :placa LIMIT 1",
                    new MapSqlParameterSource("placa", plate.trim().toUpperCase(Locale.ROOT)),
                    Integer.class);
            if (!ids.isEmpty()) return ids.getFirst();
        }
        return jdbc.queryForObject("SELECT id FROM unidades WHERE estado = 'Activo' ORDER BY id LIMIT 1",
                new MapSqlParameterSource(), Integer.class);
    }

    @Transactional
    public Map<String, Object> eliminarConductor(String dniRaw) {
        String dni = dniRaw != null ? dniRaw.replaceAll("[^0-9]", "") : "";
        if (dni.length() > 8) dni = dni.substring(0, 8);
        while (dni.length() < 8) dni = "0" + dni;

        List<Integer> ids = jdbc.queryForList(
                "SELECT id FROM personal WHERE dni = :dni AND rol = 'Conductor' LIMIT 1",
                new MapSqlParameterSource("dni", dni),
                Integer.class);
        if (ids.isEmpty()) {
            return Map.of("eliminado", true, "dni", dni);
        }
        Integer pid = ids.getFirst();
        Integer turnosCount = jdbc.queryForObject(
                "SELECT count(*) FROM programacion_turnos WHERE personal_id = :pid",
                new MapSqlParameterSource("pid", pid),
                Integer.class);
        if (turnosCount != null && turnosCount > 0) {
            return Map.of("eliminado", false, "dni", dni, "motivo", "El conductor tiene turnos asociados");
        }
        jdbc.update("DELETE FROM usuarios_conductores WHERE personal_id = :pid",
                new MapSqlParameterSource("pid", pid));
        jdbc.update("DELETE FROM personal WHERE id = :pid",
                new MapSqlParameterSource("pid", pid));
        return Map.of("eliminado", true, "dni", dni);
    }

    @Transactional
    public Map<String, Object> eliminarUnidad(String placaRaw) {
        String placa = placaRaw != null ? placaRaw.trim().toUpperCase(Locale.ROOT) : "";
        List<Integer> ids = jdbc.queryForList(
                "SELECT id FROM unidades WHERE upper(placa) = :placa LIMIT 1",
                new MapSqlParameterSource("placa", placa),
                Integer.class);
        if (ids.isEmpty()) {
            return Map.of("eliminado", true, "placa", placa);
        }
        Integer uid = ids.getFirst();
        Integer turnosCount = jdbc.queryForObject(
                "SELECT count(*) FROM programacion_turnos WHERE unidad_id = :uid",
                new MapSqlParameterSource("uid", uid),
                Integer.class);
        if (turnosCount != null && turnosCount > 0) {
            return Map.of("eliminado", false, "placa", placa, "motivo", "La unidad tiene turnos asociados");
        }
        jdbc.update("DELETE FROM unidades WHERE id = :uid",
                new MapSqlParameterSource("uid", uid));
        return Map.of("eliminado", true, "placa", placa);
    }

    @Transactional
    public Map<String, Object> eliminarTurno(LocalDate fecha, String driverDni, LocalTime horaSalida) {
        String dni = driverDni != null ? driverDni.replaceAll("[^0-9]", "") : "";
        if (dni.length() > 8) dni = dni.substring(0, 8);
        while (dni.length() < 8) dni = "0" + dni;

        int deleted = jdbc.update("""
                DELETE FROM programacion_turnos
                WHERE fecha = :fecha
                  AND hora_salida_programada = :hora
                  AND personal_id IN (SELECT id FROM personal WHERE dni = :dni)
                """, new MapSqlParameterSource()
                .addValue("fecha", Date.valueOf(fecha))
                .addValue("hora", Time.valueOf(horaSalida.withSecond(0).withNano(0)))
                .addValue("dni", dni));
        return Map.of("eliminado", deleted > 0, "registrosEliminados", deleted);
    }

    private Integer resolverPersonalId(String dni) {
        if (StringUtils.hasText(dni)) {
            List<Integer> ids = jdbc.queryForList(
                    "SELECT id FROM personal WHERE dni = :dni AND rol = 'Conductor' LIMIT 1",
                    new MapSqlParameterSource("dni", dni.trim()),
                    Integer.class);
            if (!ids.isEmpty()) return ids.getFirst();
        }
        return jdbc.queryForObject("SELECT id FROM personal WHERE rol = 'Conductor' AND estado = 'Activo' ORDER BY id LIMIT 1",
                new MapSqlParameterSource(), Integer.class);
    }
}
