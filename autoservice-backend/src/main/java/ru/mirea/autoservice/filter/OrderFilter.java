package ru.mirea.autoservice.filter;

import ru.mirea.autoservice.domain.OrderStatus;
import ru.mirea.autoservice.domain.PriorityLevel;

import java.math.BigDecimal;
import java.util.List;


public record OrderFilter(
        String freeText,
        String car,
        OrderStatus status,
        Boolean urgent,
        PriorityLevel priority,
        String tag,
        Boolean archived,
        List<CostConstraint> costs) {

    public enum Operator { LT, LTE, EQ, GTE, GT }

    public record CostConstraint(Operator operator, BigDecimal value) { }
}
