package ru.mirea.autoservice.filter;

import ru.mirea.autoservice.domain.Role;


public record UserFilter(String q, Role role, Boolean enabled) {
}
