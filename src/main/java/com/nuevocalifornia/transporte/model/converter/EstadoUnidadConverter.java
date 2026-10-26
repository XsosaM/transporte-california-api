package com.nuevocalifornia.transporte.model.converter;

import com.nuevocalifornia.transporte.model.enums.EstadoUnidad;
import jakarta.persistence.Converter;

@Converter
public class EstadoUnidadConverter extends StringEnumConverter<EstadoUnidad> {

    public EstadoUnidadConverter() {
        super(EstadoUnidad.class);
    }
}
