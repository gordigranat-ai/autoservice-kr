package ru.mirea.autoservice.filter;

import java.time.Instant;


public record AuditFilter(String q, String eventType, String entityType, String actor,
                          Instant from, Instant to) {
}
