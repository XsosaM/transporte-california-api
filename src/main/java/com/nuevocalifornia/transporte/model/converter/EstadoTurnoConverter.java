package com.nuevocalifornia.transporte.model.converter;

import com.nuevocalifornia.transporte.model.enums.EstadoTurno;
import jakarta.persistence.Converter;

@Converter
public class EstadoTurnoConverter extends StringEnumConverter<EstadoTurno> {

    public EstadoTurnoConverter() {
        super(EstadoTurno.class);
    }
}
