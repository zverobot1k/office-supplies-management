package com.office.supplies.web.mobile;

/* REST flow: Сценарии мобильного API: архив/восстановление, теги, заметки, массовые операции и окончательное удаление. */

import com.office.supplies.exception.BusinessException;
import com.office.supplies.exception.EntityNotFoundException;
import com.office.supplies.exception.ValidationException;
import com.office.supplies.model.RequestStatus;
import com.office.supplies.model.SupplyRequest;
import com.office.supplies.repository.SupplyRequestRepository;
import com.office.supplies.service.RequestService;
import com.office.supplies.web.mapper.ApiMapper;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@Service
public class RequestExtrasService {

    private static final int MAX_TAG_LENGTH = 50;
    private static final int MAX_NOTE_LENGTH = 2000;
    private static final int MAX_BULK_SIZE = 200;

    private final RequestService requestService;
    private final SupplyRequestRepository requestRepository;
    private final RequestExtrasRepository extras;

    public RequestExtrasService(RequestService requestService,
                                SupplyRequestRepository requestRepository,
                                RequestExtrasRepository extras) {
        this.requestService = requestService;
        this.requestRepository = requestRepository;
        this.extras = extras;
    }

    public MobileDtos.RequestDetails details(long requestId) {
        SupplyRequest request = requestService.get(requestId);
        return new MobileDtos.RequestDetails(
                ApiMapper.toResponse(request),
                extras.findArchived(requestId).orElse(false),
                extras.findTags(requestId),
                extras.countNotes(requestId));
    }

    public void setArchived(long requestId, boolean archived) {
        requestService.get(requestId);
        boolean current = extras.findArchived(requestId).orElse(false);
        if (current == archived) {
            throw new BusinessException(archived
                    ? "Заявка уже находится в архиве."
                    : "Заявка не находится в архиве.");
        }
        if (!extras.setArchived(requestId, archived)) {
            throw new EntityNotFoundException("Заявка с ID " + requestId + " не найдена.");
        }
    }

    public void finalDelete(long requestId) {
        requestService.get(requestId);
        if (!extras.findArchived(requestId).orElse(false)) {
            throw new BusinessException("Окончательно удалить можно только архивную заявку.");
        }
        if (!requestRepository.delete(requestId)) {
            throw new EntityNotFoundException("Заявка с ID " + requestId + " не найдена.");
        }
    }

    // ------------------------------------------------------------------- теги

    public List<String> tags(long requestId) {
        requestService.get(requestId);
        return extras.findTags(requestId);
    }

    public List<String> addTag(long requestId, String tag) {
        requestService.get(requestId);
        extras.addTag(requestId, normalizeTag(tag));
        return extras.findTags(requestId);
    }

    public List<String> removeTag(long requestId, String tag) {
        requestService.get(requestId);
        extras.removeTag(requestId, normalizeTag(tag));
        return extras.findTags(requestId);
    }

    // ----------------------------------------------------------------- заметки

    public List<MobileDtos.NoteResponse> notes(long requestId) {
        requestService.get(requestId);
        return extras.findNotes(requestId);
    }

    public MobileDtos.NoteResponse addNote(long requestId, String body, boolean pinned) {
        requestService.get(requestId);
        return extras.addNote(requestId, SecurityUtils.currentActor(),
                normalizeNoteBody(body), pinned);
    }

    public MobileDtos.NoteResponse updateNote(long requestId, long noteId, String body, boolean pinned) {
        requestService.get(requestId);
        MobileDtos.NoteResponse existing = extras.findNote(requestId, noteId)
                .orElseThrow(() -> new EntityNotFoundException("Заметка с ID " + noteId + " не найдена."));
        requireNoteOwner(existing);
        extras.updateNote(requestId, noteId, normalizeNoteBody(body), pinned);
        return extras.findNote(requestId, noteId).orElseThrow();
    }

