package com.nuevocalifornia.transporte.repository;

import com.nuevocalifornia.transporte.model.UsuarioPasajero;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UsuarioPasajeroRepository extends JpaRepository<UsuarioPasajero, Integer> {

    Optional<UsuarioPasajero> findByTelefono(String telefono);

    Optional<UsuarioPasajero> findByCorreo(String correo);

    boolean existsByTelefono(String telefono);

    boolean existsByCorreo(String correo);
}
