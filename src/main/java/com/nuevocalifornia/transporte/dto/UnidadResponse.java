package com.nuevocalifornia.transporte.dto;

import java.time.LocalDate;

public record UnidadResponse(
        Integer id,
        Integer empresaId,
        Integer lineaId,
        String numeroPadron,
        String placa,
        Integer capacidadPasajeros,
        LocalDate fechaSoatVencimiento,
        LocalDate fechaRevisionTecnicaVencimiento,
        String estado) {
}
