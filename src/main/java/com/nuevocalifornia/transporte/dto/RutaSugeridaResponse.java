package com.nuevocalifornia.transporte.dto;

import java.math.BigDecimal;

public record RutaSugeridaResponse(
        Integer rutaId,
        String letra,
        String sentido,
        BigDecimal tarifa,
        String color,
        ParaderoParRuta paraderoSubida,
        ParaderoParRuta paraderoBajada,
        Long distanciaAPieM,
        Integer tiempoAPieMin,
        Integer paradas,
        Integer tiempoEnBusMin,
        Integer tiempoTotalMin,
        Integer etaMin,
        boolean enVivo) {

    public record ParaderoParRuta(Integer id, String nombre, Double lat, Double lng) {
    }
}
