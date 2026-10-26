package com.nuevocalifornia.transporte.dto;

import java.util.List;

public record ParaderoCercanoResponse(
        Integer id,
        String nombre,
        Long distanciaM,
        List<String> rutas) {
}
