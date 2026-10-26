package com.nuevocalifornia.transporte.repository;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import org.junit.jupiter.api.Test;

class GeoJsonCoordinatesTest {

    @Test
    void convierteTrazadoWktAOrdenGeoJsonLongitudLatitud() {
        List<List<Double>> coordinates =
                GeoJsonCoordinates.parseLineStringWkt("LINESTRING (-79.03 -8.11, -79.02 -8.09)");

        assertEquals(List.of(List.of(-79.03, -8.11), List.of(-79.02, -8.09)), coordinates);
    }
}
