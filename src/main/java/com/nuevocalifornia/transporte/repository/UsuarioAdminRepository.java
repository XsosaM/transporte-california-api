package com.nuevocalifornia.transporte.repository;

import com.nuevocalifornia.transporte.model.UsuarioAdmin;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UsuarioAdminRepository extends JpaRepository<UsuarioAdmin, Integer> {

    Optional<UsuarioAdmin> findByUsername(String username);
}
