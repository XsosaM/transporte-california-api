package com.nuevocalifornia.transporte.model.converter;

import com.nuevocalifornia.transporte.model.enums.Sentido;
import jakarta.persistence.Converter;

@Converter
public class SentidoConverter extends StringEnumConverter<Sentido> {

    public SentidoConverter() {
        super(Sentido.class);
    }
}