    public void deleteNote(long requestId, long noteId) {
        requestService.get(requestId);
        MobileDtos.NoteResponse existing = extras.findNote(requestId, noteId)
                .orElseThrow(() -> new EntityNotFoundException("Заметка с ID " + noteId + " не найдена."));
        requireNoteOwner(existing);
        if (!extras.deleteNote(requestId, noteId)) {
            throw new EntityNotFoundException("Заметка с ID " + noteId + " не найдена.");
        }
    }

    private static void requireNoteOwner(MobileDtos.NoteResponse note) {
        if (!SecurityUtils.isAdmin() && !SecurityUtils.currentActor().equals(note.author())) {
            throw new BusinessException("Изменять заметку может только её автор или администратор.");
        }
    }

    // -------------------------------------------------------- массовые операции

    public MobileDtos.BulkResult bulkArchive(List<Long> ids, boolean archived) {
        List<Long> normalized = normalizeIds(ids);
        return bulk(normalized, id -> setArchived(id, archived));
    }

    public MobileDtos.BulkResult bulkStatus(List<Long> ids, RequestStatus status) {
        if (status == null) {
            throw new ValidationException("Новый статус не указан.");
        }
        List<Long> normalized = normalizeIds(ids);
        return bulk(normalized, id -> requestService.changeStatus(id, status));
    }

    public MobileDtos.BulkResult bulkAddTag(List<Long> ids, String tag) {
        String normalizedTag = normalizeTag(tag);
        List<Long> normalized = normalizeIds(ids);
        return bulk(normalized, id -> {
            requestService.get(id);
            extras.addTag(id, normalizedTag);
        });
    }

    public MobileDtos.BulkResult bulkRemoveTag(List<Long> ids, String tag) {
        String normalizedTag = normalizeTag(tag);
        List<Long> normalized = normalizeIds(ids);
        return bulk(normalized, id -> {
            requestService.get(id);
            extras.removeTag(id, normalizedTag);
        });
    }

    private MobileDtos.BulkResult bulk(List<Long> ids, BulkAction action) {
        int success = 0;
        List<MobileDtos.BulkError> errors = new ArrayList<>();
        for (Long id : ids) {
            try {
                action.run(id);
                success++;
            } catch (RuntimeException exception) {
                errors.add(new MobileDtos.BulkError(id, message(exception)));
            }
        }
        return new MobileDtos.BulkResult(success, errors.size(), errors);
    }

    private static String message(RuntimeException exception) {
        String message = exception.getMessage();
        return message == null || message.isBlank() ? exception.getClass().getSimpleName() : message;
    }

    private static List<Long> normalizeIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ValidationException("Выберите хотя бы одну запись.");
        }
        if (ids.size() > MAX_BULK_SIZE) {
            throw new ValidationException("За одну операцию можно обработать не более "
                    + MAX_BULK_SIZE + " записей.");
        }
        Set<Long> unique = new LinkedHashSet<>();
        for (Long id : ids) {
            if (id == null || id <= 0) {
                throw new ValidationException("Идентификаторы записей должны быть положительными.");
            }
            unique.add(id);
        }
        return new ArrayList<>(unique);
    }

    private static String normalizeTag(String tag) {
        if (tag == null || tag.isBlank()) {
            throw new ValidationException("Тег не может быть пустым.");
        }
        String normalized = tag.trim();
        if (normalized.length() > MAX_TAG_LENGTH) {
            throw new ValidationException("Тег не должен превышать " + MAX_TAG_LENGTH + " символов.");
        }
        if (!normalized.matches("[\\p{L}\\p{N} _-]+")) {
            throw new ValidationException("Тег может содержать буквы, цифры, пробел, дефис и подчёркивание.");
        }
        return normalized;
    }

    private static String normalizeNoteBody(String body) {
        if (body == null || body.isBlank()) {
            throw new ValidationException("Текст заметки не может быть пустым.");
        }
        String normalized = body.trim();
        if (normalized.length() > MAX_NOTE_LENGTH) {
            throw new ValidationException("Заметка не должна превышать " + MAX_NOTE_LENGTH + " символов.");
        }
        return normalized;
    }

    @FunctionalInterface
    private interface BulkAction {
        void run(long id);
    }
}
