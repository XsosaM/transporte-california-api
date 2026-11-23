package com.nuevocalifornia.transporte.repository;

import com.nuevocalifornia.transporte.model.Unidad;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UnidadRepository extends JpaRepository<Unidad, Integer> {

    List<Unidad> findAllByEmpresa_IdOrderById(Integer empresaId);

    Optional<Unidad> findByIdAndEmpresa_Id(Integer id, Integer empresaId);
}
