package ru.mirea.autoservice.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.mirea.autoservice.config.AppProperties;
import ru.mirea.autoservice.domain.Car;
import ru.mirea.autoservice.domain.OrderStatus;
import ru.mirea.autoservice.domain.PriorityLevel;
import ru.mirea.autoservice.domain.RepairOrder;
import ru.mirea.autoservice.domain.UserAccount;
import ru.mirea.autoservice.dto.OrderDtos.BulkAction;
import ru.mirea.autoservice.dto.OrderDtos.BulkFailure;
import ru.mirea.autoservice.dto.OrderDtos.BulkRequest;
import ru.mirea.autoservice.dto.OrderDtos.BulkResult;
import ru.mirea.autoservice.dto.OrderDtos.OrderRequest;
import ru.mirea.autoservice.dto.OrderDtos.OrderResponse;
import ru.mirea.autoservice.error.BadRequestException;
import ru.mirea.autoservice.error.ConflictException;
import ru.mirea.autoservice.error.NotFoundException;
import ru.mirea.autoservice.filter.OrderFilter;
import ru.mirea.autoservice.filter.OrderSearch;
import ru.mirea.autoservice.filter.OrderSpecifications;
import ru.mirea.autoservice.filter.SmartFilterParser;
import ru.mirea.autoservice.repository.CarRepository;
import ru.mirea.autoservice.repository.OrderNoteRepository;
import ru.mirea.autoservice.repository.RepairOrderRepository;
import ru.mirea.autoservice.security.CurrentUserService;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;


@Service
public class RepairOrderService {
    private final RepairOrderRepository orders;
    private final OrderNoteRepository notes;
    private final CarRepository cars;
    private final CurrentUserService currentUser;
    private final SmartFilterParser parser;
    private final RepairOrderMapper mapper;
    private final PriorityCalculator priorityCalculator;
    private final AuditService audit;
    private final AppProperties properties;

    public RepairOrderService(RepairOrderRepository orders, OrderNoteRepository notes,
                              CarRepository cars, CurrentUserService currentUser,
                              SmartFilterParser parser, RepairOrderMapper mapper,
                              PriorityCalculator priorityCalculator, AuditService audit,
                              AppProperties properties) {
        this.orders = orders;
        this.notes = notes;
        this.cars = cars;
        this.currentUser = currentUser;
        this.parser = parser;
        this.mapper = mapper;
        this.priorityCalculator = priorityCalculator;
        this.audit = audit;
        this.properties = properties;
    }

    
    @Transactional(readOnly = true)
    public Page<OrderResponse> search(String query, Pageable pageable) {
        return search(query, new OrderSearch(null, null, null, null, null, null, null, null, null, null, null, null, null), pageable);
    }

    






