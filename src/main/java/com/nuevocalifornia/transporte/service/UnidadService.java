package com.nuevocalifornia.transporte.service;

import com.nuevocalifornia.transporte.dto.UnidadRequest;
import com.nuevocalifornia.transporte.dto.UnidadResponse;
import com.nuevocalifornia.transporte.model.Linea;
import com.nuevocalifornia.transporte.model.Unidad;
import com.nuevocalifornia.transporte.model.UsuarioAdmin;
import com.nuevocalifornia.transporte.model.enums.DatabaseEnum;
import com.nuevocalifornia.transporte.model.enums.EstadoUnidad;
import com.nuevocalifornia.transporte.repository.LineaRepository;
import com.nuevocalifornia.transporte.repository.UnidadRepository;
import com.nuevocalifornia.transporte.repository.UsuarioAdminRepository;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UnidadService {

    private static final ZoneId LIMA = ZoneId.of("America/Lima");
    private final UnidadRepository unidadRepository;
    private final LineaRepository lineaRepository;
    private final UsuarioAdminRepository usuarioAdminRepository;

    public UnidadService(
            UnidadRepository unidadRepository,
            LineaRepository lineaRepository,
            UsuarioAdminRepository usuarioAdminRepository) {
        this.unidadRepository = unidadRepository;
        this.lineaRepository = lineaRepository;
        this.usuarioAdminRepository = usuarioAdminRepository;
    }

    @Transactional(readOnly = true)
    public List<UnidadResponse> listar(String username) {
        Integer empresaId = empresaId(username);
        return unidadRepository.findAllByEmpresa_IdOrderById(empresaId).stream()
                .map(UnidadService::respuesta)
                .toList();
    }

    @Transactional(readOnly = true)
    public UnidadResponse obtener(Integer id, String username) {
        return respuesta(buscar(id, empresaId(username)));
    }

    @Transactional
    public UnidadResponse crear(UnidadRequest request, String username) {
        Integer empresaId = empresaId(username);
        Unidad unidad = new Unidad();
        unidad.setEmpresa(usuario(username).getEmpresa());
        aplicar(unidad, request, empresaId);
        return respuesta(unidadRepository.save(unidad));
    }

    @Transactional
    public UnidadResponse actualizar(Integer id, UnidadRequest request, String username) {
        Integer empresaId = empresaId(username);
        Unidad unidad = buscar(id, empresaId);
        aplicar(unidad, request, empresaId);
        return respuesta(unidad);
    }

    @Transactional
    public void darDeBaja(Integer id, String username) {
        Unidad unidad = buscar(id, empresaId(username));
        unidad.setEstado(EstadoUnidad.DE_BAJA);
    }

    private void aplicar(Unidad unidad, UnidadRequest request, Integer empresaId) {
        Linea linea = lineaRepository.findByIdAndEmpresa_Id(request.lineaId(), empresaId)
                .orElseThrow(() -> new RecursoNoEncontradoException(
                        "No se encontró la línea " + request.lineaId() + " para la empresa del usuario"));
        EstadoUnidad estado = request.estado() == null
                ? (unidad.getEstado() == null ? EstadoUnidad.ACTIVO : unidad.getEstado())
                : buscarValor(EstadoUnidad.values(), request.estado());
        LocalDate hoy = LocalDate.now(LIMA);
        if (estado == EstadoUnidad.ACTIVO
                && (request.fechaSoatVencimiento().isBefore(hoy)
                || request.fechaRevisionTecnicaVencimiento().isBefore(hoy))) {
            throw new IllegalArgumentException(
                    "Una unidad con SOAT o revisión técnica vencidos no puede estar Activo");
        }

        unidad.setLinea(linea);
        unidad.setNumeroPadron(request.numeroPadron().trim());
        unidad.setPlaca(request.placa().trim());
        unidad.setCapacidadPasajeros(request.capacidadPasajeros());
        unidad.setFechaSoatVencimiento(request.fechaSoatVencimiento());
        unidad.setFechaRevisionTecnicaVencimiento(request.fechaRevisionTecnicaVencimiento());
        unidad.setEstado(estado);
    }

    private Unidad buscar(Integer id, Integer empresaId) {
        return unidadRepository.findByIdAndEmpresa_Id(id, empresaId)
                .orElseThrow(() -> new RecursoNoEncontradoException(
                        "No se encontró la unidad " + id + " para la empresa del usuario"));
    }

    private Integer empresaId(String username) {
        return usuario(username).getEmpresa().getId();
    }

    private UsuarioAdmin usuario(String username) {
        return usuarioAdminRepository.findByUsername(username)
                .orElseThrow(() -> new RecursoNoEncontradoException("No se encontró el usuario autenticado"));
    }

    private static UnidadResponse respuesta(Unidad unidad) {
        return new UnidadResponse(
                unidad.getId(),
                unidad.getEmpresa().getId(),
                unidad.getLinea() .getId(),
                unidad.getNumeroPadron(),
                unidad.getPlaca(),
                unidad.getCapacidadPasajeros(),
                unidad.getFechaSoatVencimiento(),
                unidad.getFechaRevisionTecnicaVencimiento(),
                unidad.getEstado().databaseValue());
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
