package com.nuevocalifornia.transporte.repository;

import com.nuevocalifornia.transporte.model.Personal;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PersonalRepository extends JpaRepository<Personal, Integer> {

    List<Personal> findAllByEmpresa_IdOrderById(Integer empresaId);

    Optional<Personal> findByIdAndEmpresa_Id(Integer id, Integer empresaId);
}
