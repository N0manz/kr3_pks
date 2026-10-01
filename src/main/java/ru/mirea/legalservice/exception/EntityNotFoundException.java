package ru.mirea.legalservice.exception;

// Запись с указанным ID отсутствует в базе.
public class EntityNotFoundException extends AppException {

    public EntityNotFoundException(String entity, long id) {
        super(entity + " с ID " + id + " не найден(о)");
    }
}
