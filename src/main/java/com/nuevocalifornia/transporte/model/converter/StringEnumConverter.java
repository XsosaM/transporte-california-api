package com.nuevocalifornia.transporte.model.converter;

import com.nuevocalifornia.transporte.model.enums.DatabaseEnum;
import jakarta.persistence.AttributeConverter;

public abstract class StringEnumConverter<E extends Enum<E> & DatabaseEnum>
        implements AttributeConverter<E, String> {

    private final Class<E> enumType;

    protected StringEnumConverter(Class<E> enumType) {
        this.enumType = enumType;
    }

    @Override
    public String convertToDatabaseColumn(E value) {
        return value == null ? null : value.databaseValue();
    }

    @Override
    public E convertToEntityAttribute(String value) {
        if (value == null) {
            return null;
        }
        for (E enumValue : enumType.getEnumConstants()) {
            if (enumValue.databaseValue().equals(value)) {
                return enumValue;
            }
        }
        throw new IllegalArgumentException(
                "Valor de base de datos no reconocido para " + enumType.getSimpleName() + ": " + value);
    }
}
