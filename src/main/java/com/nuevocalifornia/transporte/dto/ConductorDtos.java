package com.nuevocalifornia.transporte.dto;

import java.util.List;

public final class ConductorDtos {

    private ConductorDtos() {
    }

    public record LoginConductorRequest(
            String usuario,
            String dni,
            String password) {

        public String identificador() {
            if (usuario != null && !usuario.isBlank()) {
                return usuario.trim();
            }
            return dni != null ? dni.trim() : "";
        }
    }

    public record UsuarioAppDto(
            Long id,
            String tipo,
            String nombre,
            String email,
            String telefono,
            String fotoUrl,
            String proveedor,
            boolean debeCambiarPassword) {
    }

    public record ConductorDataDto(
            Long personalId,
            String nombres,
            String apellidos,
            String licenciaCategoria,
            String licenciaVencimiento) {
    }

    public record AuthConductorResponse(
            String accessToken,
            String refreshToken,
            String tokenType,
            String expiraEn,
            UsuarioAppDto usuario,
            ConductorDataDto conductor) {
    }

    public record UnidadTurnoDto(
            Long id,
            String placa,
            String numeroPadron,
            String soatVencimiento,
            String revisionTecnicaVencimiento) {
    }

    public record RutaTurnoDto(
            Long id,
            Long lineaId,
            String letra,
            String sentido,
            String color,
            Double tarifa) {
    }

    public record TurnoConductorDto(
            Integer turnoId,
            String fecha,
            String horaSalidaProgramada,
            String horaLlegadaEstimada,
            String horaSalidaReal,
            String estado,
            UnidadTurnoDto unidad,
            RutaTurnoDto ruta,
            boolean puedeIniciar,
            String motivoNoPuedeIniciar,
            Long incidenciaActivaId) {
    }

    public record ResumenVueltaDto(
            Integer turnoId,
            String horaSalidaReal,
            String horaLlegadaReal,
            int duracionMin,
            int diferenciaMin,
            boolean cumplioHorario) {
    }

    public record PosicionItem(
            double lat,
            double lng,
            Float velocidadKmh,
            Integer rumboGrados,
            Float precisionM,
            String registradoEn) {
    }

    public record PosicionesRequest(
            Integer turnoId,
            List<PosicionItem> posiciones) {
    }

    public record IncidenciaConductorRequest(
            Integer turnoId,
            String tipo,
            String descripcion,
            Double lat,
            Double lng) {
    }

    public record UnidadPosicionDto(
            Long viajeId,
            Long unidadId,
            Long rutaId,
            String letra,
            String sentido,
            String color,
            String placa,
            String numeroPadron,
            String conductorNombre,
            double lat,
            double lng,
            Float velocidadKmh,
            Integer rumboGrados,
            String registradoEn,
            boolean enVivo,
            String proximoParadero,
            Integer etaMin,
            String ocupacion) {
    }

    public record OcupacionRequest(
            String ocupacion) {
    }

    public record ColaborativoBusRequest(
            String sessionKey,
            Long rutaId,
            String letra,
            String sentido,
            String color,
            double lat,
            double lng,
            Float velocidadKmh,
            Integer rumboGrados,
            String ocupacion) {
    }

    public record ParaderoSeguridadDto(
            Long paraderoId,
            String nombre,
            double lat,
            double lng,
            boolean iluminado,
            boolean serenazgo,
            boolean comerciosCerca,
            double calificacion,
            int totalReportes,
            String nivelSeguridad,
            String recomendacion) {
    }

    public record ParaderoSeguridadRequest(
            Long paraderoId,
            String nombre,
            Double lat,
            Double lng,
            Boolean iluminado,
            Boolean serenazgo,
            Boolean comerciosCerca,
            Integer calificacion) {
    }

    public record PasajeroEsperandoRequest(
            String pasajeroKey,
            String nombre,
            Long rutaId,
            String letra,
            double lat,
            double lng,
            Integer cantidadPersonas,
            String paraderoCercano) {
    }

    public record PasajeroEsperandoDto(
            Long id,
            String pasajeroKey,
            String nombre,
            Long rutaId,
            String letra,
            String sentido,
            double lat,
            double lng,
            int cantidadPersonas,
            String paraderoNombre,
            String tiempoEspera,
            boolean enVivoApp) {
    }
}
