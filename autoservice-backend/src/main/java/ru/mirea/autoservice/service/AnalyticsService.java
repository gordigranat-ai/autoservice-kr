package ru.mirea.autoservice.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.mirea.autoservice.dto.AnalyticsDtos.AnalyticsResponse;
import ru.mirea.autoservice.dto.AnalyticsDtos.NamedCount;
import ru.mirea.autoservice.repository.RepairOrderRepository;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;


@Service
public class AnalyticsService {
    private final RepairOrderRepository orders;

    public AnalyticsService(RepairOrderRepository orders) {
        this.orders = orders;
    }

    @Transactional(readOnly = true)
    public AnalyticsResponse summary() {
        long total = orders.count();
        long active = orders.countByArchivedFalse();
        long archived = orders.countByArchivedTrue();
        long urgent = orders.countByArchivedFalseAndUrgentTrue();
        BigDecimal average = orders.averageCostForActive();
        if (average != null) average = average.setScale(2, RoundingMode.HALF_UP);
        return new AnalyticsResponse(total, active, archived, urgent, average,
                map(orders.countActiveByCar()), map(orders.countActiveByStatus()), map(orders.countActiveByPriority()));
    }

    private static List<NamedCount> map(List<Object[]> rows) {
        return rows.stream().map(row -> new NamedCount(String.valueOf(row[0]), ((Number) row[1]).longValue())).toList();
    }
}
