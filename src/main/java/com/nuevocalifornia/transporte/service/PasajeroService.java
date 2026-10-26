package com.nuevocalifornia.transporte.service;

import com.nuevocalifornia.transporte.dto.BuscarRutasRequest;
import com.nuevocalifornia.transporte.dto.CoordenadasRutaResponse;
import com.nuevocalifornia.transporte.dto.ParaderoCercanoResponse;
import com.nuevocalifornia.transporte.dto.ParaderoResponse;
import com.nuevocalifornia.transporte.dto.RutaResumenResponse;
import com.nuevocalifornia.transporte.dto.RutaSugeridaResponse;
import com.nuevocalifornia.transporte.repository.ConsultaPasajeroRepository;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

@Service
public class PasajeroService {

    private final ConsultaPasajeroRepository repository;
    private final int radioMaximo;
    private final int velocidadAPie;
    private final double velocidadBusKmH;

    public PasajeroService(
            ConsultaPasajeroRepository repository,
            @Value("${app.busqueda.radio-maximo-m}") int radioMaximo,
            @Value("${app.busqueda.velocidad-a-pie-m-por-min}") int velocidadAPie,
            @Value("${app.busqueda.velocidad-bus-km-h}") double velocidadBusKmH) {
        this.repository = repository;
        this.radioMaximo = radioMaximo;
        this.velocidadAPie = velocidadAPie;
        this.velocidadBusKmH = velocidadBusKmH;
    }

    public Page<RutaResumenResponse> listarRutas(Integer empresaId, Integer lineaId, Pageable pageable) {
        return repository.listarRutas(empresaId, lineaId, pageable);
    }

    public CoordenadasRutaResponse obtenerCoordenadas(Integer rutaId) {
        return repository.obtenerCoordenadas(rutaId)
                .orElseThrow(() -> new RecursoNoEncontradoException(
                        "No se encontró una ruta activa con el id " + rutaId));
    }

    public List<ParaderoResponse> listarParaderos(Integer rutaId) {
        return repository.listarParaderos(rutaId);
    }

    public List<ParaderoCercanoResponse> paraderosCercanos(double lat, double lng, int limite) {
        return repository.paraderosCercanos(lat, lng, limite);
    }

    public List<RutaSugeridaResponse> buscarRutas(BuscarRutasRequest request) {
        return repository.buscarRutas(request, radioMaximo, velocidadAPie, velocidadBusKmH);
    }
}
