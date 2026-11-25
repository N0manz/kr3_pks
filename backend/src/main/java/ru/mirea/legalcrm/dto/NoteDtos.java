package ru.mirea.legalcrm.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.UUID;

/** Контракты заметок к обращению. */
public final class NoteDtos {
    private NoteDtos() {
    }

    public record NoteRequest(@NotBlank @Size(max = 4000) String body, boolean pinned, Long version) {
    }

    /** {@code editable} — может ли текущий пользователь изменить заметку (автор или администратор). */
    public record NoteResponse(
            UUID id,
            UUID requestId,
            UUID authorId,
            String authorName,
            String body,
            boolean pinned,
            boolean editable,
            Instant createdAt,
            Instant updatedAt,
            long version) {
    }
}
