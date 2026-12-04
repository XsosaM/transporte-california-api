package com.nuevocalifornia.transporte.service;

import com.nuevocalifornia.transporte.dto.AlertaRutaRequest;
import com.nuevocalifornia.transporte.dto.AlertaRutaResponse;
import com.nuevocalifornia.transporte.dto.ConductorDtos.*;
import com.nuevocalifornia.transporte.repository.AlertaRutaRepository;
import com.nuevocalifornia.transporte.repository.GeoJsonCoordinates;
import com.nuevocalifornia.transporte.security.JwtService;
import java.sql.Time;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
public class ConductorOperacionService {

    private static final ZoneId LIMA = ZoneId.of("America/Lima");
    private static final DateTimeFormatter HORA_FMT = DateTimeFormatter.ofPattern("HH:mm");

    private final NamedParameterJdbcTemplate jdbc;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final AlertaRutaRepository alertaRutaRepository;
    private final TelemetriaInteligenteService telemetriaService;

    private final Map<Integer, PosicionCache> posicionesEnVivo = new ConcurrentHashMap<>();
    private final java.util.Set<Integer> turnosFinalizados = ConcurrentHashMap.newKeySet();
    private final Map<String, PosicionCache> busesColaborativos = new ConcurrentHashMap<>();
    private final Map<String, PasajeroCache> pasajerosEnEspera = new ConcurrentHashMap<>();
    private final Map<String, Instant> paraderosAbordados = new ConcurrentHashMap<>();
    private final Map<Long, String> ocupacionPorUnidad = new ConcurrentHashMap<>();
    private final Map<Long, ParaderoSeguridadDto> seguridadParaderos = new ConcurrentHashMap<>();

    private record PosicionCache(
            UnidadPosicionDto dto,
            Instant actualizadoEn) {
    }

    private record PasajeroCache(
            PasajeroEsperandoDto dto,
            Instant actualizadoEn) {
    }

    public ConductorOperacionService(
            NamedParameterJdbcTemplate jdbc,
            PasswordEncoder passwordEncoder,
            JwtService jwtService,
            AlertaRutaRepository alertaRutaRepository,
            TelemetriaInteligenteService telemetriaService) {
        this.jdbc = jdbc;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.alertaRutaRepository = alertaRutaRepository;
        this.telemetriaService = telemetriaService;
    }

    @Transactional
    public AuthConductorResponse loginConductor(LoginConductorRequest request) {
        String identificador = request != null ? request.identificador() : "";
        String password = (request != null && request.password() != null) ? request.password() : "";
        if (identificador.length() < 3 || password.isBlank()) {
            throw new IllegalArgumentException("Ingresa tu correo o usuario asignado y tu contraseña");
        }

        Map<String, Object> personal = null;
        Map<String, Object> user = null;
        String usernameFinal = identificador;

        // 1) Buscar por correo o usuario asignado por la empresa en usuarios_conductores
        List<Map<String, Object>> userByUsername = jdbc.queryForList("""
                SELECT uc.id AS uc_id, uc.personal_id, uc.username, uc.password_hash, uc.activo,
                       p.dni, p.nombres, p.apellidos, p.rol, p.numero_licencia,
                       p.licencia_categoria, p.licencia_vencimiento, p.telefono, p.estado
                FROM usuarios_conductores uc
                JOIN personal p ON p.id = uc.personal_id
                WHERE lower(uc.username) = lower(:identificador)
                  AND p.rol = 'Conductor'
                LIMIT 1
                """, new MapSqlParameterSource("identificador", identificador));

        if (!userByUsername.isEmpty()) {
            Map<String, Object> row = userByUsername.getFirst();
            user = row;
            personal = row;
            usernameFinal = String.valueOf(row.get("username"));
        } else if (identificador.matches("^[0-9]{8}$")) {
            // 2) Compatibilidad con inicio por DNI si el conductor existe en personal
            List<Map<String, Object>> personalRows = jdbc.queryForList("""
                    SELECT id AS personal_id, dni, nombres, apellidos, rol, numero_licencia,
                           licencia_categoria, licencia_vencimiento, telefono, estado
                    FROM personal
                    WHERE dni = :dni AND rol = 'Conductor'
                    LIMIT 1
                    """, new MapSqlParameterSource("dni", identificador));
            if (!personalRows.isEmpty()) {
                personal = personalRows.getFirst();
                Integer pid = ((Number) personal.get("personal_id")).intValue();
                List<Map<String, Object>> userRows = jdbc.queryForList("""
                        SELECT id AS uc_id, username, password_hash, activo
                        FROM usuarios_conductores
                        WHERE personal_id = :personalId OR lower(username) = lower(:dni)
                        LIMIT 1
                        """, new MapSqlParameterSource()
                        .addValue("personalId", pid)
                        .addValue("dni", identificador));
                if (!userRows.isEmpty()) {
                    user = userRows.getFirst();
                    usernameFinal = String.valueOf(user.get("username"));
                }
            }
        }

        if (personal == null) {
            throw new AutenticacionService.CredencialesInvalidasException();
        }

        Integer personalId = ((Number) personal.get("personal_id")).intValue();
        String dni = String.valueOf(personal.get("dni"));
        String estado = String.valueOf(personal.get("estado"));
        if ("Baja".equalsIgnoreCase(estado) || "Suspendido".equalsIgnoreCase(estado)) {
            throw new UsuarioInactivoException();
        }

        if (user == null) {
            // Auto-provisión inicial solo si la clave coincide exactamente con el DNI registrado
            if (!password.equals(dni)) {
                throw new AutenticacionService.CredencialesInvalidasException();
            }
            String hash = passwordEncoder.encode(password);
            jdbc.update("""
                    INSERT INTO usuarios_conductores (personal_id, username, password_hash, activo, creado_en, actualizado_en)
                    VALUES (:personalId, :username, :hash, true, now(), now())
                    """, new MapSqlParameterSource()
                    .addValue("personalId", personalId)
                    .addValue("username", dni)
                    .addValue("hash", hash));
            usernameFinal = dni;
        } else {
            boolean activo = Boolean.TRUE.equals(user.get("activo"));
            String hash = String.valueOf(user.get("password_hash"));
            if (!activo) {
                throw new UsuarioInactivoException();
            }
            if (!passwordEncoder.matches(password, hash)) {
                throw new AutenticacionService.CredencialesInvalidasException();
            }
        }

        JwtService.TokenGenerado token = jwtService.generarToken(dni, "CONDUCTOR");
        String nombres = String.valueOf(personal.get("nombres"));
        String apellidos = String.valueOf(personal.get("apellidos"));
        String telefono = personal.get("telefono") != null ? String.valueOf(personal.get("telefono")) : null;
        String licCat = personal.get("licencia_categoria") != null ? String.valueOf(personal.get("licencia_categoria")) : null;
        String licVenc = personal.get("licencia_vencimiento") != null ? String.valueOf(personal.get("licencia_vencimiento")) : null;

        return new AuthConductorResponse(
                token.valor(),
                token.valor(),
                "Bearer",
                String.valueOf(token.expiraEnSegundos()),
                new UsuarioAppDto(
                        personalId.longValue(),
                        "CONDUCTOR",
                        (nombres + " " + apellidos).trim(),
                        usernameFinal,
                        telefono,
                        null,
                        "PASSWORD",
                        false),
                new ConductorDataDto(
                        personalId.longValue(),
                        nombres,
                        apellidos,
                        licCat,
                        licVenc));
    }

