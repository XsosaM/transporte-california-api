package com.nuevocalifornia.transporte.dto;

public record ParaderoResponse(
        Integer id,
        String nombre,
        String referencia,
        Double lat,
        Double lng,
        Integer orden,
        String tipo) {
}
