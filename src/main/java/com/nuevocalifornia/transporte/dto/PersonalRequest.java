package com.nuevocalifornia.transporte.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record PersonalRequest(
        @NotBlank @Pattern(regexp = "[0-9]{8}") String dni,
        @NotBlank @Size(max = 100) String nombres,
        @NotBlank @Size(max = 100) String apellidos,
        @Pattern(regexp = "Conductor|Despachador|Inspector") String rol,
        @Size(max = 20) String numeroLicencia,
        @Size(max = 10) String licenciaCategoria,
        LocalDate licenciaVencimiento,
        @Size(max = 20) String telefono,
        @Pattern(regexp = "Activo|De descanso|De vacaciones|Suspendido|Baja")
        String estado) {
}