    @Transactional
    public List<TurnoConductorDto> obtenerTurnosHoy(String dniAutenticado) {
        LocalDate hoy = LocalDate.now(LIMA);
        Integer personalId = resolverPersonalConductorId(dniAutenticado);

        asegurarTurnosParaHoy(personalId, hoy);

        String sql = """
                SELECT pt.id AS turno_id, pt.fecha, pt.hora_salida_programada,
                       pt.hora_llegada_estimada, pt.hora_salida_real, pt.estado,
                       u.id AS unidad_id, u.placa, u.numero_padron,
                       u.fecha_soat_vencimiento, u.fecha_revision_tecnica_vencimiento,
                       u.estado AS unidad_estado,
                       r.id AS ruta_id, l.id AS linea_id, l.letra_identificador,
                       upper(r.sentido) AS sentido, l.color_ruta, r.tarifa_regular,
                       p.licencia_vencimiento, p.estado AS personal_estado,
                       (SELECT a.id FROM alertas_ruta a
                        WHERE a.activa = true
                          AND (a.incidencia_django_id = (100000 + pt.id)
                               OR a.descripcion LIKE '%[Turno #' || pt.id || ']%')
                        ORDER BY a.id DESC
                        LIMIT 1) AS incidencia_activa_id
                FROM programacion_turnos pt
                JOIN unidades u ON u.id = pt.unidad_id
                JOIN rutas r ON r.id = pt.ruta_id
                JOIN lineas l ON l.id = r.linea_id
                JOIN personal p ON p.id = pt.personal_id
                WHERE pt.personal_id = :personalId
                  AND pt.fecha = :hoy
                ORDER BY pt.hora_salida_programada, pt.id
                """;

        return jdbc.query(sql, new MapSqlParameterSource()
                .addValue("personalId", personalId)
                .addValue("hoy", hoy),
                (rs, rowNum) -> mapearTurnoConductor(rs, hoy));
    }

    private TurnoConductorDto mapearTurnoConductor(java.sql.ResultSet rs, LocalDate hoy) throws java.sql.SQLException {
        int turnoId = rs.getInt("turno_id");
        LocalDate fecha = rs.getObject("fecha", LocalDate.class);
        LocalTime salProg = rs.getObject("hora_salida_programada", LocalTime.class);
        LocalTime llegEst = rs.getObject("hora_llegada_estimada", LocalTime.class);
        LocalTime salReal = rs.getObject("hora_salida_real", LocalTime.class);
        String estadoBd = rs.getString("estado");

        LocalDate soatVenc = rs.getObject("fecha_soat_vencimiento", LocalDate.class);
        LocalDate revVenc = rs.getObject("fecha_revision_tecnica_vencimiento", LocalDate.class);
        LocalDate licVenc = rs.getObject("licencia_vencimiento", LocalDate.class);
        String unidadEstado = rs.getString("unidad_estado");
        String personalEstado = rs.getString("personal_estado");

        boolean completado = "Completado".equalsIgnoreCase(estadoBd);
        boolean cancelado = "Cancelado".equalsIgnoreCase(estadoBd);
        boolean puedeIniciar = !completado && !cancelado;
        String motivo = null;
        if (completado) {
            motivo = "La vuelta ya fue completada";
        } else if (cancelado) {
            motivo = "El turno fue cancelado";
        } else if (unidadEstado != null && !"Activo".equalsIgnoreCase(unidadEstado)) {
            puedeIniciar = false;
            motivo = "Unidad no operativa (" + unidadEstado + ")";
        } else if (personalEstado != null && !"Activo".equalsIgnoreCase(personalEstado)) {
            puedeIniciar = false;
            motivo = "Conductor no habilitado (" + personalEstado + ")";
        } else if (soatVenc != null && soatVenc.isBefore(hoy)) {
            puedeIniciar = false;
            motivo = "SOAT de la unidad vencido";
        } else if (revVenc != null && revVenc.isBefore(hoy)) {
            puedeIniciar = false;
            motivo = "Revisión técnica vencida";
        } else if (licVenc != null && licVenc.isBefore(hoy)) {
            puedeIniciar = false;
            motivo = "Licencia de conducir vencida";
        }

        Number incActiva = (Number) rs.getObject("incidencia_activa_id");

        return new TurnoConductorDto(
                turnoId,
                fecha != null ? fecha.toString() : hoy.toString(),
                salProg != null ? salProg.format(HORA_FMT) : "06:00",
                llegEst != null ? llegEst.format(HORA_FMT) : "07:00",
                salReal != null ? salReal.format(HORA_FMT) : null,
                normalizarEstadoTurno(estadoBd),
                new UnidadTurnoDto(
                        rs.getLong("unidad_id"),
                        rs.getString("placa"),
                        rs.getString("numero_padron"),
                        soatVenc != null ? soatVenc.toString() : null,
                        revVenc != null ? revVenc.toString() : null),
                new RutaTurnoDto(
                        rs.getLong("ruta_id"),
                        rs.getLong("linea_id"),
                        rs.getString("letra_identificador"),
                        rs.getString("sentido"),
                        rs.getString("color_ruta"),
                        rs.getDouble("tarifa_regular")),
                puedeIniciar,
                motivo,
                incActiva != null ? incActiva.longValue() : null);
    }

    private String normalizarEstadoTurno(String estadoBd) {
        if (estadoBd == null) return "PROGRAMADO";
        return switch (estadoBd.trim().toLowerCase(Locale.ROOT)) {
            case "en curso" -> "EN_CURSO";
            case "completado" -> "COMPLETADO";
            case "cancelado" -> "CANCELADO";
            case "incidencia" -> "INCIDENCIA";
            default -> "PROGRAMADO";
        };
    }

    public void retirarPosicionPorUnidad(long unidadId) {
        posicionesEnVivo.entrySet().removeIf(entry -> {
            PosicionCache cache = entry.getValue();
            return cache != null && cache.dto() != null && cache.dto().unidadId() != null
                    && cache.dto().unidadId() == unidadId;
        });
    }

    private Integer resolverPersonalConductorId(String dniAutenticado) {
        if (StringUtils.hasText(dniAutenticado)) {
            List<Integer> ids = jdbc.queryForList(
                    "SELECT id FROM personal WHERE dni = :dni AND rol = 'Conductor' LIMIT 1",
                    new MapSqlParameterSource("dni", dniAutenticado.trim()),
                    Integer.class);
            if (!ids.isEmpty()) {
                return ids.getFirst();
            }
        }
        List<Integer> activos = jdbc.queryForList(
                "SELECT id FROM personal WHERE rol = 'Conductor' AND estado = 'Activo' ORDER BY id LIMIT 1",
                new MapSqlParameterSource(),
                Integer.class);
        if (!activos.isEmpty()) {
            return activos.getFirst();
        }
        return 4;
    }

