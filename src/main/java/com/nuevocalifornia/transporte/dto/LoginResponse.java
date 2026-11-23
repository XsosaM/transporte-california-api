package com.nuevocalifornia.transporte.dto;

public record LoginResponse(
        String token,
        String tipoToken,
        long expiraEnSegundos,
        String username,
        String rol) {
}
