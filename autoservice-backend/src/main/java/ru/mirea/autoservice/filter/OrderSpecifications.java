package ru.mirea.autoservice.filter;

import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;
import ru.mirea.autoservice.domain.Car;
import ru.mirea.autoservice.domain.RepairOrder;

import java.util.ArrayList;
import java.util.List;


public final class OrderSpecifications {
    private OrderSpecifications() { }

    public static Specification<RepairOrder> from(OrderFilter filter) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            query.distinct(true);

            if (filter.archived() != null) predicates.add(cb.equal(root.get("archived"), filter.archived()));
            if (filter.status() != null) predicates.add(cb.equal(root.get("status"), filter.status()));
            if (filter.urgent() != null) predicates.add(cb.equal(root.get("urgent"), filter.urgent()));
            if (filter.priority() != null) predicates.add(cb.equal(root.get("priority"), filter.priority()));

            Join<RepairOrder, Car> carJoin = root.join("car", JoinType.LEFT);
            if (filter.car() != null) {
                String like = SearchMask.pattern(filter.car());
                predicates.add(cb.or(
                        cb.like(cb.lower(carJoin.get("plate")), like, '\\'),
                        cb.like(cb.lower(carJoin.get("model")), like, '\\')));
            }
            if (filter.tag() != null) {
                Join<RepairOrder, String> tagJoin = root.joinSet("tags", JoinType.LEFT);
                predicates.add(cb.equal(cb.lower(tagJoin), filter.tag().toLowerCase(java.util.Locale.ROOT)));
            }
            if (filter.freeText() != null && !filter.freeText().isBlank()) {
                String like = SearchMask.pattern(filter.freeText());
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("externalId")), like, '\\'),
                        cb.like(cb.lower(root.get("description")), like, '\\'),
                        cb.like(cb.lower(root.get("clientName")), like, '\\'),
                        cb.like(cb.lower(root.get("clientPhone")), like, '\\'),
                        cb.like(cb.lower(root.get("mechanicName")), like, '\\'),
                        cb.like(cb.lower(carJoin.get("plate")), like, '\\'),
                        cb.like(cb.lower(carJoin.get("model")), like, '\\')));
            }
            filter.costs().forEach(constraint -> predicates.add(switch (constraint.operator()) {
                case LT -> cb.lessThan(root.get("cost"), constraint.value());
                case LTE -> cb.lessThanOrEqualTo(root.get("cost"), constraint.value());
                case EQ -> cb.equal(root.get("cost"), constraint.value());
                case GTE -> cb.greaterThanOrEqualTo(root.get("cost"), constraint.value());
                case GT -> cb.greaterThan(root.get("cost"), constraint.value());
            }));
            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }

    
    public static Specification<RepairOrder> from(OrderSearch search) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            query.distinct(true);
            Join<RepairOrder, Car> carJoin = root.join("car", JoinType.LEFT);

            if (search.carId() != null) predicates.add(cb.equal(carJoin.get("id"), search.carId()));
            if (search.client() != null && !search.client().isBlank()) {
                predicates.add(cb.like(cb.lower(root.get("clientName")), SearchMask.pattern(search.client()), '\\'));
            }
            if (search.mechanic() != null && !search.mechanic().isBlank()) {
                predicates.add(cb.like(cb.lower(root.get("mechanicName")), SearchMask.pattern(search.mechanic()), '\\'));
            }
            if (search.minCost() != null) predicates.add(cb.greaterThanOrEqualTo(root.get("cost"), search.minCost()));
            if (search.maxCost() != null) predicates.add(cb.lessThanOrEqualTo(root.get("cost"), search.maxCost()));
            if (search.createdFrom() != null) predicates.add(cb.greaterThanOrEqualTo(root.get("createdAt"), search.createdFrom()));
            if (search.createdTo() != null) predicates.add(cb.lessThanOrEqualTo(root.get("createdAt"), search.createdTo()));
            if (search.tag() != null && !search.tag().isBlank()) {
                Join<RepairOrder, String> tagJoin = root.joinSet("tags", JoinType.LEFT);
                predicates.add(cb.equal(cb.lower(tagJoin), search.tag().toLowerCase(java.util.Locale.ROOT)));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }
}
