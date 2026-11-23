package com.nuevocalifornia.transporte.service;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.nuevocalifornia.transporte.dto.UnidadRequest;
import com.nuevocalifornia.transporte.model.Empresa;
import com.nuevocalifornia.transporte.model.Linea;
import com.nuevocalifornia.transporte.model.UsuarioAdmin;
import com.nuevocalifornia.transporte.repository.LineaRepository;
import com.nuevocalifornia.transporte.repository.UnidadRepository;
import com.nuevocalifornia.transporte.repository.UsuarioAdminRepository;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Optional;

import org.junit.jupiter.api.Test;

class UnidadServiceTest {

    @Test
    void noPermiteUnidadActivaConDocumentosVencidos() {
        UnidadRepository unidadRepository = mock(UnidadRepository.class);
        LineaRepository lineaRepository = mock(LineaRepository.class);
        UsuarioAdminRepository usuarioRepository = mock(UsuarioAdminRepository.class);
        UnidadService service = new UnidadService(unidadRepository, lineaRepository, usuarioRepository);
        UsuarioAdmin usuario = mock(UsuarioAdmin.class);
        Empresa empresa = mock(Empresa.class);
        when(usuarioRepository.findByUsername("admin")).thenReturn(Optional.of(usuario));
        when(usuario.getEmpresa()).thenReturn(empresa);
        when(empresa.getId()).thenReturn(7);
        when(lineaRepository.findByIdAndEmpresa_Id(3, 7)).thenReturn(Optional.of(mock(Linea.class)));

        LocalDate vencido = LocalDate.now(ZoneId.of("America/Lima")).minusDays(1);
        UnidadRequest request = new UnidadRequest(
                3, "P-001", "ABC-123", 30, vencido, vencido, "Activo");

        assertThrows(IllegalArgumentException.class, () -> service.crear(request, "admin"));
        verify(unidadRepository, never()).save(org.mockito.ArgumentMatchers.any());
    }
}
