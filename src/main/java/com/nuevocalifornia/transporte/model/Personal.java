package com.nuevocalifornia.transporte.model;

import com.nuevocalifornia.transporte.model.enums.EstadoPersonal;
import com.nuevocalifornia.transporte.model.enums.RolPersonal;
import com.nuevocalifornia.transporte.model.converter.EstadoPersonalConverter;
import com.nuevocalifornia.transporte.model.converter.RolPersonalConverter;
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
@Table(name = "personal")
public class Personal {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "empresa_id", nullable = false)
    private Empresa empresa;

    @Column(nullable = false)
    private String dni;

    @Column(nullable = false)
    private String nombres;

    @Column(nullable = false)
    private String apellidos;

    @Convert(converter = RolPersonalConverter.class)
    @Column(nullable = false)
    private RolPersonal rol;

    @Column(name = "numero_licencia")
    private String numeroLicencia;

    @Column(name = "licencia_categoria")
    private String licenciaCategoria;

    @Column(name = "licencia_vencimiento")
    private LocalDate licenciaVencimiento;

    private String telefono;

    @Convert(converter = EstadoPersonalConverter.class)
    @Column(nullable = false)
    private EstadoPersonal estado;
}
