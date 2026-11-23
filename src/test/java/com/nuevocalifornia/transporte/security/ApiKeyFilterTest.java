package com.nuevocalifornia.transporte.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class ApiKeyFilterTest {

    @Test
    void rechazaSolicitudesDePasajerosSinClave() throws Exception {
        ApiKeyFilter filter = new ApiKeyFilter("clave-de-prueba", "clave-django");
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/rutas");
        request.setServletPath("/api/v1/rutas");
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        filter.doFilter(request, response, chain);

        assertEquals(401, response.getStatus());
        assertTrue(response.getContentAsString().contains("Clave de aplicación"));
    }

    @Test
    void permiteSolicitudesDePasajerosConClaveValida() throws Exception {
        ApiKeyFilter filter = new ApiKeyFilter("clave-de-prueba", "clave-django");
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/rutas");
        request.setServletPath("/api/v1/rutas");
        request.addHeader("X-API-Key", "clave-de-prueba");
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        filter.doFilter(request, response, chain);

        assertEquals(200, response.getStatus());
        assertEquals(request, chain.getRequest());
    }

    @Test
    void solicitudesDeDjangoRequierenSuClaveIndependiente() throws Exception {
        ApiKeyFilter filter = new ApiKeyFilter("clave-app", "clave-django");
        MockHttpServletRequest request =
                new MockHttpServletRequest("PUT", "/api/v1/integraciones/django/incidencias/5");
        request.setServletPath("/api/v1/integraciones/django/incidencias/5");
        request.addHeader("X-API-Key", "clave-app");
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        filter.doFilter(request, response, chain);
        assertEquals(401, response.getStatus());

        request = new MockHttpServletRequest("PUT", "/api/v1/integraciones/django/incidencias/5");
        request.setServletPath("/api/v1/integraciones/django/incidencias/5");
        request.addHeader("X-API-Key", "clave-django");
        response = new MockHttpServletResponse();
        chain = new MockFilterChain();
        filter.doFilter(request, response, chain);

        assertEquals(200, response.getStatus());
        assertEquals(request, chain.getRequest());
    }
}
