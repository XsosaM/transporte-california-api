package com.nuevocalifornia.transporte.model.converter;

import com.nuevocalifornia.transporte.model.enums.TipoParadero;
import jakarta.persistence.Converter;

@Converter
public class TipoParaderoConverter extends StringEnumConverter<TipoParadero> {

    public TipoParaderoConverter() {
        super(TipoParadero.class);
    }
}