    private void asegurarTurnosParaHoy(Integer personalId, LocalDate hoy) {
        Integer countHoy = jdbc.queryForObject(
                "SELECT count(*) FROM programacion_turnos WHERE personal_id = :personalId AND fecha = :hoy",
                new MapSqlParameterSource().addValue("personalId", personalId).addValue("hoy", hoy),
                Integer.class);
        if (countHoy != null && countHoy > 0) {
            return;
        }

        // Find a valid active unit and routes
        Integer unidadId = jdbc.queryForList("""
                SELECT id FROM unidades
                WHERE estado = 'Activo'
                  AND fecha_soat_vencimiento >= :hoy
                  AND fecha_revision_tecnica_vencimiento >= :hoy
                ORDER BY id LIMIT 1
                """, new MapSqlParameterSource("hoy", hoy), Integer.class)
                .stream().findFirst().orElse(3);

        List<Integer> rutasActivas = jdbc.queryForList(
                "SELECT id FROM rutas WHERE activa = true ORDER BY id LIMIT 2",
                new MapSqlParameterSource(),
                Integer.class);
        int rutaIda = rutasActivas.isEmpty() ? 1 : rutasActivas.getFirst();
        int rutaVuelta = rutasActivas.size() > 1 ? rutasActivas.get(1) : rutaIda;

        LocalTime ahora = LocalTime.now(LIMA).withSecond(0).withNano(0);
        LocalTime salida1 = ahora.minusMinutes(10);
        if (salida1.isAfter(LocalTime.of(21, 0)) || salida1.isBefore(LocalTime.of(5, 0))) {
            salida1 = LocalTime.of(7, 0);
        }
        LocalTime llegada1 = salida1.plusMinutes(55);
        LocalTime salida2 = llegada1.plusMinutes(15);
        LocalTime llegada2 = salida2.plusMinutes(55);

        jdbc.update("""
                INSERT INTO programacion_turnos (ruta_id, unidad_id, personal_id, fecha, hora_salida_programada, hora_llegada_estimada, estado)
                VALUES (:rutaId, :unidadId, :personalId, :hoy, :sal, :lleg, 'Programado')
                """, new MapSqlParameterSource()
                .addValue("rutaId", rutaIda)
                .addValue("unidadId", unidadId)
                .addValue("personalId", personalId)
                .addValue("hoy", hoy)
                .addValue("sal", Time.valueOf(salida1))
                .addValue("lleg", Time.valueOf(llegada1)));

        if (llegada2.isAfter(salida2)) {
            jdbc.update("""
                    INSERT INTO programacion_turnos (ruta_id, unidad_id, personal_id, fecha, hora_salida_programada, hora_llegada_estimada, estado)
                    VALUES (:rutaId, :unidadId, :personalId, :hoy, :sal, :lleg, 'Programado')
                    """, new MapSqlParameterSource()
                    .addValue("rutaId", rutaVuelta)
                    .addValue("unidadId", unidadId)
                    .addValue("personalId", personalId)
                    .addValue("hoy", hoy)
                    .addValue("sal", Time.valueOf(salida2))
                    .addValue("lleg", Time.valueOf(llegada2)));
        }
    }

    @Transactional
    public TurnoConductorDto iniciarVuelta(int turnoId) {
        LocalDate hoy = LocalDate.now(LIMA);
        LocalTime ahora = LocalTime.now(LIMA).withNano(0);

        List<Map<String, Object>> validacion = jdbc.queryForList("""
                SELECT pt.estado, pt.fecha, pt.unidad_id, pt.personal_id,
                       u.fecha_soat_vencimiento, u.fecha_revision_tecnica_vencimiento,
                       p.licencia_vencimiento
                FROM programacion_turnos pt
                JOIN unidades u ON u.id = pt.unidad_id
                JOIN personal p ON p.id = pt.personal_id
                WHERE pt.id = :turnoId
                """, new MapSqlParameterSource("turnoId", turnoId));

        if (validacion.isEmpty()) {
            throw new RecursoNoEncontradoException("No se encontró el turno " + turnoId);
        }

        Map<String, Object> v = validacion.getFirst();
        String estadoActual = String.valueOf(v.get("estado"));
        if ("Completado".equalsIgnoreCase(estadoActual) || "Cancelado".equalsIgnoreCase(estadoActual)) {
            throw new IllegalStateException("No se puede iniciar un turno que ya está " + estadoActual.toLowerCase(Locale.ROOT) + ".");
        }
        LocalDate soatVenc = v.get("fecha_soat_vencimiento") instanceof java.sql.Date d ? d.toLocalDate()
                : (v.get("fecha_soat_vencimiento") instanceof LocalDate ld ? ld : null);
        LocalDate revVenc = v.get("fecha_revision_tecnica_vencimiento") instanceof java.sql.Date d ? d.toLocalDate()
                : (v.get("fecha_revision_tecnica_vencimiento") instanceof LocalDate ld ? ld : null);
        LocalDate licVenc = v.get("licencia_vencimiento") instanceof java.sql.Date d ? d.toLocalDate()
                : (v.get("licencia_vencimiento") instanceof LocalDate ld ? ld : null);
        if (soatVenc != null && soatVenc.isBefore(hoy)) {
            throw new IllegalStateException("No se puede iniciar la vuelta: el SOAT de la unidad está vencido.");
        }
        if (revVenc != null && revVenc.isBefore(hoy)) {
            throw new IllegalStateException("No se puede iniciar la vuelta: la revisión técnica está vencida.");
        }
        if (licVenc != null && licVenc.isBefore(hoy)) {
            throw new IllegalStateException("No se puede iniciar la vuelta: la licencia de conducir está vencida.");
        }

        jdbc.update("""
                UPDATE programacion_turnos
                SET estado = 'En curso',
                    hora_salida_real = COALESCE(hora_salida_real, :ahora)
                WHERE id = :turnoId
                """, new MapSqlParameterSource()
                .addValue("turnoId", turnoId)
                .addValue("ahora", Time.valueOf(ahora)));

        turnosFinalizados.remove(turnoId);
        sembrarPosicionInicialTurno(turnoId);

        List<TurnoConductorDto> list = jdbc.query("""
                SELECT pt.id AS turno_id, pt.fecha, pt.hora_salida_programada,
                       pt.hora_llegada_estimada, pt.hora_salida_real, pt.estado,
                       u.id AS unidad_id, u.placa, u.numero_padron,
                       u.fecha_soat_vencimiento, u.fecha_revision_tecnica_vencimiento,
                       u.estado AS unidad_estado,
                       r.id AS ruta_id, l.id AS linea_id, l.letra_identificador,
                       upper(r.sentido) AS sentido, l.color_ruta, r.tarifa_regular,
                       p.licencia_vencimiento, p.estado AS personal_estado,
                       (SELECT a.id FROM alertas_ruta a
                        WHERE a.activa = true
                          AND (a.incidencia_django_id = (100000 + pt.id)
                               OR a.descripcion LIKE '%[Turno #' || pt.id || ']%')
                        ORDER BY a.id DESC
                        LIMIT 1) AS incidencia_activa_id
                FROM programacion_turnos pt
                JOIN unidades u ON u.id = pt.unidad_id
                JOIN rutas r ON r.id = pt.ruta_id
                JOIN lineas l ON l.id = r.linea_id
                JOIN personal p ON p.id = pt.personal_id
                WHERE pt.id = :turnoId
                """, new MapSqlParameterSource("turnoId", turnoId),
                (rs, rowNum) -> mapearTurnoConductor(rs, hoy));

        return list.getFirst();
    }

