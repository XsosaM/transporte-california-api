package com.nuevocalifornia.transporte.dto;

import java.time.LocalDate;

public record PersonalResponse(
        Integer id,
        Integer empresaId,
        String dni,
        String nombres,
        String apellidos,
        String rol,
        String numeroLicencia,
        String licenciaCategoria,
        LocalDate licenciaVencimiento,
        String telefono,
        String estado) {
}
