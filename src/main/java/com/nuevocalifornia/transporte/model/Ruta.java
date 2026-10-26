package com.nuevocalifornia.transporte.model;

import com.nuevocalifornia.transporte.model.converter.SentidoConverter;
import com.nuevocalifornia.transporte.model.enums.Sentido;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import jakarta.persistence.FetchType;
import org.locationtech.jts.geom.LineString;

@Entity
@Table(name = "rutas")
public class Ruta {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "linea_id", nullable = false)
    private Linea linea;

    @Convert(converter = SentidoConverter.class)
    @Column(nullable = false)
    private Sentido sentido;

    @Column(name = "geom_trazado", nullable = false, columnDefinition = "geometry(LineString,4326)")
    private LineString geomTrazado;

    @Column(name = "tarifa_regular", nullable = false, precision = 5, scale = 2)
    private BigDecimal tarifaRegular;

    @Column(nullable = false)
    private Boolean activa;
}
