package com.nuevocalifornia.transporte.model;

import com.nuevocalifornia.transporte.model.converter.EstadoUnidadConverter;
import com.nuevocalifornia.transporte.model.enums.EstadoUnidad;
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
import jakarta.persistence.FetchType;

@Entity
@Table(name = "unidades")
public class Unidad {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "empresa_id", nullable = false)
    private Empresa empresa;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "linea_id", nullable = false)
    private Linea linea;

    @Column(name = "numero_padron", nullable = false)
    private String numeroPadron;

    @Column(nullable = false)
    private String placa;

    @Column(name = "capacidad_pasajeros", nullable = false)
    private Integer capacidadPasajeros;

    @Column(name = "fecha_soat_vencimiento", nullable = false)
    private LocalDate fechaSoatVencimiento;

    @Column(name = "fecha_revision_tecnica_vencimiento", nullable = false)
    private LocalDate fechaRevisionTecnicaVencimiento;

    @Convert(converter = EstadoUnidadConverter.class)
    @Column(nullable = false)
    private EstadoUnidad estado;
}
