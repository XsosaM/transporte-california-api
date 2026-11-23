package com.nuevocalifornia.transporte.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record UnidadRequest(
        @NotNull @Positive Integer lineaId,
        @NotBlank @Size(max = 10) String numeroPadron,
        @NotBlank @Size(max = 10) String placa,
        @NotNull @Positive Integer capacidadPasajeros,
        @NotNull LocalDate fechaSoatVencimiento,
        @NotNull LocalDate fechaRevisionTecnicaVencimiento,
        @Pattern(regexp = "Activo|En mantenimiento|Suspendido|De baja")
        String estado) {
}
