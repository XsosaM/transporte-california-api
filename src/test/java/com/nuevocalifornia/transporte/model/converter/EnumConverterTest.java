package com.nuevocalifornia.transporte.model.converter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.nuevocalifornia.transporte.model.enums.EstadoPersonal;
import com.nuevocalifornia.transporte.model.enums.Sentido;
import org.junit.jupiter.api.Test;

class EnumConverterTest {

    @Test
    void convierteEstadoConTextoExactoDeLaBase() {
        EstadoPersonalConverter converter = new EstadoPersonalConverter();

        assertEquals("De vacaciones", converter.convertToDatabaseColumn(EstadoPersonal.DE_VACACIONES));
        assertEquals(EstadoPersonal.DE_VACACIONES, converter.convertToEntityAttribute("De vacaciones"));
    }

    @Test
    void rechazaValoresDeBaseDesconocidos() {
        SentidoConverter converter = new SentidoConverter();

        assertThrows(IllegalArgumentException.class, () -> converter.convertToEntityAttribute("Norte"));
    }
}
