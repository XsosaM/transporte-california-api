package com.nuevocalifornia.transporte.service;

import com.nuevocalifornia.transporte.dto.AlertaRutaRequest;
import com.nuevocalifornia.transporte.dto.AlertaRutaResponse;
import com.nuevocalifornia.transporte.repository.AlertaRutaRepository;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AlertaRutaService {

    private final AlertaRutaRepository repository;

    public AlertaRutaService(AlertaRutaRepository repository) {
        this.repository = repository;
    }

    @Transactional
    public AlertaRutaResponse publicar(int incidenciaDjangoId, AlertaRutaRequest request) {
        if (request.vigenteHasta() != null
                && request.vigenteHasta().isBefore(request.vigenteDesde())) {
            throw new IllegalArgumentException(
                    "La fecha de fin de vigencia no puede ser anterior a la fecha de inicio");
        }
        return repository.guardar(incidenciaDjangoId, request);
    }

    @Transactional(readOnly = true)
    public List<AlertaRutaResponse> listarVigentes(Integer rutaId) {
        return repository.listarVigentes(rutaId);
    }

    @Transactional
    public void retirar(int incidenciaDjangoId) {
        repository.retirar(incidenciaDjangoId);
    }
}
