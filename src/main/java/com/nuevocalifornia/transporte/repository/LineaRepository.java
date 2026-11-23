package com.nuevocalifornia.transporte.repository;

import com.nuevocalifornia.transporte.model.Linea;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LineaRepository extends JpaRepository<Linea, Integer> {

    Optional<Linea> findByIdAndEmpresa_Id(Integer id, Integer empresaId);
}
