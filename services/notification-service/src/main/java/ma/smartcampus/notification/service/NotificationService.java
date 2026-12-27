package ma.smartcampus.notification.service;

import ma.smartcampus.common.error.ApiException;
import ma.smartcampus.notification.api.NotificationResponse;
import ma.smartcampus.notification.domain.NotificationRecord;
import ma.smartcampus.notification.repository.NotificationRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.CopyOnWriteArrayList;

@Service
public class NotificationService {

    private final NotificationRepository notifications;
    private final ConcurrentMap<UUID, CopyOnWriteArrayList<SseEmitter>> streams = new ConcurrentHashMap<>();

    public NotificationService(NotificationRepository notifications) {
        this.notifications = notifications;
    }

    @Transactional(readOnly = true)
    public Page<NotificationResponse> list(UUID userId, int page, int size) {
        validatePage(page, size);
        return notifications.findAllByUserIdOrderByCreatedAtDesc(userId,
                        PageRequest.of(page, size, Sort.by("createdAt").descending()))
                .map(NotificationResponse::from);
    }

    @Transactional(readOnly = true)
    public long unreadCount(UUID userId) {
        return notifications.countByUserIdAndReadAtIsNull(userId);
    }

    @Transactional
    public NotificationResponse markRead(UUID userId, UUID notificationId) {
        NotificationRecord notification = notifications.findByIdAndUserId(notificationId, userId)
                .orElseThrow(() -> ApiException.notFound("NOTIFICATION_NOT_FOUND", "Notification introuvable"));
        notification.markRead();
        return NotificationResponse.from(notification);
    }

    @Transactional
    public NotificationResponse create(UUID userId, UUID eventId, String type, String title, String message) {
        var existing = notifications.findBySourceEventId(eventId);
        if (existing.isPresent()) {
            if (!existing.get().getUserId().equals(userId)) {
                throw ApiException.conflict("EVENT_ID_REUSED", "L'identifiant de cet événement est déjà utilisé");
            }
            return NotificationResponse.from(existing.get());
        }

        NotificationRecord record = notifications.saveAndFlush(
                new NotificationRecord(userId, eventId, type, title, message));
        NotificationResponse response = NotificationResponse.from(record);
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                publishToStreams(userId, response);
            }
        });
        return response;
    }

    public SseEmitter stream(UUID userId) {
        SseEmitter emitter = new SseEmitter(0L);
        CopyOnWriteArrayList<SseEmitter> userStreams = streams.compute(userId, (ignored, current) -> {
            CopyOnWriteArrayList<SseEmitter> active =
                    current == null ? new CopyOnWriteArrayList<>() : current;
            active.add(emitter);
            return active;
        });
        Runnable remove = () -> {
            streams.computeIfPresent(userId, (ignored, current) -> {
                if (current == userStreams) {
                    current.remove(emitter);
                    return current.isEmpty() ? null : current;
                }
                return current;
            });
        };
        emitter.onCompletion(remove);
        emitter.onTimeout(remove);
        emitter.onError(error -> remove.run());
        return emitter;
    }

    private void publishToStreams(UUID userId, NotificationResponse response) {
        CopyOnWriteArrayList<SseEmitter> userStreams = streams.get(userId);
        if (userStreams == null) {
            return;
        }
        for (SseEmitter emitter : userStreams) {
            try {
                emitter.send(SseEmitter.event().id(response.id().toString())
                        .name("notification").data(response, MediaType.APPLICATION_JSON));
            } catch (IOException e) {
                userStreams.remove(emitter);
                emitter.completeWithError(e);
            }
        }
        streams.computeIfPresent(userId, (ignored, current) ->
                current == userStreams && current.isEmpty() ? null : current);
    }

    private static void validatePage(int page, int size) {
        if (page < 0 || size < 1 || size > 100) {
            throw ApiException.badRequest("INVALID_PAGE", "La page doit être positive et la taille comprise entre 1 et 100");
        }
    }
}
