package com.nuevocalifornia.transporte.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.Pattern;

import java.time.OffsetDateTime;

public record AlertaRutaRequest(
        @NotNull(message = "La ruta de la API es obligatoria") @Positive Integer rutaId,
        @NotBlank(message = "La categoría es obligatoria")
        @Pattern(regexp = "breakdown|delay|safety|route|other",
                message = "La categoría de alerta no está permitida")
        String categoria,
        @NotBlank(message = "La prioridad es obligatoria")
        @Pattern(regexp = "low|medium|high|critical",
                message = "La prioridad de alerta no está permitida")
        String severidad,
        @NotBlank(message = "El título es obligatorio") @Size(max = 150) String titulo,
        @NotBlank(message = "La descripción es obligatoria") String descripcion,
        @Size(max = 200) String ubicacion,
        @NotNull(message = "La fecha de inicio de vigencia es obligatoria")
        OffsetDateTime vigenteDesde,
        OffsetDateTime vigenteHasta,
        @NotNull(message = "El estado de publicación es obligatorio") Boolean activa) {
}
