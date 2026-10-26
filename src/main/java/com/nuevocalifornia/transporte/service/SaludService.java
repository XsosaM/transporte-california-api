package com.nuevocalifornia.transporte.service;

import com.nuevocalifornia.transporte.dto.SaludResponse;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

@Service
public class SaludService {

    private final JdbcTemplate jdbcTemplate;

    public SaludService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public SaludResponse consultarSalud() {
        String versionPostgis = jdbcTemplate.queryForObject(
                "SELECT extversion FROM pg_extension WHERE extname = 'postgis'",
                String.class);
        Long rutasActivas = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM rutas WHERE activa = true",
                Long.class);
        if (rutasActivas == null) {
            throw new IllegalStateException("La consulta de rutas activas no devolvió un resultado");
        }

        return new SaludResponse("OK", versionPostgis, rutasActivas);
    }
}
