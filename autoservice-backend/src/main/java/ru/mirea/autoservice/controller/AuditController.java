package ru.mirea.autoservice.controller;

import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import ru.mirea.autoservice.dto.AuditDtos.AuditResponse;
import ru.mirea.autoservice.dto.PageResponse;
import ru.mirea.autoservice.filter.AuditFilter;
import ru.mirea.autoservice.service.AuditService;
import ru.mirea.autoservice.web.PageableFactory;

import java.time.Instant;


@RestController
@RequestMapping("/api/admin/audit")
@SecurityRequirement(name = "bearerAuth")
@PreAuthorize("hasRole('ADMIN')")
public class AuditController {
    private final AuditService audit;
    private final PageableFactory pageableFactory;

    public AuditController(AuditService audit, PageableFactory pageableFactory) {
        this.audit = audit;
        this.pageableFactory = pageableFactory;
    }

    @GetMapping
    public PageResponse<AuditResponse> list(@RequestParam(defaultValue = "") String q,
                                            @RequestParam(required = false) String eventType,
                                            @RequestParam(required = false) String entityType,
                                            @RequestParam(required = false) String actor,
                                            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
                                            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to,
                                            @RequestParam(defaultValue = "0") int page,
                                            @RequestParam(defaultValue = "25") int size,
                                            @RequestParam(defaultValue = "occurred,desc") String sort) {
        return PageResponse.from(audit.search(new AuditFilter(q, eventType, entityType, actor, from, to),
                pageableFactory.audit(page, size, sort)));
    }
}
