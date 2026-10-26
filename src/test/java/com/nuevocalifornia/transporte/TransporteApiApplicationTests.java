package com.nuevocalifornia.transporte;

import com.nuevocalifornia.transporte.dto.SaludResponse;
import com.nuevocalifornia.transporte.service.SaludService;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class TransporteApiApplicationTests {

    @Test
    void saludIncluyeVersionPostgisYCantidadDeRutasActivas() {
        JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);
        when(jdbcTemplate.queryForObject(
                "SELECT extversion FROM pg_extension WHERE extname = 'postgis'",
                String.class)).thenReturn("3.6.2");
        when(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM rutas WHERE activa = true",
                Long.class)).thenReturn(4L);

        SaludResponse response = new SaludService(jdbcTemplate).consultarSalud();

        assertEquals("OK", response.estado());
        assertEquals("3.6.2", response.postgis());
        assertEquals(4, response.rutasActivas());
    }
}
