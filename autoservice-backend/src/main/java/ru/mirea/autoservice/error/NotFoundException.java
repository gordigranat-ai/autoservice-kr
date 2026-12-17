package ru.mirea.autoservice.error;


public class NotFoundException extends RuntimeException {
    public NotFoundException(String message) { super(message); }
}
