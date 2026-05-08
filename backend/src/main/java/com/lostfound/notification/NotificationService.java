package com.lostfound.notification;

import com.lostfound.auth.User;
import com.lostfound.common.ApiException;
import com.lostfound.notification.dto.NotificationResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class NotificationService {

    private final NotificationRepository repo;

    public NotificationService(NotificationRepository repo) {
        this.repo = repo;
    }

    /** Fire-and-forget: write a notification. Swallows failures so caller flows never break. */
    @Transactional
    public void notify(User recipient, NotificationType type, String title, String body, String link) {
        if (recipient == null) return;
        try {
            Notification n = new Notification();
            n.setRecipient(recipient);
            n.setType(type);
            n.setTitle(title);
            n.setBody(body);
            n.setLink(link);
            repo.save(n);
        } catch (Exception ignored) {
            // Notifications are best-effort.
        }
    }

    @Transactional(readOnly = true)
    public Page<NotificationResponse> list(User user, int page, int size) {
        int safeSize = Math.min(Math.max(size, 1), 100);
        return repo.findByRecipient_IdOrderByCreatedAtDesc(user.getId(), PageRequest.of(page, safeSize))
            .map(NotificationResponse::from);
    }

    @Transactional(readOnly = true)
    public long unreadCount(User user) {
        return repo.countByRecipient_IdAndReadFalse(user.getId());
    }

    /** Used by admin user-detail to surface "flags" against a user (admin actions sent to them). */
    @Transactional(readOnly = true)
    public long countByType(Long recipientId, NotificationType type) {
        return repo.countByRecipient_IdAndType(recipientId, type);
    }

    @Transactional
    public void markRead(Long id, User user) {
        Notification n = repo.findById(id)
            .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Notification not found."));
        if (!n.getRecipient().getId().equals(user.getId())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Not your notification.");
        }
        if (!n.isRead()) n.setRead(true);
    }

    @Transactional
    public int markAllRead(User user) {
        return repo.markAllReadFor(user.getId());
    }

    @Transactional
    public void delete(Long id, User user) {
        Notification n = repo.findById(id)
            .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Notification not found."));
        if (!n.getRecipient().getId().equals(user.getId())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Not your notification.");
        }
        repo.delete(n);
    }
}
