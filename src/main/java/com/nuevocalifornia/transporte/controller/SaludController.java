package com.nuevocalifornia.transporte.controller;

import com.nuevocalifornia.transporte.dto.SaludResponse;
import com.nuevocalifornia.transporte.service.SaludService;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Profile("dev")
@RestController
@RequestMapping("/api/v1/salud")
public class SaludController {

    private final SaludService saludService;

    public SaludController(SaludService saludService) {
        this.saludService = saludService;
    }

    @GetMapping
    public SaludResponse consultarSalud() {
        return saludService.consultarSalud();
    }
}
