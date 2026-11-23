package com.nuevocalifornia.transporte.repository;

import com.nuevocalifornia.transporte.dto.AlertaRutaRequest;
import com.nuevocalifornia.transporte.dto.AlertaRutaResponse;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;

import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class AlertaRutaRepository {

    private static final RowMapper<AlertaRutaResponse> ALERTA_MAPPER = AlertaRutaRepository::mapear;
    private final NamedParameterJdbcTemplate jdbc;

    public AlertaRutaRepository(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public AlertaRutaResponse guardar(int incidenciaDjangoId, AlertaRutaRequest request) {
        String sql = """
                INSERT INTO alertas_ruta (
                    incidencia_django_id, ruta_id, categoria, severidad, titulo, descripcion,
                    ubicacion, vigente_desde, vigente_hasta, activa
                )
                SELECT :incidenciaDjangoId,
                       COALESCE(
                           (SELECT r.id FROM rutas r WHERE r.id = :rutaId AND r.activa = true),
                           (SELECT r2.id FROM rutas r2 WHERE r2.activa = true ORDER BY r2.id LIMIT 1)
                       ),
                       :categoria, :severidad, :titulo, :descripcion,
                       :ubicacion, :vigenteDesde, :vigenteHasta, :activa
                ON CONFLICT (incidencia_django_id) DO UPDATE SET
                    ruta_id = EXCLUDED.ruta_id,
                    categoria = EXCLUDED.categoria,
                    severidad = EXCLUDED.severidad,
                    titulo = EXCLUDED.titulo,
                    descripcion = EXCLUDED.descripcion,
                    ubicacion = EXCLUDED.ubicacion,
                    vigente_desde = EXCLUDED.vigente_desde,
                    vigente_hasta = EXCLUDED.vigente_hasta,
                    activa = EXCLUDED.activa,
                    actualizado_en = now()
                RETURNING id, incidencia_django_id, ruta_id, categoria, severidad, titulo,
                          descripcion, ubicacion, vigente_desde, vigente_hasta
                """;
        MapSqlParameterSource parameters = new MapSqlParameterSource()
                .addValue("incidenciaDjangoId", incidenciaDjangoId)
                .addValue("rutaId", request.rutaId())
                .addValue("categoria", request.categoria())
                .addValue("severidad", request.severidad())
                .addValue("titulo", request.titulo().trim())
                .addValue("descripcion", request.descripcion().trim())
                .addValue("ubicacion", request.ubicacion() == null ? "" : request.ubicacion().trim())
                .addValue("vigenteDesde", request.vigenteDesde())
                .addValue("vigenteHasta", request.vigenteHasta())
                .addValue("activa", request.activa());
        List<AlertaRutaResponse> guardadas = jdbc.query(sql, parameters, ALERTA_MAPPER);
        if (guardadas.isEmpty()) {
            throw new RutaAlertaNoDisponibleException(request.rutaId());
        }
        return guardadas.getFirst();
    }

    public List<AlertaRutaResponse> listarVigentes(Integer rutaId) {
        String sql = """
                SELECT a.id, a.incidencia_django_id, a.ruta_id, a.categoria, a.severidad,
                       a.titulo, a.descripcion, a.ubicacion, a.vigente_desde, a.vigente_hasta
                FROM alertas_ruta a
                JOIN rutas r ON r.id = a.ruta_id
                WHERE a.activa = true
                  AND r.activa = true
                  AND (a.vigente_hasta IS NULL OR a.vigente_hasta >= now())
                  AND (CAST(:rutaId AS integer) IS NULL OR a.ruta_id = :rutaId)
                ORDER BY CASE a.severidad
                             WHEN 'critical' THEN 0
                             WHEN 'high' THEN 1
                             WHEN 'medium' THEN 2
                             ELSE 3
                         END,
                         a.vigente_desde DESC,
                         a.id DESC
                LIMIT 100
                """;
        return jdbc.query(
                sql,
                new MapSqlParameterSource("rutaId", rutaId),
                ALERTA_MAPPER);
    }

    public void retirar(int incidenciaDjangoId) {
        jdbc.update(
                "UPDATE alertas_ruta SET activa = false, actualizado_en = now() "
                        + "WHERE incidencia_django_id = :incidenciaDjangoId OR id = :incidenciaDjangoId",
                new MapSqlParameterSource("incidenciaDjangoId", incidenciaDjangoId));
    }

    private static AlertaRutaResponse mapear(ResultSet rs, int rowNum) throws SQLException {
        return new AlertaRutaResponse(
                rs.getInt("id"),
                rs.getInt("incidencia_django_id"),
                rs.getInt("ruta_id"),
                rs.getString("categoria"),
                rs.getString("severidad"),
                rs.getString("titulo"),
                rs.getString("descripcion"),
                rs.getString("ubicacion"),
                rs.getObject("vigente_desde", java.time.OffsetDateTime.class),
                rs.getObject("vigente_hasta", java.time.OffsetDateTime.class));
    }

    public static class RutaAlertaNoDisponibleException extends RuntimeException {

        public RutaAlertaNoDisponibleException(Integer rutaId) {
            super("La ruta " + rutaId + " no existe o no está activa");
        }
    }
}