    @Transactional(readOnly = true)
    public Page<OrderResponse> search(String query, OrderSearch search, Pageable pageable) {
        if (search.minCost() != null && search.maxCost() != null
                && search.minCost().compareTo(search.maxCost()) > 0) {
            throw new BadRequestException("minCost не может быть больше maxCost");
        }
        OrderFilter parsed = parser.parse(query);
        OrderFilter effective = new OrderFilter(
                parsed.freeText(),
                parsed.car(),
                search.status() != null ? search.status() : parsed.status(),
                search.urgent() != null ? search.urgent() : parsed.urgent(),
                search.priority() != null ? search.priority() : parsed.priority(),
                search.tag() != null && !search.tag().isBlank() ? search.tag() : parsed.tag(),
                search.archived() != null ? search.archived() : parsed.archived(),
                parsed.costs());
        Specification<RepairOrder> specification = OrderSpecifications.from(effective)
                .and(OrderSpecifications.from(search));
        return orders.findAll(specification, pageable).map(mapper::toResponse);
    }

    
    @Transactional(readOnly = true)
    public OrderResponse get(UUID id) {
        return mapper.toResponse(require(id));
    }

    
    @Transactional
    public OrderResponse create(OrderRequest request) {
        UserAccount actor = currentUser.requireEntity();
        validateExternalId(request.externalId(), null);
        RepairOrder order = new RepairOrder(UUID.randomUUID(), normalizeRequired(request.description()),
                normalizeRequired(request.clientName()), actor);
        apply(order, request, actor);
        orders.saveAndFlush(order);
        audit.record("ORDER_CREATED", "REPAIR_ORDER", order.getId(),
                "Создан заказ-наряд " + displayName(order), Map.of());
        return mapper.toResponse(order);
    }

    
    @Transactional
    public OrderResponse update(UUID id, OrderRequest request) {
        RepairOrder order = require(id);
        verifyVersion(request.version(), order.getVersion());
        validateExternalId(request.externalId(), id);
        UserAccount actor = currentUser.requireEntity();
        apply(order, request, actor);
        orders.saveAndFlush(order);
        audit.record("ORDER_UPDATED", "REPAIR_ORDER", id,
                "Изменён заказ-наряд " + displayName(order), Map.of("version", order.getVersion()));
        return mapper.toResponse(order);
    }

    
    @Transactional
    public OrderResponse archive(UUID id) {
        RepairOrder order = require(id);
        archiveInternal(order, currentUser.requireEntity());
        orders.saveAndFlush(order);
        audit.record("ORDER_ARCHIVED", "REPAIR_ORDER", id,
                "Заказ-наряд перемещён в архив", Map.of());
        return mapper.toResponse(order);
    }

    
    @Transactional
    public OrderResponse restore(UUID id) {
        RepairOrder order = require(id);
        order.setArchived(false);
        order.setArchivedAt(null);
        order.setArchivedBy(null);
        order.setUpdatedBy(currentUser.requireEntity());
        orders.saveAndFlush(order);
        audit.record("ORDER_RESTORED", "REPAIR_ORDER", id,
                "Заказ-наряд восстановлен из архива", Map.of());
        return mapper.toResponse(order);
    }

    
    @Transactional
    public void permanentDelete(UUID id, String confirmation) {
        if (!properties.permanentDeleteEnabled()) {
            throw new BadRequestException("Безвозвратное удаление отключено конфигурацией сервера");
        }
        if (!"PERMANENTLY_DELETE".equals(confirmation)) {
            throw new BadRequestException("Для удаления требуется заголовок X-Confirm-Delete: PERMANENTLY_DELETE");
        }
        RepairOrder order = require(id);
        String name = displayName(order);
        orders.delete(order);
        audit.record("ORDER_PERMANENTLY_DELETED", "REPAIR_ORDER", id,
                "Безвозвратно удалён заказ-наряд " + name, Map.of());
    }

    
    @Transactional
    public BulkResult bulk(BulkRequest request) {
        validateBulkRequest(request);
        UserAccount actor = currentUser.requireEntity();
        int succeeded = 0;
        var failures = new ArrayList<BulkFailure>();
        for (UUID id : request.ids()) {
            RepairOrder order = orders.findById(id).orElse(null);
            if (order == null) {
                failures.add(new BulkFailure(id, "Заказ-наряд не найден"));
                continue;
            }
            try {
                applyBulk(order, request, actor);
                succeeded++;
            } catch (RuntimeException ex) {
                failures.add(new BulkFailure(id, ex.getMessage()));
            }
        }
        audit.record("ORDER_BULK_" + request.action().name(), "REPAIR_ORDER", null,
                "Выполнена массовая операция", Map.of("requested", request.ids().size(), "succeeded", succeeded));
        return new BulkResult(request.ids().size(), succeeded, failures);
    }

    
    RepairOrder upsertFromImport(RepairOrder existing, OrderRequest request, UserAccount actor) {
        if (existing == null) {
            RepairOrder created = new RepairOrder(UUID.randomUUID(), normalizeRequired(request.description()),
                    normalizeRequired(request.clientName()), actor);
            apply(created, request, actor);
            return orders.saveAndFlush(created);
        }
        apply(existing, request, actor);
        return orders.saveAndFlush(existing);
    }

    private void apply(RepairOrder order, OrderRequest request, UserAccount actor) {
        order.setExternalId(normalizeNullable(request.externalId()));
        order.setDescription(normalizeRequired(request.description()));
        order.setClientName(normalizeRequired(request.clientName()));
        order.setClientPhone(normalizeNullable(request.clientPhone()));
        order.setCar(resolveCar(request.carId()));
        order.setMechanicName(normalizeRequired(request.mechanicName()));
        order.setStatus(request.status());
        order.setCost(request.cost() == null ? BigDecimal.ZERO : request.cost());
        order.setUrgent(request.urgent());
        order.setTags(normalizeTags(request.tags()));
        order.setPriority(priorityCalculator.calculate(order.getStatus(), order.getCost(), order.isUrgent()));
        order.setUpdatedBy(actor);
    }

