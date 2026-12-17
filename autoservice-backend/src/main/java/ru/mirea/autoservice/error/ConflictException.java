package ru.mirea.autoservice.error;


public class ConflictException extends RuntimeException {
    public ConflictException(String message) { super(message); }
}
