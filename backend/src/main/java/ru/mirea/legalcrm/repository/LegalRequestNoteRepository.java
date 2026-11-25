package ru.mirea.legalcrm.repository;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import ru.mirea.legalcrm.domain.LegalRequestNote;

import java.util.List;
import java.util.UUID;

public interface LegalRequestNoteRepository extends JpaRepository<LegalRequestNote, UUID> {
    /** Закреплённые заметки первыми, затем от новых к старым. */
    @EntityGraph(attributePaths = {"author"})
    List<LegalRequestNote> findByRequestIdOrderByPinnedDescCreatedAtDesc(UUID requestId);
}
