package com.nuevocalifornia.transporte.dto;

import java.math.BigDecimal;

public record RutaResumenResponse(
        Integer id,
        Integer lineaId,
        String letra,
        String nombre,
        String empresa,
        String sentido,
        BigDecimal tarifa,
        String color,
        String origen,
        String destino,
        Long longitudM,
        Integer frecuenciaMin,
        String estado) {
}
