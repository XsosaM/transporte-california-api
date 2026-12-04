package com.nuevocalifornia.transporte.exception;

import com.nuevocalifornia.transporte.dto.ErrorResponse;
import com.nuevocalifornia.transporte.service.AutenticacionService;
import com.nuevocalifornia.transporte.repository.AlertaRutaRepository;
import com.nuevocalifornia.transporte.service.PasajeroAutenticacionService;
import com.nuevocalifornia.transporte.service.RecursoNoEncontradoException;
import com.nuevocalifornia.transporte.service.UsuarioInactivoException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolationException;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

@RestControllerAdvice
public class ApiExceptionHandler {

    private static final Logger LOGGER = LoggerFactory.getLogger(ApiExceptionHandler.class);
    private static final ZoneId LIMA = ZoneId.of("America/Lima");

    @ExceptionHandler(RecursoNoEncontradoException.class)
    public ResponseEntity<ErrorResponse> manejarNoEncontrado(
            RecursoNoEncontradoException exception, HttpServletRequest request) {
        return respuesta(HttpStatus.NOT_FOUND, exception.getMessage(), request);
    }

    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ErrorResponse> manejarRutaNoEncontrada(
            NoResourceFoundException exception, HttpServletRequest request) {
        return respuesta(HttpStatus.NOT_FOUND, "El recurso solicitado no existe", request);
    }

    @ExceptionHandler(IllegalStateException.class)
    public ResponseEntity<ErrorResponse> manejarEstadoInvalido(
            IllegalStateException exception, HttpServletRequest request) {
        return respuesta(HttpStatus.CONFLICT, exception.getMessage(), request);
    }

    @ExceptionHandler(AlertaRutaRepository.RutaAlertaNoDisponibleException.class)
    public ResponseEntity<ErrorResponse> manejarRutaAlertaNoDisponible(
            AlertaRutaRepository.RutaAlertaNoDisponibleException exception,
            HttpServletRequest request) {
        return respuesta(HttpStatus.BAD_REQUEST, exception.getMessage(), request);
    }

    @ExceptionHandler({
            AutenticacionService.CredencialesInvalidasException.class,
            PasajeroAutenticacionService.CredencialesPasajeroInvalidasException.class,
            UsuarioInactivoException.class
    })
    public ResponseEntity<ErrorResponse> manejarAutenticacion(
            RuntimeException exception, HttpServletRequest request) {
        return respuesta(HttpStatus.UNAUTHORIZED, exception.getMessage(), request);
    }

    @ExceptionHandler(PasajeroAutenticacionService.CuentaPasajeroExistenteException.class)
    public ResponseEntity<ErrorResponse> manejarCuentaPasajeroExistente(
            PasajeroAutenticacionService.CuentaPasajeroExistenteException exception,
            HttpServletRequest request) {
        return respuesta(HttpStatus.CONFLICT, exception.getMessage(), request);
    }

    @ExceptionHandler({
            MethodArgumentNotValidException.class,
            ConstraintViolationException.class,
            HandlerMethodValidationException.class,
            HttpMessageNotReadableException.class,
            IllegalArgumentException.class
    })
    public ResponseEntity<ErrorResponse> manejarSolicitudInvalida(
            Exception exception, HttpServletRequest request) {
        String message = exception instanceof MethodArgumentNotValidException validationException
                ? validationException.getBindingResult().getFieldErrors().stream()
                        .map(error -> error.getField() + ": " + error.getDefaultMessage())
                        .collect(Collectors.joining("; "))
                : exception instanceof ConstraintViolationException validationException
                        ? validationException.getConstraintViolations().stream()
                                .map(jakarta.validation.ConstraintViolation::getMessage)
                                .collect(Collectors.joining("; "))
                        : exception instanceof IllegalArgumentException
                                ? exception.getMessage()
                                : "La solicitud contiene datos inválidos";
        return respuesta(HttpStatus.BAD_REQUEST, message, request);
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ErrorResponse> manejarConflicto(
            DataIntegrityViolationException exception, HttpServletRequest request) {
        LOGGER.warn("Conflicto de integridad al procesar {} {}", request.getMethod(), request.getRequestURI());
        String sqlState = sqlState(exception);
        HttpStatus status = "23503".equals(sqlState) || "23514".equals(sqlState)
                ? HttpStatus.BAD_REQUEST
                : HttpStatus.CONFLICT;
        return respuesta(
                status,
                status == HttpStatus.CONFLICT
                        ? "La operación entra en conflicto con datos existentes"
                        : "La operación no cumple una relación o restricción de la base de datos",
                request);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> manejarErrorInterno(
            Exception exception, HttpServletRequest request) {
        LOGGER.error("Error inesperado al procesar {} {}", request.getMethod(), request.getRequestURI(), exception);
        return respuesta(
                HttpStatus.INTERNAL_SERVER_ERROR,
                "Ocurrió un error interno al procesar la solicitud",
                request);
    }

    private ResponseEntity<ErrorResponse> respuesta(
            HttpStatus status, String message, HttpServletRequest request) {
        ErrorResponse body = new ErrorResponse(
                OffsetDateTime.now(LIMA),
                status.value(),
                status.getReasonPhrase(),
                message,
                request.getRequestURI());
        return ResponseEntity.status(status).body(body);
    }

    private String sqlState(Throwable exception) {
        Throwable cause = exception;
        while (cause != null) {
            if (cause instanceof SQLException sqlException && sqlException.getSQLState() != null) {
                return sqlException.getSQLState();
            }
            cause = cause.getCause();
        }
        return null;
    }
}
