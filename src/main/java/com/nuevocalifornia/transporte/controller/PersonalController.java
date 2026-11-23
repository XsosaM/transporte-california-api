package com.nuevocalifornia.transporte.controller;

import com.nuevocalifornia.transporte.dto.PersonalRequest;
import com.nuevocalifornia.transporte.dto.PersonalResponse;
import com.nuevocalifornia.transporte.service.PersonalService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;

import java.net.URI;
import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

@Validated
@RestController
@RequestMapping("/api/v1/admin/personal")
@SecurityRequirement(name = "BearerAuth")
public class PersonalController {

    private final PersonalService personalService;

    public PersonalController(PersonalService personalService) {
        this.personalService = personalService;
    }

    @GetMapping
    public List<PersonalResponse> listar(Authentication authentication) {
        return personalService.listar(authentication.getName());
    }

    @GetMapping("/{id}")
    public PersonalResponse obtener(@PathVariable @Positive Integer id, Authentication authentication) {
        return personalService.obtener(id, authentication.getName());
    }

    @PostMapping
    public ResponseEntity<PersonalResponse> crear(
            @Valid @RequestBody PersonalRequest request, Authentication authentication) {
        PersonalResponse creado = personalService.crear(request, authentication.getName());
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(creado.id())
                .toUri();
        return ResponseEntity.created(location).body(creado);
    }

    @PutMapping("/{id}")
    public PersonalResponse actualizar(
            @PathVariable @Positive Integer id,
            @Valid @RequestBody PersonalRequest request,
            Authentication authentication) {
        return personalService.actualizar(id, request, authentication.getName());
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> darDeBaja(
            @PathVariable @Positive Integer id, Authentication authentication) {
        personalService.darDeBaja(id, authentication.getName());
        return ResponseEntity.noContent().build();
    }
}
