package ru.mirea.autoservice.service;

import org.springframework.stereotype.Component;
import ru.mirea.autoservice.domain.RepairOrder;
import ru.mirea.autoservice.dto.OrderDtos.OrderResponse;

import java.util.Set;


@Component
public class RepairOrderMapper {
    public OrderResponse toResponse(RepairOrder order) {
        return new OrderResponse(
                order.getId(),
                order.getExternalId(),
                order.getDescription(),
                order.getClientName(),
                order.getClientPhone(),
                order.getCar() == null ? null : order.getCar().getId(),
                order.getCar() == null ? null : order.getCar().getPlate(),
                order.getCar() == null ? null : order.getCar().getModel(),
                order.getMechanicName(),
                order.getStatus(),
                order.getCost(),
                order.isUrgent(),
                order.getPriority(),
                order.isArchived(),
                order.getArchivedAt(),
                Set.copyOf(order.getTags()),
                order.getCreatedAt(),
                order.getUpdatedAt(),
                order.getVersion());
    }
}
