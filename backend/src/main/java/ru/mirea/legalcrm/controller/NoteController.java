package ru.mirea.legalcrm.controller;

import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import ru.mirea.legalcrm.dto.NoteDtos.NoteRequest;
import ru.mirea.legalcrm.dto.NoteDtos.NoteResponse;
import ru.mirea.legalcrm.service.NoteService;

import java.util.List;
import java.util.UUID;

/** Заметки к обращению. */
@RestController
@RequestMapping("/api/requests/{requestId}/notes")
@Tag(name = "Заметки")
public class NoteController {
    private final NoteService notes;

    public NoteController(NoteService notes) {
        this.notes = notes;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('VIEWER','MANAGER','ADMIN')")
    public List<NoteResponse> list(@PathVariable UUID requestId) {
        return notes.list(requestId);
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('MANAGER','ADMIN')")
    public ResponseEntity<NoteResponse> create(@PathVariable UUID requestId, @Valid @RequestBody NoteRequest request) {
        return ResponseEntity.status(201).body(notes.create(requestId, request));
    }

    @PutMapping("/{noteId}")
    @PreAuthorize("hasAnyRole('MANAGER','ADMIN')")
    public NoteResponse update(@PathVariable UUID requestId, @PathVariable UUID noteId,
                               @Valid @RequestBody NoteRequest request) {
        return notes.update(requestId, noteId, request);
    }

    @DeleteMapping("/{noteId}")
    @PreAuthorize("hasAnyRole('MANAGER','ADMIN')")
    public ResponseEntity<Void> delete(@PathVariable UUID requestId, @PathVariable UUID noteId) {
        notes.delete(requestId, noteId);
        return ResponseEntity.noContent().build();
    }
}
