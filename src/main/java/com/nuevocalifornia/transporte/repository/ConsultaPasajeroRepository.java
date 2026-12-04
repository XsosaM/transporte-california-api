package com.nuevocalifornia.transporte.repository;

import com.nuevocalifornia.transporte.dto.BuscarRutasRequest;
import com.nuevocalifornia.transporte.dto.CoordenadasRutaResponse;
import com.nuevocalifornia.transporte.dto.ParaderoCercanoResponse;
import com.nuevocalifornia.transporte.dto.ParaderoResponse;
import com.nuevocalifornia.transporte.dto.RutaResumenResponse;
import com.nuevocalifornia.transporte.dto.RutaSugeridaResponse;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class ConsultaPasajeroRepository {

    private final NamedParameterJdbcTemplate jdbc;

    public ConsultaPasajeroRepository(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public Page<RutaResumenResponse> listarRutas(Integer empresaId, Integer lineaId, Pageable pageable) {
        String filtros = " WHERE r.activa = true"
                + " AND (CAST(:empresaId AS integer) IS NULL OR l.empresa_id = :empresaId)"
                + " AND (CAST(:lineaId AS integer) IS NULL OR l.id = :lineaId)";
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("empresaId", empresaId)
                .addValue("lineaId", lineaId)
                .addValue("limit", pageable.getPageSize())
                .addValue("offset", pageable.getOffset());
        String base = """
                FROM rutas r
                JOIN lineas l ON l.id = r.linea_id
                JOIN empresas e ON e.id = l.empresa_id
                LEFT JOIN LATERAL (
                    SELECT p.nombre
                    FROM ruta_paraderos rp
                    JOIN paraderos p ON p.id = rp.paradero_id
                    WHERE rp.ruta_id = r.id
                    ORDER BY rp.orden
                    LIMIT 1
                ) primero ON true
                LEFT JOIN LATERAL (
                    SELECT p.nombre
                    FROM ruta_paraderos rp
                    JOIN paraderos p ON p.id = rp.paradero_id
                    WHERE rp.ruta_id = r.id
                    ORDER BY rp.orden DESC
                    LIMIT 1
                ) ultimo ON true
                """;
        String sql = """
                SELECT r.id, l.id AS linea_id, l.letra_identificador,
                       'Línea ' || l.letra_identificador || ' - ' || initcap(r.sentido) AS nombre,
                       e.razon_social, upper(r.sentido) AS sentido, r.tarifa_regular,
                       l.color_ruta, primero.nombre AS origen, ultimo.nombre AS destino,
                       round(ST_Length(r.geom_trazado::geography))::bigint AS longitud_m
                """ + base + filtros + """
                 ORDER BY l.letra_identificador, r.sentido, r.id
                 LIMIT :limit OFFSET :offset
                """;
        List<RutaResumenResponse> content = jdbc.query(sql, params, (rs, rowNum) ->
                new RutaResumenResponse(
                        rs.getInt("id"),
                        rs.getInt("linea_id"),
                        rs.getString("letra_identificador"),
                        rs.getString("nombre"),
                        rs.getString("razon_social"),
                        rs.getString("sentido"),
                        rs.getBigDecimal("tarifa_regular"),
                        rs.getString("color_ruta"),
                        rs.getString("origen"),
                        rs.getString("destino"),
                        rs.getLong("longitud_m"),
                        null,
                        "ACTIVO"));
        Long total = jdbc.queryForObject(
                "SELECT count(*) " + base + filtros,
                params,
                Long.class);
        return new PageImpl<>(content, pageable, total == null ? 0 : total);
    }

    public Optional<CoordenadasRutaResponse> obtenerCoordenadas(Integer rutaId) {
        String sql = """
                SELECT r.id, l.letra_identificador, upper(r.sentido) AS sentido,
                       ST_AsText(r.geom_trazado) AS trazado
                FROM rutas r
                JOIN lineas l ON l.id = r.linea_id
                WHERE r.id = :rutaId AND r.activa = true
                """;
        List<CoordenadasRutaResponse> resultados = jdbc.query(
                sql,
                Map.of("rutaId", rutaId),
                (rs, rowNum) -> {
                    String trazado = rs.getString("trazado");
                    List<List<Double>> coordinates = GeoJsonCoordinates.parseLineStringWkt(trazado);
                    return new CoordenadasRutaResponse(
                            "Feature",
                            new CoordenadasRutaResponse.PropiedadesRuta(
                                    rs.getInt("id"),
                                    rs.getString("letra_identificador"),
                                    rs.getString("sentido")),
                            new CoordenadasRutaResponse.GeometriaRuta("LineString", coordinates));
                });
        return resultados.stream().findFirst();
    }

    public List<ParaderoResponse> listarParaderos(Integer rutaId) {
        String sql;
        MapSqlParameterSource params = new MapSqlParameterSource();
        if (rutaId == null) {
            sql = """
                    SELECT p.id, p.nombre, p.referencia,
                           ST_Y(p.geom_ubicacion) AS lat, ST_X(p.geom_ubicacion) AS lng,
                           NULL::integer AS orden, NULL::varchar AS tipo
                    FROM paraderos p
                    ORDER BY p.nombre, p.id
                    """;
        } else {
            sql = """
                    SELECT p.id, p.nombre, p.referencia,
                           ST_Y(p.geom_ubicacion) AS lat, ST_X(p.geom_ubicacion) AS lng,
                           rp.orden, rp.tipo
                    FROM ruta_paraderos rp
                    JOIN paraderos p ON p.id = rp.paradero_id
                    JOIN rutas r ON r.id = rp.ruta_id
                    WHERE rp.ruta_id = :rutaId AND r.activa = true
                    ORDER BY rp.orden
                    """;
            params.addValue("rutaId", rutaId);
        }
        return jdbc.query(sql, params, (rs, rowNum) -> new ParaderoResponse(
                rs.getInt("id"),
                rs.getString("nombre"),
                rs.getString("referencia"),
                rs.getDouble("lat"),
                rs.getDouble("lng"),
                (Integer) rs.getObject("orden"),
                rs.getString("tipo")));
    }

    public List<ParaderoCercanoResponse> paraderosCercanos(double lat, double lng, int limite) {
        String sql = """
                WITH punto AS (
                    SELECT ST_SetSRID(ST_MakePoint(:lng, :lat), 4326) AS geom
                )
                SELECT p.id, p.nombre,
                       round(ST_Distance(p.geom_ubicacion::geography, punto.geom::geography))::bigint AS distancia_m,
                       COALESCE(
                           array_agg(DISTINCT l.letra_identificador || '-' || upper(r.sentido))
                               FILTER (WHERE r.id IS NOT NULL),
                           ARRAY[]::varchar[]
                       ) AS rutas
                FROM paraderos p
                CROSS JOIN punto
                LEFT JOIN ruta_paraderos rp ON rp.paradero_id = p.id
                LEFT JOIN rutas r ON r.id = rp.ruta_id AND r.activa = true
                LEFT JOIN lineas l ON l.id = r.linea_id
                GROUP BY p.id, p.nombre, p.geom_ubicacion, punto.geom
                ORDER BY ST_Distance(p.geom_ubicacion::geography, punto.geom::geography), p.id
                LIMIT :limite
                """;
        return jdbc.query(sql,
                new MapSqlParameterSource().addValue("lat", lat).addValue("lng", lng).addValue("limite", limite),
                (rs, rowNum) -> {
                    java.sql.Array arr = rs.getArray("rutas");
                    List<String> rutasList = (arr != null && arr.getArray() instanceof String[] strs)
                            ? List.of(strs)
                            : List.of();
                    return new ParaderoCercanoResponse(
                            rs.getInt("id"),
                            rs.getString("nombre"),
                            rs.getLong("distancia_m"),
                            rutasList);
                });
    }

    public List<RutaSugeridaResponse> buscarRutas(
            BuscarRutasRequest request,
            int radioMaximo,
            int velocidadAPie,
            double velocidadBusKmH) {
        String sql = """
                WITH punto AS (
                    SELECT ST_SetSRID(ST_MakePoint(:origenLng, :origenLat), 4326) AS origen,
                           ST_SetSRID(ST_MakePoint(:destinoLng, :destinoLat), 4326) AS destino
                ),
                paradas AS (
                    SELECT r.id AS ruta_id, l.letra_identificador, upper(r.sentido) AS sentido,
                           r.tarifa_regular, l.color_ruta, r.geom_trazado,
                           rp.orden, rp.tipo, p.id AS paradero_id, p.nombre, p.geom_ubicacion,
                           punto.origen, punto.destino,
                           ST_Distance(p.geom_ubicacion::geography, punto.origen::geography) AS distancia_origen,
                           ST_Distance(p.geom_ubicacion::geography, punto.destino::geography) AS distancia_destino
                    FROM rutas r
                    JOIN lineas l ON l.id = r.linea_id
                    JOIN ruta_paraderos rp ON rp.ruta_id = r.id
                    JOIN paraderos p ON p.id = rp.paradero_id
                    CROSS JOIN punto
                    WHERE r.activa = true
                ),
                subida_rankeada AS (
                    SELECT *, row_number() OVER (
                        PARTITION BY ruta_id ORDER BY distancia_origen, orden
                    ) AS fila
                    FROM paradas
                    WHERE tipo IS NULL OR tipo IN ('Subida', 'Ambos', 'INICIAL', 'INTERMEDIO')
                ),
                subida AS (
                    SELECT * FROM subida_rankeada
                    WHERE fila = 1 AND distancia_origen <= GREATEST(:radio, 1500)
                ),
                bajada_rankeada AS (
                    SELECT s.ruta_id, s.letra_identificador, s.sentido, s.tarifa_regular, s.color_ruta,
                           s.geom_trazado, s.orden AS orden_subida, s.paradero_id AS subida_id,
                           s.nombre AS subida_nombre, s.geom_ubicacion AS subida_geom,
                           s.distancia_origen, p.paradero_id AS bajada_id, p.nombre AS bajada_nombre,
                           p.geom_ubicacion AS bajada_geom, p.orden AS orden_bajada,
                           p.distancia_destino,
                           row_number() OVER (
                               PARTITION BY s.ruta_id ORDER BY p.distancia_destino, p.orden
                           ) AS fila_bajada
                    FROM subida s
                    JOIN paradas p ON p.ruta_id = s.ruta_id AND p.orden > s.orden
                    WHERE p.tipo IS NULL OR p.tipo IN ('Bajada', 'Ambos', 'INTERMEDIO', 'FINAL')
                ),
                elegidas AS (
                    SELECT *, distancia_destino AS caminata_destino
                    FROM bajada_rankeada
                    WHERE fila_bajada = 1 AND distancia_destino <= GREATEST(:radio, 1500)
                ),
                calculadas AS (
                    SELECT ruta_id, letra_identificador, sentido, tarifa_regular, color_ruta,
                           subida_id, subida_nombre,
                           ST_Y(subida_geom) AS subida_lat, ST_X(subida_geom) AS subida_lng,
                           bajada_id, bajada_nombre,
                           ST_Y(bajada_geom) AS bajada_lat, ST_X(bajada_geom) AS bajada_lng,
                           round(distancia_origen + caminata_destino)::bigint AS distancia_a_pie_m,
                           ceil((distancia_origen + caminata_destino) / :velocidadAPie)::integer AS tiempo_a_pie_min,
                           orden_bajada - orden_subida AS paradas,
                           GREATEST(1, ceil(
                               ST_Length(ST_LineSubstring(
                                   geom_trazado,
                                   LEAST(ST_LineLocatePoint(geom_trazado, subida_geom),
                                         ST_LineLocatePoint(geom_trazado, bajada_geom)),
                                   GREATEST(ST_LineLocatePoint(geom_trazado, subida_geom),
                                            ST_LineLocatePoint(geom_trazado, bajada_geom))
                               )::geography) / :velocidadBusMMin
                           )::integer) AS tiempo_en_bus_min
                    FROM elegidas
                )
                SELECT *
                FROM calculadas
                ORDER BY (tiempo_a_pie_min + tiempo_en_bus_min) ASC, distancia_a_pie_m ASC, ruta_id ASC
                """;
        double velocidadBusMMin = velocidadBusKmH * 1000.0 / 60.0;
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("origenLat", request.origen().lat())
                .addValue("origenLng", request.origen().lng())
                .addValue("destinoLat", request.destino().lat())
                .addValue("destinoLng", request.destino().lng())
                .addValue("radio", radioMaximo)
                .addValue("velocidadAPie", velocidadAPie)
                .addValue("velocidadBusMMin", velocidadBusMMin);
        return jdbc.query(sql, params, (rs, rowNum) -> {
            int tiempoAPie = rs.getInt("tiempo_a_pie_min");
            int tiempoEnBus = rs.getInt("tiempo_en_bus_min");
            return new RutaSugeridaResponse(
                    rs.getInt("ruta_id"),
                    rs.getString("letra_identificador"),
                    rs.getString("sentido"),
                    rs.getBigDecimal("tarifa_regular"),
                    rs.getString("color_ruta"),
                    new RutaSugeridaResponse.ParaderoParRuta(
                            rs.getInt("subida_id"),
                            rs.getString("subida_nombre"),
                            rs.getDouble("subida_lat"),
                            rs.getDouble("subida_lng")),
                    new RutaSugeridaResponse.ParaderoParRuta(
                            rs.getInt("bajada_id"),
                            rs.getString("bajada_nombre"),
                            rs.getDouble("bajada_lat"),
                            rs.getDouble("bajada_lng")),
                    rs.getLong("distancia_a_pie_m"),
                    tiempoAPie,
                    rs.getInt("paradas"),
                    tiempoEnBus,
                    tiempoAPie + tiempoEnBus,
                    null,
                    false);
        });
    }
}