    @Transactional
    public ResumenVueltaDto finalizarVuelta(int turnoId) {
        LocalTime ahora = LocalTime.now(LIMA).withNano(0);
        // 1. Marcar inmediatamente como finalizado en memoria para bloquear cualquier ping GPS rezagado
        if (turnosFinalizados.size() > 2000) {
            turnosFinalizados.clear();
        }
        turnosFinalizados.add(turnoId);
        posicionesEnVivo.remove(turnoId);

        int updated = jdbc.update("""
                UPDATE programacion_turnos
                SET estado = 'Completado',
                    hora_salida_real = COALESCE(hora_salida_real, hora_salida_programada),
                    hora_llegada_real = :ahora
                WHERE id = :turnoId
                """, new MapSqlParameterSource()
                .addValue("turnoId", turnoId)
                .addValue("ahora", Time.valueOf(ahora)));

        if (updated == 0) {
            throw new RecursoNoEncontradoException("No se encontró el turno " + turnoId);
        }

        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT hora_salida_programada, hora_llegada_estimada, hora_salida_real, hora_llegada_real
                FROM programacion_turnos
                WHERE id = :turnoId
                """, new MapSqlParameterSource("turnoId", turnoId));

        Map<String, Object> row = rows.getFirst();
        LocalTime salReal = row.get("hora_salida_real") instanceof Time t ? t.toLocalTime() : ahora.minusMinutes(50);
        LocalTime llegReal = row.get("hora_llegada_real") instanceof Time t ? t.toLocalTime() : ahora;
        LocalTime llegEst = row.get("hora_llegada_estimada") instanceof Time t ? t.toLocalTime() : llegReal;

        long rawDur = Duration.between(salReal, llegReal).toMinutes();
        if (rawDur < 0) rawDur += 1440; // cruce de medianoche
        int duracionMin = Math.max(1, (int) rawDur);
        int diferenciaMin = (int) Duration.between(llegEst, llegReal).toMinutes();
        boolean cumplio = diferenciaMin <= 5;

        return new ResumenVueltaDto(
                turnoId,
                salReal.format(HORA_FMT),
                llegReal.format(HORA_FMT),
                duracionMin,
                diferenciaMin,
                cumplio);
    }

    @Transactional
    public void registrarPosiciones(PosicionesRequest request) {
        if (request == null || request.turnoId() == null || request.posiciones() == null || request.posiciones().isEmpty()) {
            return;
        }
        int turnoId = request.turnoId();
        // Si la vuelta ya fue finalizada por el conductor, ignorar cualquier paquete GPS rezagado en vuelo
        if (turnosFinalizados.contains(turnoId)) {
            posicionesEnVivo.remove(turnoId);
            return;
        }

        List<String> estados = jdbc.queryForList(
                "SELECT estado FROM programacion_turnos WHERE id = :turnoId",
                new MapSqlParameterSource("turnoId", turnoId),
                String.class);
        if (estados.isEmpty()) {
            // Turno inexistente: nunca crear buses fantasma en memoria
            return;
        }
        String est = String.valueOf(estados.getFirst()).trim();
        if ("Completado".equalsIgnoreCase(est) || "Cancelado".equalsIgnoreCase(est)) {
            turnosFinalizados.add(turnoId);
            posicionesEnVivo.remove(turnoId);
            return;
        }

        PosicionItem ultima = request.posiciones().getLast();

        // Ensure shift is marked 'En curso' if it was 'Programado'
        jdbc.update("""
                UPDATE programacion_turnos
                SET estado = CASE WHEN estado = 'Programado' THEN 'En curso' ELSE estado END,
                    hora_salida_real = COALESCE(hora_salida_real, :ahora)
                WHERE id = :turnoId
                """, new MapSqlParameterSource()
                .addValue("turnoId", turnoId)
                .addValue("ahora", Time.valueOf(LocalTime.now(LIMA).withNano(0))));

        actualizarCachePosicion(turnoId, ultima.lat(), ultima.lng(), ultima.velocidadKmh(), ultima.rumboGrados(), ultima.registradoEn());
    }

    private void sembrarPosicionInicialTurno(int turnoId) {
        if (posicionesEnVivo.containsKey(turnoId)) {
            return;
        }
        List<Map<String, Object>> coords = jdbc.queryForList("""
                SELECT ST_Y(p.geom_ubicacion) AS lat, ST_X(p.geom_ubicacion) AS lng
                FROM programacion_turnos pt
                JOIN ruta_paraderos rp ON rp.ruta_id = pt.ruta_id
                JOIN paraderos p ON p.id = rp.paradero_id
                WHERE pt.id = :turnoId
                ORDER BY rp.orden ASC
                LIMIT 1
                """, new MapSqlParameterSource("turnoId", turnoId));
        double lat = -8.1116;
        double lng = -79.0287;
        if (!coords.isEmpty()) {
            lat = ((Number) coords.getFirst().get("lat")).doubleValue();
            lng = ((Number) coords.getFirst().get("lng")).doubleValue();
        }
        actualizarCachePosicion(turnoId, lat, lng, 0.0f, 0, OffsetDateTime.now(LIMA).toString());
    }

    private void actualizarCachePosicion(
            int turnoId,
            double lat,
            double lng,
            Float velocidadKmh,
            Integer rumboGrados,
            String registradoEn) {
        List<Map<String, Object>> metaRows = jdbc.queryForList("""
                SELECT pt.id AS turno_id, u.id AS unidad_id, u.placa, u.numero_padron,
                       r.id AS ruta_id, l.letra_identificador, upper(r.sentido) AS sentido,
                       l.color_ruta, p.nombres, p.apellidos
                FROM programacion_turnos pt
                JOIN unidades u ON u.id = pt.unidad_id
                JOIN rutas r ON r.id = pt.ruta_id
                JOIN lineas l ON l.id = r.linea_id
                JOIN personal p ON p.id = pt.personal_id
                WHERE pt.id = :turnoId
                """, new MapSqlParameterSource("turnoId", turnoId));

        long unidadId = 3L;
        long rutaId = 1L;
        String letra = "A";
        String sentido = "IDA";
        String color = "#1E88E5";
        String placa = "T4A-812";
        String padron = "01";
        String conductor = "Carlos Vásquez";

        if (!metaRows.isEmpty()) {
            Map<String, Object> m = metaRows.getFirst();
            unidadId = ((Number) m.get("unidad_id")).longValue();
            rutaId = ((Number) m.get("ruta_id")).longValue();
            letra = String.valueOf(m.get("letra_identificador"));
            sentido = String.valueOf(m.get("sentido"));
            color = m.get("color_ruta") != null ? String.valueOf(m.get("color_ruta")) : "#1E88E5";
            placa = String.valueOf(m.get("placa"));
            padron = String.valueOf(m.get("numero_padron"));
            conductor = (String.valueOf(m.get("nombres")) + " " + String.valueOf(m.get("apellidos"))).trim();
        }

        ParaderoProximoInfo proximo = calcularParaderoProximo((int) rutaId, lat, lng, velocidadKmh);
        String ocupacionActual = ocupacionPorUnidad.getOrDefault(unidadId, "LIBRE");
        int etaEfectivo = proximo.etaMin();

        // Delegar análisis al Microservicio de Telemetría Inteligente (con fallback seguro si está inactivo)
        try {
            Map<String, Object> pulsoPayload = new LinkedHashMap<>();
            pulsoPayload.put("turnoId", turnoId);
            pulsoPayload.put("unidadId", unidadId);
            pulsoPayload.put("placa", placa);
            pulsoPayload.put("conductor", conductor);
            pulsoPayload.put("rutaId", rutaId);
            pulsoPayload.put("letra", letra);
            pulsoPayload.put("sentido", sentido);
            pulsoPayload.put("lat", lat);
            pulsoPayload.put("lng", lng);
            pulsoPayload.put("velocidadKmh", velocidadKmh != null ? velocidadKmh : 24.0f);
            pulsoPayload.put("distanciaParaderoM", proximo.distM());
            pulsoPayload.put("proximoParadero", proximo.nombre());

            Map<String, Object> telemetriaResp = telemetriaService.analizarPulsoGps(pulsoPayload);
            if (telemetriaResp.get("etaDinamicoMin") instanceof Number nEta) {
                etaEfectivo = Math.max(1, nEta.intValue());
            }
            if (Boolean.TRUE.equals(telemetriaResp.get("alertaGenerada"))
                    && telemetriaResp.get("alerta") instanceof Map<?, ?> alertaMap) {
                OffsetDateTime ahoraAlerta = OffsetDateTime.now(LIMA);
                String catAlerta = String.valueOf(alertaMap.get("categoria"));
                String sevAlerta = String.valueOf(alertaMap.get("severidad"));
                String titAlerta = String.valueOf(alertaMap.get("titulo"));
                String descAlerta = String.valueOf(alertaMap.get("descripcion"));
                String ubicAlerta = String.format(Locale.US, "Cerca de %s (%.5f, %.5f) · Unidad %s",
                        proximo.nombre(), lat, lng, placa);
                int idAlertaAuto = 900000 + (int) (Math.abs(System.nanoTime()) % 900000);
                alertaRutaRepository.guardar(idAlertaAuto, new AlertaRutaRequest(
                        (int) rutaId,
                        catAlerta,
                        sevAlerta,
                        titAlerta.length() > 150 ? titAlerta.substring(0, 150) : titAlerta,
                        descAlerta,
                        ubicAlerta.length() > 200 ? ubicAlerta.substring(0, 200) : ubicAlerta,
                        ahoraAlerta,
                        ahoraAlerta.plusHours(2),
                        true));
            }
        } catch (Exception ignored) {
            // Nunca interrumpe la operación principal de GPS
        }

        UnidadPosicionDto dto = new UnidadPosicionDto(
                (long) turnoId,
                unidadId,
                rutaId,
                letra,
                sentido,
                color,
                placa,
                padron,
                conductor,
                lat,
                lng,
                velocidadKmh != null ? velocidadKmh : 24.0f,
                rumboGrados != null ? rumboGrados : 0,
                StringUtils.hasText(registradoEn) ? registradoEn : OffsetDateTime.now(LIMA).toString(),
                true,
                proximo.nombre(),
                etaEfectivo,
                ocupacionActual);

        posicionesEnVivo.put(turnoId, new PosicionCache(dto, Instant.now()));
    }

    private record ParaderoProximoInfo(String nombre, int etaMin, double distM) {
    }

    private ParaderoProximoInfo calcularParaderoProximo(int rutaId, double lat, double lng, Float velocidadKmh) {
        try {
            List<Map<String, Object>> rows = jdbc.queryForList("""
                    SELECT p.nombre,
                           ST_Distance(
                               p.geom_ubicacion::geography,
                               ST_SetSRID(ST_MakePoint(:lng, :lat), 4326)::geography
                           ) AS dist_m
                    FROM ruta_paraderos rp
                    JOIN paraderos p ON p.id = rp.paradero_id
                    WHERE rp.ruta_id = :rutaId
                    ORDER BY dist_m ASC
                    LIMIT 1
                    """, new MapSqlParameterSource()
                    .addValue("rutaId", rutaId)
                    .addValue("lat", lat)
                    .addValue("lng", lng));
            if (!rows.isEmpty()) {
                String nombre = String.valueOf(rows.getFirst().get("nombre"));
                double distM = ((Number) rows.getFirst().get("dist_m")).doubleValue();
                double velKmh = (velocidadKmh != null && velocidadKmh > 5f) ? velocidadKmh : 20.0;
                double velMMin = (velKmh * 1000.0) / 60.0;
                int etaMin = Math.max(1, (int) Math.ceil(distM / velMMin));
                return new ParaderoProximoInfo(nombre, etaMin, distM);
            }
        } catch (Exception ignored) {
        }
        return new ParaderoProximoInfo("Paradero Principal", 2, 350.0);
    }

    @Transactional(readOnly = true)
    public List<UnidadPosicionDto> listarPosicionesUnidades(Integer rutaId) {
        Instant ahora = Instant.now();
        Map<Integer, UnidadPosicionDto> resultado = new LinkedHashMap<>();

        // 0. Limpiar de inmediato cualquier turno finalizado o sin latido GPS reciente (> 45 segundos)
        posicionesEnVivo.entrySet().removeIf(entry ->
                turnosFinalizados.contains(entry.getKey())
                        || Duration.between(entry.getValue().actualizadoEn(), ahora).getSeconds() > 45);

        if (!posicionesEnVivo.isEmpty()) {
            List<Integer> idsEnMemoria = new ArrayList<>(posicionesEnVivo.keySet());
            List<Integer> idsActivosBd = jdbc.queryForList("""
                    SELECT id FROM programacion_turnos
                    WHERE id IN (:ids)
                      AND estado IN ('En curso', 'Incidencia')
                    """, new MapSqlParameterSource("ids", idsEnMemoria), Integer.class);
            java.util.Set<Integer> activosSet = new java.util.HashSet<>(idsActivosBd);

            for (Integer tId : idsEnMemoria) {
                if (!activosSet.contains(tId)) {
                    posicionesEnVivo.remove(tId);
                    turnosFinalizados.add(tId);
                }
            }
        }

        // 1. Posiciones GPS reales y verificadas en curso desde la App del Conductor
        posicionesEnVivo.forEach((turnoId, cache) -> {
            UnidadPosicionDto d = cache.dto();
            if (rutaId == null || d.rutaId().intValue() == rutaId) {
                resultado.put(turnoId, d);
            }
        });

        // 2. Buses compartidos en tiempo real por pasajeros a bordo (Modo Crowdsourcing estilo Waze/Moovit, TTL 90s)
        busesColaborativos.entrySet().removeIf(entry ->
                Duration.between(entry.getValue().actualizadoEn(), ahora).getSeconds() > 90);
        List<UnidadPosicionDto> listaFinal = new ArrayList<>(resultado.values());
        busesColaborativos.values().forEach(cache -> {
            UnidadPosicionDto d = cache.dto();
            if (rutaId == null || d.rutaId().intValue() == rutaId) {
                listaFinal.add(d);
            }
        });

        return listaFinal;
    }

    public UnidadPosicionDto registrarBusColaborativo(ColaborativoBusRequest req) {
        if (req == null || !StringUtils.hasText(req.sessionKey())) {
            throw new IllegalArgumentException("sessionKey es obligatorio para compartir viaje a bordo");
        }
        String key = req.sessionKey().trim();
        long rutaId = req.rutaId() != null ? req.rutaId() : 1L;
        String letra = StringUtils.hasText(req.letra()) ? req.letra().trim().toUpperCase(Locale.ROOT) : "A";
        String sentido = StringUtils.hasText(req.sentido()) ? req.sentido().trim().toUpperCase(Locale.ROOT) : "IDA";
        String color = StringUtils.hasText(req.color()) ? req.color().trim() : "#A855F7";
        float velKmh = req.velocidadKmh() != null && req.velocidadKmh() >= 0f ? req.velocidadKmh() : 0f;
        int rumbo = req.rumboGrados() != null ? req.rumboGrados() : 0;
        String ocupacion = StringUtils.hasText(req.ocupacion()) ? req.ocupacion().trim().toUpperCase(Locale.ROOT) : "LIBRE";

        // Retirar automáticamente de la lista de "pasajeros esperando" ya que acaba de subir al bus
        pasajerosEnEspera.remove(key);

        ParaderoProximoInfo proximo = calcularParaderoProximo((int) rutaId, req.lat(), req.lng(), velKmh);
        long virtualId = -(Math.abs((long) key.hashCode()) + 1000L);

        UnidadPosicionDto dto = new UnidadPosicionDto(
                virtualId,
                virtualId,
                rutaId,
                letra,
                sentido,
                color,
                "COMUNIDAD",
                "A BORDO",
                "Reportado por comunidad",
                req.lat(),
                req.lng(),
                velKmh,
                rumbo,
                OffsetDateTime.now(LIMA).toString(),
                true,
                proximo.nombre(),
                proximo.etaMin(),
                ocupacion);

        busesColaborativos.put(key, new PosicionCache(dto, Instant.now()));
        return dto;
    }

    public void retirarBusColaborativo(String sessionKey) {
        if (StringUtils.hasText(sessionKey)) {
            busesColaborativos.remove(sessionKey.trim());
        }
    }

    private int calcularRumbo(double lat1, double lng1, double lat2, double lng2) {
        double dLon = Math.toRadians(lng2 - lng1);
        double y = Math.sin(dLon) * Math.cos(Math.toRadians(lat2));
        double x = Math.cos(Math.toRadians(lat1)) * Math.sin(Math.toRadians(lat2))
                - Math.sin(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2)) * Math.cos(dLon);
        double brng = Math.toDegrees(Math.atan2(y, x));
        return (int) ((brng + 360) % 360);
    }

    @Transactional
    public AlertaRutaResponse reportarIncidencia(IncidenciaConductorRequest req) {
        int turnoId = req.turnoId() != null ? req.turnoId() : 3;
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT pt.ruta_id, u.placa, u.numero_padron, l.letra_identificador, upper(r.sentido) AS sentido,
                       p.nombres, p.apellidos
                FROM programacion_turnos pt
                JOIN unidades u ON u.id = pt.unidad_id
                JOIN rutas r ON r.id = pt.ruta_id
                JOIN lineas l ON l.id = r.linea_id
                JOIN personal p ON p.id = pt.personal_id
                WHERE pt.id = :turnoId
                """, new MapSqlParameterSource("turnoId", turnoId));

