package com.nuevocalifornia.transporte.service;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.nuevocalifornia.transporte.dto.PersonalRequest;
import com.nuevocalifornia.transporte.model.Empresa;
import com.nuevocalifornia.transporte.model.UsuarioAdmin;
import com.nuevocalifornia.transporte.repository.PersonalRepository;
import com.nuevocalifornia.transporte.repository.UsuarioAdminRepository;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Optional;

import org.junit.jupiter.api.Test;

class PersonalServiceTest {

    @Test
    void conductorConLicenciaVencidaDebeQuedarSuspendido() {
        PersonalRepository personalRepository = mock(PersonalRepository.class);
        UsuarioAdminRepository usuarioRepository = mock(UsuarioAdminRepository.class);
        PersonalService service = new PersonalService(personalRepository, usuarioRepository);
        UsuarioAdmin usuario = mock(UsuarioAdmin.class);
        Empresa empresa = mock(Empresa.class);
        when(usuarioRepository.findByUsername("admin")).thenReturn(Optional.of(usuario));
        when(usuario.getEmpresa()).thenReturn(empresa);

        PersonalRequest request = new PersonalRequest(
                "12345678",
                "Ana",
                "Pérez",
                "Conductor",
                "LIC-123",
                "A-II",
                LocalDate.now(ZoneId.of("America/Lima")).minusDays(1),
                null,
                "Activo");

        assertThrows(IllegalArgumentException.class, () -> service.crear(request, "admin"));
        verify(personalRepository, never()).save(org.mockito.ArgumentMatchers.any());
    }
}
