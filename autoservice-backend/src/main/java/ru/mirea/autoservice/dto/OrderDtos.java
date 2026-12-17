package ru.mirea.autoservice.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import ru.mirea.autoservice.domain.OrderStatus;
import ru.mirea.autoservice.domain.PriorityLevel;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;


public final class OrderDtos {
    private OrderDtos() {
    }

    public record OrderRequest(
            @Size(max = 100) String externalId,
            @NotBlank @Size(max = 1000) String description,
            @NotBlank @Size(max = 160) String clientName,
            @Pattern(regexp = "^$|^\\+7-\\d{3}-\\d{3}-\\d{2}-\\d{2}$", message = "некорректный телефон") String clientPhone,
            UUID carId,
            @NotBlank @Size(max = 160) String mechanicName,
            @NotNull OrderStatus status,
            @DecimalMin("0.00") @DecimalMax("10000000.00") BigDecimal cost,
            boolean urgent,
            @Size(max = 20) Set<@NotBlank @Size(max = 50) String> tags,
            Long version) {
    }

    public record OrderResponse(
            UUID id,
            String externalId,
            String description,
            String clientName,
            String clientPhone,
            UUID carId,
            String carPlate,
            String carModel,
            String mechanicName,
            OrderStatus status,
            BigDecimal cost,
            boolean urgent,
            PriorityLevel priority,
            boolean archived,
            Instant archivedAt,
            Set<String> tags,
            Instant createdAt,
            Instant updatedAt,
            long version) {
    }

    public enum BulkAction { ARCHIVE, RESTORE, SET_STATUS, ADD_TAG, REMOVE_TAG }

    public record BulkRequest(
            @NotNull @Size(min = 1, max = 500) Set<UUID> ids,
            @NotNull BulkAction action,
            OrderStatus status,
            @Size(max = 50) String tag) {
    }

    public record BulkResult(int requested, int succeeded, List<BulkFailure> failures) {
    }

    public record BulkFailure(UUID id, String message) {
    }
}
