package ru.mirea.autoservice.controller;

import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import ru.mirea.autoservice.dto.CarDtos.CarRequest;
import ru.mirea.autoservice.dto.CarDtos.CarResponse;
import ru.mirea.autoservice.filter.CarFilter;
import ru.mirea.autoservice.service.CarService;

import java.util.List;
import java.util.UUID;


@RestController
@RequestMapping("/api/references")
@SecurityRequirement(name = "bearerAuth")
public class CarController {
    private final CarService cars;

    public CarController(CarService cars) { this.cars = cars; }

    @GetMapping
    @PreAuthorize("hasAnyRole('VIEWER','EDITOR','ADMIN')")
    public List<CarResponse> list(
            @RequestParam(defaultValue = "") String q,
            @RequestParam(defaultValue = "false") boolean activeOnly,
            @RequestParam(required = false) Boolean active,
            @RequestParam(required = false) Integer yearFrom,
            @RequestParam(required = false) Integer yearTo) {
        Boolean effectiveActive = active != null ? active : (activeOnly ? Boolean.TRUE : null);
        return cars.list(new CarFilter(q, effectiveActive, yearFrom, yearTo));
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<CarResponse> create(@Valid @RequestBody CarRequest request) {
        return ResponseEntity.status(201).body(cars.create(request));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public CarResponse update(@PathVariable UUID id, @Valid @RequestBody CarRequest request) {
        return cars.update(id, request);
    }

    @PatchMapping("/{id}/active")
    @PreAuthorize("hasRole('ADMIN')")
    public CarResponse setActive(@PathVariable UUID id, @RequestParam boolean active, @RequestParam long version) {
        return cars.setActive(id, active, version);
    }
}
