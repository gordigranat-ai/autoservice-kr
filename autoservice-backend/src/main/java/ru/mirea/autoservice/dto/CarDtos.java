package ru.mirea.autoservice.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.UUID;


public final class CarDtos {
    private CarDtos() {
    }

    public record CarRequest(
            @NotBlank @Size(max = 50) String plate,
            @NotBlank @Size(max = 200) String model,
            @Min(1950) @Max(2100) Integer year,
            Boolean active,
            Long version) {
    }

    public record CarResponse(
            UUID id,
            String plate,
            String model,
            Integer year,
            boolean active,
            Instant createdAt,
            Instant updatedAt,
            long version) {
    }
}
