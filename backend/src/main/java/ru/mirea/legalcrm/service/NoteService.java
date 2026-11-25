package ru.mirea.legalcrm.service;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.mirea.legalcrm.domain.LegalRequest;
import ru.mirea.legalcrm.domain.LegalRequestNote;
import ru.mirea.legalcrm.domain.Role;
import ru.mirea.legalcrm.domain.UserAccount;
import ru.mirea.legalcrm.dto.NoteDtos.NoteRequest;
import ru.mirea.legalcrm.dto.NoteDtos.NoteResponse;
import ru.mirea.legalcrm.error.BadRequestException;
import ru.mirea.legalcrm.error.ConflictException;
import ru.mirea.legalcrm.error.NotFoundException;
import ru.mirea.legalcrm.repository.LegalRequestNoteRepository;
import ru.mirea.legalcrm.repository.LegalRequestRepository;
import ru.mirea.legalcrm.security.CurrentUserService;
import ru.mirea.legalcrm.security.UserPrincipal;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/** История заметок к обращению. Изменять и удалять заметку может автор или администратор. */
@Service
public class NoteService {
    private final LegalRequestNoteRepository notes;
    private final LegalRequestRepository requests;
    private final CurrentUserService currentUser;
    private final AuditService audit;

    public NoteService(LegalRequestNoteRepository notes, LegalRequestRepository requests,
                       CurrentUserService currentUser, AuditService audit) {
        this.notes = notes;
        this.requests = requests;
        this.currentUser = currentUser;
        this.audit = audit;
    }

    @Transactional(readOnly = true)
    public List<NoteResponse> list(UUID requestId) {
        requireRequest(requestId);
        UserPrincipal me = currentUser.requirePrincipal();
        return notes.findByRequestIdOrderByPinnedDescCreatedAtDesc(requestId).stream()
                .map(note -> toResponse(note, me)).toList();
    }

    @Transactional
    public NoteResponse create(UUID requestId, NoteRequest request) {
        LegalRequest legalRequest = requireRequest(requestId);
        UserAccount author = currentUser.requireEntity();
        LegalRequestNote note = new LegalRequestNote(UUID.randomUUID(), legalRequest, author, request.body().trim(),
                request.pinned());
        notes.save(note);
        audit.record("NOTE_CREATED", "REQUEST_NOTE", note.getId(),
                "Добавлена заметка к обращению " + legalRequest.getNumber(), Map.of("requestId", requestId));
        return toResponse(note, currentUser.requirePrincipal());
    }

    @Transactional
    public NoteResponse update(UUID requestId, UUID noteId, NoteRequest request) {
        LegalRequestNote note = requireNote(requestId, noteId);
        UserPrincipal me = currentUser.requirePrincipal();
        requireOwnerOrAdmin(note, me);
        if (request.version() == null) {
            throw new BadRequestException("Для изменения требуется поле version");
        }
        if (request.version() != note.getVersion()) {
            throw new ConflictException("Заметка уже изменена. Обновите список заметок");
        }
        note.setBody(request.body().trim());
        note.setPinned(request.pinned());
        notes.flush();
        audit.record("NOTE_UPDATED", "REQUEST_NOTE", noteId,
                "Изменена заметка к обращению " + note.getRequest().getNumber(), Map.of("requestId", requestId));
        return toResponse(note, me);
    }

    @Transactional
    public void delete(UUID requestId, UUID noteId) {
        LegalRequestNote note = requireNote(requestId, noteId);
        requireOwnerOrAdmin(note, currentUser.requirePrincipal());
        String number = note.getRequest().getNumber();
        notes.delete(note);
        audit.record("NOTE_DELETED", "REQUEST_NOTE", noteId, "Удалена заметка к обращению " + number,
                Map.of("requestId", requestId));
    }

    private LegalRequest requireRequest(UUID id) {
        return requests.findById(id).orElseThrow(() -> new NotFoundException("Обращение не найдено"));
    }

    private LegalRequestNote requireNote(UUID requestId, UUID noteId) {
        LegalRequestNote note = notes.findById(noteId).orElseThrow(() -> new NotFoundException("Заметка не найдена"));
        if (!note.getRequest().getId().equals(requestId)) {
            throw new NotFoundException("Заметка не найдена");
        }
        return note;
    }

    private static boolean canModify(LegalRequestNote note, UserPrincipal me) {
        return note.getAuthor().getId().equals(me.id()) || me.roles().contains(Role.ADMIN);
    }

    private static void requireOwnerOrAdmin(LegalRequestNote note, UserPrincipal me) {
        if (!canModify(note, me)) {
            throw new AccessDeniedException("Изменять заметку может только автор или администратор");
        }
    }

    private static NoteResponse toResponse(LegalRequestNote note, UserPrincipal me) {
        return new NoteResponse(note.getId(), note.getRequest().getId(), note.getAuthor().getId(),
                note.getAuthor().getDisplayName(), note.getBody(), note.isPinned(), canModify(note, me),
                note.getCreatedAt(), note.getUpdatedAt(), note.getVersion());
    }
}
