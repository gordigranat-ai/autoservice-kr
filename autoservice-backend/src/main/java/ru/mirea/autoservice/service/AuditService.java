package ru.mirea.autoservice.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import ru.mirea.autoservice.domain.AuditEvent;
import ru.mirea.autoservice.dto.AuditDtos.AuditResponse;
import ru.mirea.autoservice.filter.AuditFilter;
import ru.mirea.autoservice.filter.SearchMask;
import ru.mirea.autoservice.repository.AuditEventRepository;
import ru.mirea.autoservice.security.UserPrincipal;
import ru.mirea.autoservice.web.RequestMetadata;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;


@Service
public class AuditService {
    private final AuditEventRepository events;
    private final ObjectMapper objectMapper;
    private final RequestMetadata metadata;

    public AuditService(AuditEventRepository events, ObjectMapper objectMapper, RequestMetadata metadata) {
        this.events = events;
        this.objectMapper = objectMapper;
        this.metadata = metadata;
    }

    


    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void record(String eventType, String entityType, UUID entityId,
                       String summary, Map<String, ?> safeDetails) {
        UserPrincipal principal = currentPrincipal();
        String json = null;
        if (safeDetails != null && !safeDetails.isEmpty()) {
            try {
                json = objectMapper.writeValueAsString(safeDetails);
            } catch (JsonProcessingException ignored) {
                json = "{\"serialization\":\"failed\"}";
            }
        }
        events.save(new AuditEvent(UUID.randomUUID(),
                principal == null ? null : principal.id(),
                principal == null ? null : principal.email(),
                eventType, entityType, entityId, summary,
                metadata.correlationId(), metadata.ipAddress(), metadata.userAgent(), json));
    }

    
    @Transactional(readOnly = true)
    public Page<AuditResponse> search(String query, Pageable pageable) {
        return search(new AuditFilter(query, null, null, null, null, null), pageable);
    }

    @Transactional(readOnly = true)
    public Page<AuditResponse> search(AuditFilter filter, Pageable pageable) {
        Specification<AuditEvent> spec = (root, cq, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (filter.q() != null && !filter.q().isBlank()) {
                String like = SearchMask.pattern(filter.q());
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("actorEmail")), like, '\\'),
                        cb.like(cb.lower(root.get("eventType")), like, '\\'),
                        cb.like(cb.lower(root.get("entityType")), like, '\\'),
                        cb.like(cb.lower(root.get("summary")), like, '\\'),
                        cb.like(cb.lower(root.get("correlationId")), like, '\\')));
            }
            if (filter.eventType() != null && !filter.eventType().isBlank()) {
                predicates.add(cb.equal(cb.lower(root.get("eventType")),
                        filter.eventType().trim().toLowerCase(Locale.ROOT)));
            }
            if (filter.entityType() != null && !filter.entityType().isBlank()) {
                predicates.add(cb.equal(cb.lower(root.get("entityType")),
                        filter.entityType().trim().toLowerCase(Locale.ROOT)));
            }
            if (filter.actor() != null && !filter.actor().isBlank()) {
                predicates.add(cb.like(cb.lower(root.get("actorEmail")),
                        SearchMask.pattern(filter.actor()), '\\'));
            }
            if (filter.from() != null) predicates.add(cb.greaterThanOrEqualTo(root.get("occurredAt"), filter.from()));
            if (filter.to() != null) predicates.add(cb.lessThanOrEqualTo(root.get("occurredAt"), filter.to()));
            return cb.and(predicates.toArray(Predicate[]::new));
        };
        return events.findAll(spec, pageable).map(AuditService::toResponse);
    }

    private static AuditResponse toResponse(AuditEvent event) {
        return new AuditResponse(event.getId(), event.getActorId(), event.getActorEmail(),
                event.getEventType(), event.getEntityType(), event.getEntityId(), event.getSummary(),
                event.getCorrelationId(), event.getIpAddress(), event.getOccurredAt(), event.getDetailsJson());
    }

    private static UserPrincipal currentPrincipal() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        return authentication != null && authentication.getPrincipal() instanceof UserPrincipal principal
                ? principal : null;
    }
}
