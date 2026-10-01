package ru.mirea.legalservice.repository;

import java.util.List;
import java.util.Optional;


// сервисы работают с типом CrudRepository, не зная конкретного класса.
// T - дженерик класс, т.е. любой может быть на его месте
public interface CrudRepository<T, ID> {

    T save(T entity);

    Optional<T> findById(ID id);

    List<T> findAll();

    boolean update(T entity);

    boolean deleteById(ID id);
}
