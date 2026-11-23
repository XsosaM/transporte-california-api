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

    @Column(name = "numero_padron", nullable = false, length = 10)
    private String numeroPadron;

    @Column(nullable = false, length = 10)
    private String placa;

    @Column(name = "capacidad_pasajeros", nullable = false)
    private Integer capacidadPasajeros;

    @Column(name = "fecha_soat_vencimiento", nullable = false)
    private LocalDate fechaSoatVencimiento;

    @Column(name = "fecha_revision_tecnica_vencimiento", nullable = false)
    private LocalDate fechaRevisionTecnicaVencimiento;

    @Convert(converter = EstadoUnidadConverter.class)
    @Column(nullable = false, length = 20)
    private EstadoUnidad estado;

    public Integer getId() {
        return id;
    }

    public Empresa getEmpresa() {
        return empresa;
    }

    public void setEmpresa(Empresa empresa) {
        this.empresa = empresa;
    }

    public Linea getLinea() {
        return linea;
    }

    public void setLinea(Linea linea) {
        this.linea = linea;
    }

    public String getNumeroPadron() {
        return numeroPadron;
    }

    public void setNumeroPadron(String numeroPadron) {
        this.numeroPadron = numeroPadron;
    }

    public String getPlaca() {
        return placa;
    }

    public void setPlaca(String placa) {
        this.placa = placa;
    }

    public Integer getCapacidadPasajeros() {
        return capacidadPasajeros;
    }

    public void setCapacidadPasajeros(Integer capacidadPasajeros) {
        this.capacidadPasajeros = capacidadPasajeros;
    }

    public LocalDate getFechaSoatVencimiento() {
        return fechaSoatVencimiento;
    }

    public void setFechaSoatVencimiento(LocalDate fechaSoatVencimiento) {
        this.fechaSoatVencimiento = fechaSoatVencimiento;
    }

    public LocalDate getFechaRevisionTecnicaVencimiento() {
        return fechaRevisionTecnicaVencimiento;
    }

    public void setFechaRevisionTecnicaVencimiento(LocalDate fechaRevisionTecnicaVencimiento) {
        this.fechaRevisionTecnicaVencimiento = fechaRevisionTecnicaVencimiento;
    }

    public EstadoUnidad getEstado() {
        return estado;
    }

    public void setEstado(EstadoUnidad estado) {
        this.estado = estado;
    }
}
