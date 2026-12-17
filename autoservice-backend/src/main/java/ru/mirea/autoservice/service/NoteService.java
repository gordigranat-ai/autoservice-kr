package ru.mirea.autoservice.service;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.mirea.autoservice.domain.OrderNote;
import ru.mirea.autoservice.domain.RepairOrder;
import ru.mirea.autoservice.domain.Role;
import ru.mirea.autoservice.domain.UserAccount;
import ru.mirea.autoservice.dto.NoteDtos.NoteRequest;
import ru.mirea.autoservice.dto.NoteDtos.NoteResponse;
import ru.mirea.autoservice.error.ConflictException;
import ru.mirea.autoservice.error.NotFoundException;
import ru.mirea.autoservice.filter.SearchMask;
import ru.mirea.autoservice.repository.OrderNoteRepository;
import ru.mirea.autoservice.repository.RepairOrderRepository;
import ru.mirea.autoservice.security.CurrentUserService;

import java.util.List;
import java.util.Map;
import java.util.UUID;


@Service
public class NoteService {
    private final OrderNoteRepository notes;
    private final RepairOrderRepository orders;
    private final CurrentUserService currentUser;
    private final AuditService audit;

    public NoteService(OrderNoteRepository notes, RepairOrderRepository orders,
                       CurrentUserService currentUser, AuditService audit) {
        this.notes = notes;
        this.orders = orders;
        this.currentUser = currentUser;
        this.audit = audit;
    }

    @Transactional(readOnly = true)
    public List<NoteResponse> list(UUID orderId) {
        return list(orderId, null, null, null);
    }

    @Transactional(readOnly = true)
    public List<NoteResponse> list(UUID orderId, String q, Boolean pinned, UUID authorId) {
        requireOrder(orderId);
        return notes.findByOrderIdOrderByPinnedDescCreatedAtDesc(orderId).stream()
                .filter(note -> pinned == null || note.isPinned() == pinned)
                .filter(note -> authorId == null || note.getAuthor().getId().equals(authorId))
                .filter(note -> SearchMask.matches(note.getBody(), q))
                .map(NoteService::toResponse)
                .toList();
    }

    @Transactional
    public NoteResponse create(UUID orderId, NoteRequest request) {
        RepairOrder order = requireOrder(orderId);
        UserAccount actor = currentUser.requireEntity();
        OrderNote note = new OrderNote(UUID.randomUUID(), order, actor, request.body().trim(), request.pinned());
        notes.saveAndFlush(note);
        audit.record("NOTE_CREATED", "ORDER_NOTE", note.getId(), "Добавлена заметка к заказ-нару", Map.of("orderId", orderId));
        return toResponse(note);
    }

    @Transactional
    public NoteResponse update(UUID orderId, UUID noteId, NoteRequest request) {
        OrderNote note = requireNote(orderId, noteId);
        UserAccount actor = currentUser.requireEntity();
        assertOwnerOrAdmin(note, actor);
        if (request.version() == null || request.version() != note.getVersion())
            throw new ConflictException("Заметка уже изменена. Обновите данные");
        note.setBody(request.body().trim());
        note.setPinned(request.pinned());
        notes.saveAndFlush(note);
        audit.record("NOTE_UPDATED", "ORDER_NOTE", noteId, "Изменена заметка", Map.of("orderId", orderId));
        return toResponse(note);
    }

    @Transactional
    public void delete(UUID orderId, UUID noteId) {
        OrderNote note = requireNote(orderId, noteId);
        UserAccount actor = currentUser.requireEntity();
        assertOwnerOrAdmin(note, actor);
        notes.delete(note);
        audit.record("NOTE_DELETED", "ORDER_NOTE", noteId, "Удалена заметка", Map.of("orderId", orderId));
    }

    private RepairOrder requireOrder(UUID id) {
        return orders.findById(id).orElseThrow(() -> new NotFoundException("Заказ-наряд не найден"));
    }

    private OrderNote requireNote(UUID orderId, UUID noteId) {
        OrderNote note = notes.findById(noteId).orElseThrow(() -> new NotFoundException("Заметка не найдена"));
        if (!note.getOrder().getId().equals(orderId)) throw new NotFoundException("Заметка не найдена");
        return note;
    }

    private static void assertOwnerOrAdmin(OrderNote note, UserAccount actor) {
        if (!note.getAuthor().getId().equals(actor.getId()) && !actor.getRoles().contains(Role.ADMIN)) {
            throw new AccessDeniedException("Только автор заметки или администратор может её изменить");
        }
    }

    private static NoteResponse toResponse(OrderNote note) {
        return new NoteResponse(note.getId(), note.getOrder().getId(), note.getAuthor().getId(),
                note.getAuthor().getDisplayName(), note.getBody(), note.isPinned(),
                note.getCreatedAt(), note.getUpdatedAt(), note.getVersion());
    }
}