    private void applyBulk(RepairOrder order, BulkRequest request, UserAccount actor) {
        switch (request.action()) {
            case ARCHIVE -> archiveInternal(order, actor);
            case RESTORE -> {
                order.setArchived(false);
                order.setArchivedAt(null);
                order.setArchivedBy(null);
                order.setUpdatedBy(actor);
            }
            case SET_STATUS -> {
                order.setStatus(request.status());
                order.setPriority(priorityCalculator.calculate(order.getStatus(), order.getCost(), order.isUrgent()));
                order.setUpdatedBy(actor);
            }
            case ADD_TAG -> {
                Set<String> tags = new LinkedHashSet<>(order.getTags());
                tags.add(normalizeTag(request.tag()));
                order.setTags(tags);
                order.setUpdatedBy(actor);
            }
            case REMOVE_TAG -> {
                Set<String> tags = new LinkedHashSet<>(order.getTags());
                tags.remove(normalizeTag(request.tag()));
                order.setTags(tags);
                order.setUpdatedBy(actor);
            }
        }
    }

    private static void validateBulkRequest(BulkRequest request) {
        if (request.action() == BulkAction.SET_STATUS && request.status() == null) {
            throw new BadRequestException("Для SET_STATUS требуется status");
        }
        if ((request.action() == BulkAction.ADD_TAG || request.action() == BulkAction.REMOVE_TAG)
                && (request.tag() == null || request.tag().isBlank())) {
            throw new BadRequestException("Для операции с тегом требуется tag");
        }
    }

    private static void archiveInternal(RepairOrder order, UserAccount actor) {
        order.setArchived(true);
        order.setArchivedAt(Instant.now());
        order.setArchivedBy(actor);
        order.setUpdatedBy(actor);
    }

    private RepairOrder require(UUID id) {
        return orders.findById(id).orElseThrow(() -> new NotFoundException("Заказ-наряд не найден"));
    }

    private Car resolveCar(UUID id) {
        if (id == null) return null;
        Car car = cars.findById(id).orElseThrow(() -> new BadRequestException("Автомобиль не найден"));
        if (!car.isActive()) throw new BadRequestException("Нельзя назначить неактивный автомобиль");
        return car;
    }

    private void validateExternalId(String externalId, UUID currentId) {
        String normalized = normalizeNullable(externalId);
        if (normalized == null) return;
        boolean exists = currentId == null
                ? orders.existsByExternalIdIgnoreCase(normalized)
                : orders.existsByExternalIdIgnoreCaseAndIdNot(normalized, currentId);
        if (exists) throw new ConflictException("Номер заказ-наряда уже используется");
    }

    private static void verifyVersion(Long requested, long actual) {
        if (requested == null) throw new BadRequestException("Для изменения требуется поле version");
        if (requested != actual) throw new ConflictException("Заказ-наряд уже изменён. Обновите данные и повторите операцию");
    }

    private static Set<String> normalizeTags(Set<String> tags) {
        if (tags == null) return Set.of();
        LinkedHashSet<String> result = new LinkedHashSet<>();
        for (String tag : tags) result.add(normalizeTag(tag));
        if (result.size() > 20) throw new BadRequestException("Допустимо не более 20 тегов");
        return result;
    }

    private static String normalizeTag(String value) {
        String normalized = normalizeRequired(value).toLowerCase(Locale.ROOT);
        if (normalized.length() > 50) throw new BadRequestException("Тег длиннее 50 символов");
        return normalized;
    }

    private static String normalizeRequired(String value) {
        if (value == null || value.trim().isEmpty()) throw new BadRequestException("Обязательное текстовое поле не заполнено");
        return value.trim().replaceAll("\\s+", " ");
    }

    private static String normalizeNullable(String value) {
        return value == null || value.trim().isEmpty() ? null : value.trim().replaceAll("\\s+", " ");
    }

    private static String displayName(RepairOrder order) {
        return (order.getExternalId() == null ? "" : order.getExternalId() + " ")
                + order.getClientName();
    }
}
