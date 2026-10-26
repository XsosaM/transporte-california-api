package com.nuevocalifornia.transporte.model;

import com.nuevocalifornia.transporte.model.converter.TipoParaderoConverter;
import com.nuevocalifornia.transporte.model.enums.TipoParadero;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.FetchType;

@Entity
@Table(name = "ruta_paraderos")
public class RutaParadero {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "ruta_id", nullable = false)
    private Ruta ruta;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "paradero_id", nullable = false)
    private Paradero paradero;

    @Column(nullable = false)
    private Integer orden;

    @Convert(converter = TipoParaderoConverter.class)
    private TipoParadero tipo;
}
