package ru.mirea.legalcrm.domain;

import jakarta.persistence.MappedSuperclass;
import jakarta.persistence.PostLoad;
import jakarta.persistence.PostPersist;
import jakarta.persistence.Transient;
import org.springframework.data.domain.Persistable;

import java.util.UUID;

/**
 * Явно сообщает Spring Data, новая ли сущность.
 *
 * <p>UUID присваивается в Java ещё до сохранения, поэтому по id Spring Data не отличит новую запись
 * от существующей и вызовет {@code merge()} (лишний SELECT и копия объекта) вместо {@code persist()}.
 * Флаг {@code isNew} сбрасывается после вставки или загрузки из БД.</p>
 */
@MappedSuperclass
public abstract class PersistableEntity implements Persistable<UUID> {

    @Transient
    private boolean newEntity = true;

    @Override
    public boolean isNew() {
        return newEntity;
    }

    @PostLoad
    @PostPersist
    void markNotNew() {
        this.newEntity = false;
    }
}
