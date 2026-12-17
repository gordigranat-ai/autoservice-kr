package ru.mirea.autoservice.filter;


public record CarFilter(String q, Boolean active, Integer yearFrom, Integer yearTo) {
}