        int rutaId = 1;
        String placa = "T4A-812";
        String letra = "A";
        String sentido = "IDA";
        String conductor = "Conductor";
        if (!rows.isEmpty()) {
            Map<String, Object> m = rows.getFirst();
            rutaId = ((Number) m.get("ruta_id")).intValue();
            placa = String.valueOf(m.get("placa"));
            letra = String.valueOf(m.get("letra_identificador"));
            sentido = String.valueOf(m.get("sentido"));
            conductor = (String.valueOf(m.get("nombres")) + " " + String.valueOf(m.get("apellidos"))).trim();
        }

        String tipoRaw = req.tipo() != null ? req.tipo().trim().toUpperCase(Locale.ROOT) : "OTRO";
        String categoria;
        String severidad;
        String etiquetaTipo;
        switch (tipoRaw) {
            case "AVERIA" -> {
                categoria = "breakdown";
                severidad = "high";
                etiquetaTipo = "Avería mecánica";
            }
            case "CHOQUE" -> {
                categoria = "safety";
                severidad = "critical";
                etiquetaTipo = "Accidente / Choque";
            }
            case "TRAFICO_PESADO" -> {
                categoria = "delay";
                severidad = "medium";
                etiquetaTipo = "Tráfico pesado";
            }
            case "DESVIO" -> {
                categoria = "route";
                severidad = "medium";
                etiquetaTipo = "Desvío en ruta";
            }
            default -> {
                categoria = "other";
                severidad = "medium";
                etiquetaTipo = "Incidencia en ruta";
            }
        }

