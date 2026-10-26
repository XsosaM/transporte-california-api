package com.nuevocalifornia.transporte.dto;

import java.util.List;

public record CoordenadasRutaResponse(
        String type,
        PropiedadesRuta properties,
        GeometriaRuta geometry) {

    public record PropiedadesRuta(Integer rutaId, String letra, String sentido) {
    }

    public record GeometriaRuta(String type, List<List<Double>> coordinates) {
    }
}
