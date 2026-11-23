package com.nuevocalifornia.transporte.dto;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RegistroPasajeroRequest(
        @NotBlank(message = "El teléfono o correo es obligatorio")
        @Size(max = 254, message = "El teléfono o correo excede el límite permitido")
        String telefonoOCorreo,
        @NotBlank(message = "La contraseña es obligatoria")
        @Size(min = 8, max = 72, message = "La contraseña debe tener entre 8 y 72 caracteres")
        String password,
        @AssertTrue(message = "Debes aceptar los términos y la política de privacidad")
        boolean aceptaTerminos,
        @NotBlank(message = "La versión de términos es obligatoria")
        @Size(max = 30, message = "La versión de términos no debe exceder 30 caracteres")
        String versionTerminos) {
}
