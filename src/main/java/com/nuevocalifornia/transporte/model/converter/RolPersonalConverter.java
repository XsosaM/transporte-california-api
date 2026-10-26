package com.nuevocalifornia.transporte.model.converter;

import com.nuevocalifornia.transporte.model.enums.RolPersonal;
import jakarta.persistence.Converter;

@Converter
public class RolPersonalConverter extends StringEnumConverter<RolPersonal> {

    public RolPersonalConverter() {
        super(RolPersonal.class);
    }
}
