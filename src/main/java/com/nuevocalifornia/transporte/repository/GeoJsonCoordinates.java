package com.nuevocalifornia.transporte.repository;

import java.util.Arrays;
import java.util.List;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.LineString;
import org.locationtech.jts.io.ParseException;
import org.locationtech.jts.io.WKTReader;

public final class GeoJsonCoordinates {

    private GeoJsonCoordinates() {
    }

    public static List<List<Double>> parseLineStringWkt(String wkt) {
        try {
            if (!(new WKTReader().read(wkt) instanceof LineString lineString)) {
                throw new IllegalStateException("El trazado de la ruta no es un LineString");
            }
            return Arrays.stream(lineString.getCoordinates())
                    .map(GeoJsonCoordinates::toPosition)
                    .toList();
        } catch (ParseException exception) {
            throw new IllegalStateException("No se pudo interpretar el trazado de la ruta", exception);
        }
    }

    private static List<Double> toPosition(Coordinate coordinate) {
        return List.of(coordinate.getX(), coordinate.getY());
    }
}
