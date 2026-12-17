package ru.mirea.autoservice.service;

import org.springframework.stereotype.Component;
import ru.mirea.autoservice.domain.OrderStatus;
import ru.mirea.autoservice.domain.PriorityLevel;

import java.math.BigDecimal;







@Component
public class PriorityCalculator {

    public PriorityLevel calculate(OrderStatus status, BigDecimal cost, boolean urgent) {
        if (status == OrderStatus.DONE || status == OrderStatus.CANCELLED) {
            return PriorityLevel.NOT_APPLICABLE;
        }
        int score = 0;
        if (urgent) score += 2;
        BigDecimal amount = cost == null ? BigDecimal.ZERO : cost;
        if (amount.compareTo(new BigDecimal("50000")) >= 0) score += 2;
        else if (amount.compareTo(new BigDecimal("20000")) >= 0) score += 1;
        if (status == OrderStatus.NEW) score += 1;

        if (score >= 5) return PriorityLevel.CRITICAL;
        if (score >= 3) return PriorityLevel.HIGH;
        if (score >= 1) return PriorityLevel.MEDIUM;
        return PriorityLevel.LOW;
    }
}
