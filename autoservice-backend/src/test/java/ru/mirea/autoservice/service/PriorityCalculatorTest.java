package ru.mirea.autoservice.service;

import org.junit.jupiter.api.Test;
import ru.mirea.autoservice.domain.OrderStatus;
import ru.mirea.autoservice.domain.PriorityLevel;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;


class PriorityCalculatorTest {
    private final PriorityCalculator calculator = new PriorityCalculator();

    @Test
    void urgentAndExpensiveNewOrderIsCritical() {
        assertThat(calculator.calculate(OrderStatus.NEW, new BigDecimal("60000"), true))
                .isEqualTo(PriorityLevel.CRITICAL);
    }

    @Test
    void cheapOrderInProgressIsLow() {
        assertThat(calculator.calculate(OrderStatus.IN_PROGRESS, new BigDecimal("5000"), false))
                .isEqualTo(PriorityLevel.LOW);
    }

    @Test
    void completedOrderHasNoPriority() {
        assertThat(calculator.calculate(OrderStatus.DONE, new BigDecimal("100000"), true))
                .isEqualTo(PriorityLevel.NOT_APPLICABLE);
    }
}