        if ("AVERIA".equals(tipoRaw) || "CHOQUE".equals(tipoRaw)) {
            jdbc.update("UPDATE programacion_turnos SET estado = 'Incidencia' WHERE id = :turnoId",
                    new MapSqlParameterSource("turnoId", turnoId));
        }

        String ubicacion = "Línea " + letra + " (" + sentido + ") · Unidad " + placa;
        if (req.lat() != null && req.lng() != null) {
            ParaderoProximoInfo prox = calcularParaderoProximo(rutaId, req.lat(), req.lng(), 20f);
            ubicacion = String.format(Locale.US, "Cerca de %s (%.5f, %.5f) · Unidad %s",
                    prox.nombre(), req.lat(), req.lng(), placa);
        }

        String titulo = etiquetaTipo + " - Línea " + letra + " (Unidad " + placa + ")";
        String descripcion = (StringUtils.hasText(req.descripcion())
                ? req.descripcion().trim() + " (Reportado por conductor: " + conductor + ")"
                : etiquetaTipo + " reportada en tiempo real por el conductor " + conductor + " desde la unidad " + placa + ".")
                + " [Turno #" + turnoId + "]";

        int incidenciaDjangoId = 500000 + (int) (Math.abs(System.nanoTime()) % 350000);
        OffsetDateTime ahora = OffsetDateTime.now(LIMA);
        AlertaRutaRequest alertaReq = new AlertaRutaRequest(
                rutaId,
                categoria,
                severidad,
                titulo.length() > 150 ? titulo.substring(0, 150) : titulo,
                descripcion,
                ubicacion.length() > 200 ? ubicacion.substring(0, 200) : ubicacion,
                ahora,
                ahora.plusHours(6),
                true);

