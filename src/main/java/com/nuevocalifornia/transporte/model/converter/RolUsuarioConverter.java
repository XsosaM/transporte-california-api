package com.nuevocalifornia.transporte.model.converter;

import com.nuevocalifornia.transporte.model.enums.RolUsuario;
import jakarta.persistence.Converter;

@Converter
public class RolUsuarioConverter extends StringEnumConverter<RolUsuario> {

    public RolUsuarioConverter() {
        super(RolUsuario.class);
    }
}
