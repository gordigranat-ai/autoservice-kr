package ru.mirea.autoservice.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import ru.mirea.autoservice.domain.OrderStatus;
import ru.mirea.autoservice.domain.RepairOrder;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;


public interface RepairOrderRepository extends JpaRepository<RepairOrder, UUID>, JpaSpecificationExecutor<RepairOrder> {
    boolean existsByExternalIdIgnoreCase(String externalId);
    boolean existsByExternalIdIgnoreCaseAndIdNot(String externalId, UUID id);
    Optional<RepairOrder> findByExternalIdIgnoreCase(String externalId);
    long countByArchivedFalse();
    long countByArchivedTrue();
    long countByArchivedFalseAndUrgentTrue();
    long countByArchivedFalseAndStatus(OrderStatus status);

    @Query("select coalesce(avg(o.cost), 0) from RepairOrder o where o.archived = false")
    BigDecimal averageCostForActive();

    @Query("select coalesce(c.plate, 'Без автомобиля'), count(o) from RepairOrder o left join o.car c " +
           "where o.archived = false group by c.plate order by count(o) desc")
    List<Object[]> countActiveByCar();

    @Query("select o.status, count(o) from RepairOrder o where o.archived = false group by o.status order by count(o) desc")
    List<Object[]> countActiveByStatus();

    @Query("select o.priority, count(o) from RepairOrder o where o.archived = false group by o.priority order by count(o) desc")
    List<Object[]> countActiveByPriority();
}
