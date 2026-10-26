package com.nuevocalifornia.transporte.model;

import com.nuevocalifornia.transporte.model.converter.EstadoTurnoConverter;
import com.nuevocalifornia.transporte.model.enums.EstadoTurno;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.LocalDate;
import java.time.LocalTime;
import jakarta.persistence.FetchType;

@Entity
@Table(name = "programacion_turnos")
public class ProgramacionTurno {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "ruta_id", nullable = false)
    private Ruta ruta;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "unidad_id", nullable = false)
    private Unidad unidad;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "personal_id", nullable = false)
    private Personal personal;

    @Column(nullable = false)
    private LocalDate fecha;

    @Column(name = "hora_salida_programada", nullable = false)
    private LocalTime horaSalidaProgramada;

    @Column(name = "hora_llegada_estimada", nullable = false)
    private LocalTime horaLlegadaEstimada;

    @Column(name = "hora_salida_real")
    private LocalTime horaSalidaReal;

    @Column(name = "hora_llegada_real")
    private LocalTime horaLlegadaReal;

    @Convert(converter = EstadoTurnoConverter.class)
    @Column(nullable = false)
    private EstadoTurno estado;
}
