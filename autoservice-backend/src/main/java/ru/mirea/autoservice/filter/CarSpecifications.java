package ru.mirea.autoservice.filter;

import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;
import ru.mirea.autoservice.domain.Car;

import java.util.ArrayList;
import java.util.List;


public final class CarSpecifications {
    private CarSpecifications() {
    }

    public static Specification<Car> from(CarFilter filter) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            query.distinct(true);
            if (filter.q() != null && !filter.q().isBlank()) {
                String like = SearchMask.pattern(filter.q());
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("plate")), like, '\\'),
                        cb.like(cb.lower(root.get("model")), like, '\\')));
            }
            if (filter.active() != null) predicates.add(cb.equal(root.get("active"), filter.active()));
            if (filter.yearFrom() != null) predicates.add(cb.greaterThanOrEqualTo(root.get("year"), filter.yearFrom()));
            if (filter.yearTo() != null) predicates.add(cb.lessThanOrEqualTo(root.get("year"), filter.yearTo()));
            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }
}