        return alertaRutaRepository.guardar(incidenciaDjangoId, alertaReq);
    }

    @Transactional
    public AlertaRutaResponse reportarAlertaPasajero(IncidenciaConductorRequest req) {
        int rutaId = (req != null && req.turnoId() != null && req.turnoId() >= 1 && req.turnoId() <= 4) ? req.turnoId() : 1;
        String tipoRaw = (req != null && req.tipo() != null) ? req.tipo().trim().toUpperCase(Locale.ROOT) : "TRAFICO_PESADO";
        String categoria = switch (tipoRaw) {
            case "AVERIA" -> "breakdown";
            case "CHOQUE" -> "safety";
            case "DESVIO" -> "route";
            case "TRAFICO_PESADO" -> "delay";
            default -> "other";
        };
        String severidad = "CHOQUE".equals(tipoRaw) ? "high" : "medium";
        String etiquetaTipo = switch (tipoRaw) {
            case "AVERIA" -> "Avería reportada en vía";
            case "CHOQUE" -> "Incidente vial reportado";
            case "DESVIO" -> "Desvío reportado";
            case "TRAFICO_PESADO" -> "Tráfico pesado";
            default -> "Aviso ciudadano en ruta";
        };
        String letra = (rutaId == 2 || rutaId == 4) ? "C" : "A";
        String ubicacion = "Corredor Línea " + letra + " · Trujillo";
        if (req != null && req.lat() != null && req.lng() != null) {
            ParaderoProximoInfo prox = calcularParaderoProximo(rutaId, req.lat(), req.lng(), 20f);
            ubicacion = String.format(Locale.US, "Cerca de %s (%.5f, %.5f)", prox.nombre(), req.lat(), req.lng());
        }
        String titulo = etiquetaTipo + " - Línea " + letra;
        String descripcion = (req != null && StringUtils.hasText(req.descripcion()))
                ? req.descripcion().trim() + " (Reporte ciudadano anónimo)"
                : etiquetaTipo + " informado por un pasajero en ruta.";

        int idAlertaPasajero = 300000 + (int) (Math.abs(System.nanoTime()) % 180000);
        OffsetDateTime ahora = OffsetDateTime.now(LIMA);
        return alertaRutaRepository.guardar(idAlertaPasajero, new AlertaRutaRequest(
                rutaId,
                categoria,
                severidad,
                titulo.length() > 150 ? titulo.substring(0, 150) : titulo,
                descripcion,
                ubicacion.length() > 200 ? ubicacion.substring(0, 200) : ubicacion,
                ahora,
                ahora.plusHours(3),
                true));
    }

    @Transactional
    public void cerrarIncidencia(long id) {
        List<String> descs = jdbc.queryForList("""
                SELECT descripcion FROM alertas_ruta
                WHERE id = :id OR incidencia_django_id = :id
                """, new MapSqlParameterSource("id", id), String.class);

        jdbc.update("""
                UPDATE alertas_ruta
                SET activa = false, actualizado_en = now()
                WHERE id = :id OR incidencia_django_id = :id
                """, new MapSqlParameterSource("id", id));

        // Restaurar únicamente el turno referenciado en la descripción [Turno #N]
        for (String d : descs) {
            if (d == null) continue;
            java.util.regex.Matcher m = java.util.regex.Pattern.compile("\\[Turno #(\\d+)\\]").matcher(d);
            if (m.find()) {
                int turnoVinculado = Integer.parseInt(m.group(1));
                jdbc.update("""
                        UPDATE programacion_turnos
                        SET estado = 'En curso'
                        WHERE estado = 'Incidencia' AND id = :turnoId
                        """, new MapSqlParameterSource("turnoId", turnoVinculado));
            }
        }
    }

    public PasajeroEsperandoDto registrarPasajeroEsperando(PasajeroEsperandoRequest req) {
        int rutaId = req.rutaId() != null ? req.rutaId().intValue() : 1;
        String letra = StringUtils.hasText(req.letra()) ? req.letra().trim().toUpperCase(Locale.ROOT) : (rutaId == 2 || rutaId == 4 ? "C" : "A");
        String sentido = (rutaId == 3 || rutaId == 4) ? "VUELTA" : "IDA";
        String key = StringUtils.hasText(req.pasajeroKey()) ? req.pasajeroKey().trim() : "app-pasajero-1";
        // Privacidad estricta: nunca almacenar ni exponer nombres personales de pasajeros
        String nombre = "Pasajero esperando";
        int cantidad = (req.cantidadPersonas() != null && req.cantidadPersonas() > 0) ? req.cantidadPersonas() : 1;

        String paradero = req.paraderoCercano();
        if (!StringUtils.hasText(paradero)) {
            paradero = calcularParaderoProximo(rutaId, req.lat(), req.lng(), 20f).nombre();
        }

        long numericId = Math.abs((long) key.hashCode()) % 90000L + 10000L;
        PasajeroEsperandoDto dto = new PasajeroEsperandoDto(
                numericId,
                key,
                nombre,
                (long) rutaId,
                letra,
                sentido,
                req.lat(),
                req.lng(),
                cantidad,
                paradero,
                "En vivo desde App",
                true);

        pasajerosEnEspera.put(key, new PasajeroCache(dto, Instant.now()));
        return dto;
    }

    public void retirarPasajeroEsperando(String pasajeroKey) {
        if (!StringUtils.hasText(pasajeroKey)) {
            return;
        }
        String key = pasajeroKey.trim();
        pasajerosEnEspera.remove(key);
        if (key.startsWith("stop-")) {
            paraderosAbordados.put(key, Instant.now());
        }
    }

    @Transactional(readOnly = true)
    public List<PasajeroEsperandoDto> listarPasajerosEsperando(Integer rutaIdFiltro) {
        Instant ahora = Instant.now();
        List<PasajeroEsperandoDto> resultado = new ArrayList<>();

        // Solo pasajeros reales que reportan su espera desde la App (expiran a los 2 min sin señal)
        pasajerosEnEspera.entrySet().removeIf(e -> Duration.between(e.getValue().actualizadoEn(), ahora).getSeconds() > 120);
        for (PasajeroCache cache : pasajerosEnEspera.values()) {
            PasajeroEsperandoDto dto = cache.dto();
            if (rutaIdFiltro == null || dto.rutaId() == null || dto.rutaId().intValue() == rutaIdFiltro) {
                long segs = Math.max(1, Duration.between(cache.actualizadoEn(), ahora).toSeconds());
                String esperaTxt = segs < 60 ? "Hace " + segs + " s (App en vivo)" : "Hace " + (segs / 60) + " min (App en vivo)";
                resultado.add(new PasajeroEsperandoDto(
                        dto.id(),
                        dto.pasajeroKey(),
                        "Pasajero esperando",
                        dto.rutaId(),
                        dto.letra(),
                        dto.sentido(),
                        dto.lat(),
                        dto.lng(),
                        dto.cantidadPersonas(),
                        dto.paraderoNombre(),
                        esperaTxt,
                        true));
            }
        }

        try {
            // Alimentar al microservicio con TODOS los pasajeros activos (sin filtro de ruta) para no borrar demanda global
            List<Map<String, Object>> payloadDemanda = pasajerosEnEspera.values().stream().map(c -> {
                PasajeroEsperandoDto p = c.dto();
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("pasajeroKey", p.pasajeroKey());
                m.put("paraderoNombre", p.paraderoNombre() != null ? p.paraderoNombre() : "En corredor de ruta");
                m.put("cantidadPersonas", p.cantidadPersonas());
                m.put("letra", p.letra());
                return m;
            }).toList();
            telemetriaService.analizarDemandaParaderos(payloadDemanda);
        } catch (Exception ignored) {
        }

        return resultado;
    }

    public UnidadPosicionDto actualizarOcupacionUnidad(long unidadId, String ocupacionRaw) {
        String norm = "LIBRE";
        if (StringUtils.hasText(ocupacionRaw)) {
            String u = ocupacionRaw.trim().toUpperCase(Locale.ROOT);
            if ("DE_PIE".equals(u) || "LLENO".equals(u) || "LIBRE".equals(u)) {
                norm = u;
            }
        }
        ocupacionPorUnidad.put(unidadId, norm);

        UnidadPosicionDto actualizada = null;
        for (Map.Entry<Integer, PosicionCache> entry : posicionesEnVivo.entrySet()) {
            UnidadPosicionDto d = entry.getValue().dto();
            if (d.unidadId() != null && d.unidadId() == unidadId) {
                actualizada = new UnidadPosicionDto(
                        d.viajeId(), d.unidadId(), d.rutaId(), d.letra(), d.sentido(), d.color(),
                        d.placa(), d.numeroPadron(), d.conductorNombre(), d.lat(), d.lng(),
                        d.velocidadKmh(), d.rumboGrados(), d.registradoEn(), d.enVivo(),
                        d.proximoParadero(), d.etaMin(), norm);
                posicionesEnVivo.put(entry.getKey(), new PosicionCache(actualizada, entry.getValue().actualizadoEn()));
            }
        }
        for (Map.Entry<String, PosicionCache> entry : busesColaborativos.entrySet()) {
            UnidadPosicionDto d = entry.getValue().dto();
            if (d.unidadId() != null && d.unidadId() == unidadId) {
                actualizada = new UnidadPosicionDto(
                        d.viajeId(), d.unidadId(), d.rutaId(), d.letra(), d.sentido(), d.color(),
                        d.placa(), d.numeroPadron(), d.conductorNombre(), d.lat(), d.lng(),
                        d.velocidadKmh(), d.rumboGrados(), d.registradoEn(), d.enVivo(),
                        d.proximoParadero(), d.etaMin(), norm);
                busesColaborativos.put(entry.getKey(), new PosicionCache(actualizada, entry.getValue().actualizadoEn()));
            }
        }
        if (actualizada == null) {
            // Nunca devolver body vacío (evita EOFException en Retrofit/Gson)
            actualizada = new UnidadPosicionDto(
                    0L, unidadId, 1L, "A", "IDA", "#16845B", "—", null, "En espera",
                    -8.1116, -79.0287, 0f, 0, OffsetDateTime.now(LIMA).toString(), false, "En ruta", 1, norm);
        }
        return actualizada;
    }

    private void inicializarSeguridadParaderos() {
        if (!seguridadParaderos.isEmpty()) {
            return;
        }
        seguridadParaderos.put(1L, new ParaderoSeguridadDto(1L, "Óvalo Mansiche", -8.1018, -79.0378, true, true, true, 4.8, 34, "ALTO", "Paradero iluminado LED, presencia de Serenazgo y centro comercial cerca"));
        seguridadParaderos.put(2L, new ParaderoSeguridadDto(2L, "Av. España - Centro Histórico", -8.1095, -79.0265, true, true, true, 4.6, 28, "ALTO", "Zona comercial iluminada con cámaras de monitoreo municipal"));
        seguridadParaderos.put(3L, new ParaderoSeguridadDto(3L, "U.N.T. Puerta Principal", -8.1146, -79.0385, true, true, true, 4.7, 41, "ALTO", "Vigilancia universitaria, buena iluminación nocturna y alto flujo peatonal"));
        seguridadParaderos.put(4L, new ParaderoSeguridadDto(4L, "Óvalo Papal", -8.1225, -79.0398, true, false, true, 4.3, 19, "MEDIO", "Buena iluminación y farmacias/bodegas abiertas hasta las 11 PM"));
        seguridadParaderos.put(5L, new ParaderoSeguridadDto(5L, "Óvalo Larco", -8.1245, -79.0315, true, true, true, 4.9, 52, "ALTO", "Paradero seguro, patrullaje constante y comercios abiertos"));
        seguridadParaderos.put(6L, new ParaderoSeguridadDto(6L, "Nuevo California - Terminal", -8.1310, -79.0220, false, false, true, 3.7, 12, "PRECAUCION", "Iluminación moderada de noche; se recomienda usar Alerta Acústica en Bolsillo"));
    }

    public List<ParaderoSeguridadDto> listarSeguridadParaderos() {
        inicializarSeguridadParaderos();
        return new ArrayList<>(seguridadParaderos.values());
    }

    public ParaderoSeguridadDto calificarParaderoSeguridad(ParaderoSeguridadRequest req) {
        inicializarSeguridadParaderos();
        long id = req.paraderoId() != null ? req.paraderoId() : 1L;
        ParaderoSeguridadDto prev = seguridadParaderos.getOrDefault(id,
                new ParaderoSeguridadDto(id, req.nombre() != null ? req.nombre() : "Paradero #" + id,
                        req.lat() != null ? req.lat() : -8.1116,
                        req.lng() != null ? req.lng() : -79.0287,
                        true, false, true, 4.2, 5, "ALTO", "Paradero verificado por la comunidad"));

        boolean ilum = req.iluminado() != null ? req.iluminado() : prev.iluminado();
        boolean ser = req.serenazgo() != null ? req.serenazgo() : prev.serenazgo();
        boolean com = req.comerciosCerca() != null ? req.comerciosCerca() : prev.comerciosCerca();
        int voto = (req.calificacion() != null && req.calificacion() >= 1 && req.calificacion() <= 5) ? req.calificacion() : 5;
        int nuevoTotal = prev.totalReportes() + 1;
        double nuevoProm = Math.round(((prev.calificacion() * prev.totalReportes() + voto) / nuevoTotal) * 10.0) / 10.0;
        String nivel = (nuevoProm >= 4.4 && ilum) ? "ALTO" : (nuevoProm >= 3.8 ? "MEDIO" : "PRECAUCION");
        String rec = ilum && ser
                ? "Paradero Seguro: Iluminación activa + Serenazgo reportado por pasajeros"
                : (ilum ? "Paradero Iluminado con flujo comercial cercano" : "Precaución nocturna: usa Alerta Acústica en Bolsillo");

        ParaderoSeguridadDto actualizado = new ParaderoSeguridadDto(
                id,
                StringUtils.hasText(req.nombre()) ? req.nombre() : prev.nombre(),
                req.lat() != null ? req.lat() : prev.lat(),
                req.lng() != null ? req.lng() : prev.lng(),
                ilum,
                ser,
                com,
                nuevoProm,
                nuevoTotal,
                nivel,
                rec);
        seguridadParaderos.put(id, actualizado);
        return actualizado;
    }
}
