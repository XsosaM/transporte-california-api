package com.nuevocalifornia.transporte.config;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import org.springframework.http.HttpStatus;

public final class SecurityErrorWriter {

    private SecurityErrorWriter() {
    }

    public static void write(
            HttpServletRequest request,
            HttpServletResponse response,
            HttpStatus status,
            String message) throws IOException {
        response.setStatus(status.value());
        response.setContentType("application/json");
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        String path = request.getRequestURI()
                .replace("\\", "\\\\")
                .replace("\"", "\\\"");
        response.getWriter().printf(
                "{\"timestamp\":\"%s\",\"status\":%d,\"error\":\"%s\","
                        + "\"message\":\"%s\",\"path\":\"%s\"}",
                OffsetDateTime.now(ZoneId.of("America/Lima")),
                status.value(),
                status.getReasonPhrase(),
                message,
                path);
    }
}
