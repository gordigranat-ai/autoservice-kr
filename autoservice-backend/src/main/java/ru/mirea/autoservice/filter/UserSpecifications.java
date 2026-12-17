package ru.mirea.autoservice.filter;

import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;
import ru.mirea.autoservice.domain.Role;
import ru.mirea.autoservice.domain.UserAccount;

import java.util.ArrayList;
import java.util.List;


public final class UserSpecifications {
    private UserSpecifications() {
    }

    public static Specification<UserAccount> from(UserFilter filter) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            query.distinct(true);
            if (filter.q() != null && !filter.q().isBlank()) {
                String like = SearchMask.pattern(filter.q());
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("email")), like, '\\'),
                        cb.like(cb.lower(root.get("displayName")), like, '\\')));
            }
            if (filter.role() != null) {
                Join<UserAccount, Role> roleJoin = root.join("roles", JoinType.LEFT);
                predicates.add(cb.equal(roleJoin, filter.role()));
            }
            if (filter.enabled() != null) predicates.add(cb.equal(root.get("enabled"), filter.enabled()));
            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }
}
