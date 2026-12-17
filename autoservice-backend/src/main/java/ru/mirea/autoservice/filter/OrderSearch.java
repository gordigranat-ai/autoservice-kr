package ru.mirea.autoservice.filter;

import ru.mirea.autoservice.domain.OrderStatus;
import ru.mirea.autoservice.domain.PriorityLevel;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;


public record OrderSearch(
        String q,
        OrderStatus status,
        PriorityLevel priority,
        Boolean urgent,
        Boolean archived,
        UUID carId,
        String client,
        String mechanic,
        BigDecimal minCost,
        BigDecimal maxCost,
        String tag,
        Instant createdFrom,
        Instant createdTo) {
}
