package com.nuevocalifornia.transporte.dto;

import java.time.OffsetDateTime;

public record AlertaRutaResponse(
        Integer id,
        Integer incidenciaDjangoId,
        Integer rutaId,
        String categoria,
        String severidad,
        String titulo,
        String descripcion,
        String ubicacion,
        OffsetDateTime vigenteDesde,
        OffsetDateTime vigenteHasta) {
}
