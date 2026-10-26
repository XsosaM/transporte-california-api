package com.nuevocalifornia.transporte.model.converter;

import com.nuevocalifornia.transporte.model.enums.EstadoPersonal;
import jakarta.persistence.Converter;

@Converter
public class EstadoPersonalConverter extends StringEnumConverter<EstadoPersonal> {

    public EstadoPersonalConverter() {
        super(EstadoPersonal.class);
    }
}
