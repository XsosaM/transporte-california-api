package com.nuevocalifornia.transporte.service;

import com.nuevocalifornia.transporte.dto.PersonalRequest;
import com.nuevocalifornia.transporte.dto.PersonalResponse;
import com.nuevocalifornia.transporte.model.Personal;
import com.nuevocalifornia.transporte.model.UsuarioAdmin;
import com.nuevocalifornia.transporte.model.enums.DatabaseEnum;
import com.nuevocalifornia.transporte.model.enums.EstadoPersonal;
import com.nuevocalifornia.transporte.model.enums.RolPersonal;
import com.nuevocalifornia.transporte.repository.PersonalRepository;
import com.nuevocalifornia.transporte.repository.UsuarioAdminRepository;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PersonalService {

    private static final ZoneId LIMA = ZoneId.of("America/Lima");
    private final PersonalRepository personalRepository;
    private final UsuarioAdminRepository usuarioAdminRepository;

    public PersonalService(PersonalRepository personalRepository, UsuarioAdminRepository usuarioAdminRepository) {
        this.personalRepository = personalRepository;
        this.usuarioAdminRepository = usuarioAdminRepository;
    }

    @Transactional(readOnly = true)
    public List<PersonalResponse> listar(String username) {
        Integer empresaId = empresaId(username);
        return personalRepository.findAllByEmpresa_IdOrderById(empresaId).stream()
                .map(PersonalService::respuesta)
                .toList();
    }

    @Transactional(readOnly = true)
    public PersonalResponse obtener(Integer id, String username) {
        return respuesta(buscar(id, empresaId(username)));
    }

    @Transactional
    public PersonalResponse crear(PersonalRequest request, String username) {
        Personal personal = new Personal();
        personal.setEmpresa(usuario(username).getEmpresa());
        aplicar(personal, request);
        return respuesta(personalRepository.save(personal));
    }

    @Transactional
    public PersonalResponse actualizar(Integer id, PersonalRequest request, String username) {
        Personal personal = buscar(id, empresaId(username));
        aplicar(personal, request);
        return respuesta(personal);
    }

    @Transactional
    public void darDeBaja(Integer id, String username) {
        Personal personal = buscar(id, empresaId(username));
        personal.setEstado(EstadoPersonal.BAJA);
    }

    private void aplicar(Personal personal, PersonalRequest request) {
        RolPersonal rol = request.rol() == null
                ? (personal.getRol() == null ? RolPersonal.CONDUCTOR : personal.getRol())
                : buscarValor(RolPersonal.values(), request.rol());
        EstadoPersonal estado = request.estado() == null
                ? (personal.getEstado() == null ? EstadoPersonal.ACTIVO : personal.getEstado())
                : buscarValor(EstadoPersonal.values(), request.estado());

        if (rol == RolPersonal.CONDUCTOR
                && (request.numeroLicencia() == null || request.numeroLicencia().isBlank()
                || request.licenciaCategoria() == null || request.licenciaCategoria().isBlank()
                || request.licenciaVencimiento() == null)) {
            throw new IllegalArgumentException(
                    "Los conductores deben registrar número, categoría y vencimiento de licencia");
        }
        if (rol == RolPersonal.CONDUCTOR
                && request.licenciaVencimiento().isBefore(LocalDate.now(LIMA))
                && estado != EstadoPersonal.SUSPENDIDO) {
            throw new IllegalArgumentException(
                    "Un conductor con licencia vencida debe quedar en estado Suspendido");
        }

        personal.setDni(request.dni().trim());
        personal.setNombres(request.nombres().trim());
        personal.setApellidos(request.apellidos().trim());
        personal.setRol(rol);
        personal.setNumeroLicencia(limpiar(request.numeroLicencia()));
        personal.setLicenciaCategoria(limpiar(request.licenciaCategoria()));
        personal.setLicenciaVencimiento(request.licenciaVencimiento());
        personal.setTelefono(limpiar(request.telefono()));
        personal.setEstado(estado);
    }

    private Personal buscar(Integer id, Integer empresaId) {
        return personalRepository.findByIdAndEmpresa_Id(id, empresaId)
                .orElseThrow(() -> new RecursoNoEncontradoException(
                        "No se encontró el registro de personal " + id + " para la empresa del usuario"));
    }

    private Integer empresaId(String username) {
        return usuario(username).getEmpresa().getId();
    }

    private UsuarioAdmin usuario(String username) {
        return usuarioAdminRepository.findByUsername(username)
                .orElseThrow(() -> new RecursoNoEncontradoException("No se encontró el usuario autenticado"));
    }

    private static PersonalResponse respuesta(Personal personal) {
        return new PersonalResponse(
                personal.getId(),
                personal.getEmpresa().getId(),
                personal.getDni(),
                personal.getNombres(),
                personal.getApellidos(),
                personal.getRol().databaseValue(),
                personal.getNumeroLicencia(),
                personal.getLicenciaCategoria(),
                personal.getLicenciaVencimiento(),
                personal.getTelefono(),
                personal.getEstado().databaseValue());
    }

    private static String limpiar(String valor) {
        return valor == null || valor.isBlank() ? null : valor.trim();
    }

    private static <E extends Enum<E> & DatabaseEnum> E buscarValor(E[] valores, String valor) {
        for (E elemento : valores) {
            if (elemento.databaseValue().equals(valor)) {
                return elemento;
            }
        }
        throw new IllegalArgumentException("Valor no permitido: " + valor);
    }
}
