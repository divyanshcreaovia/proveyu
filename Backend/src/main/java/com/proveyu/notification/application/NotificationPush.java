package com.proveyu.notification.application;

import com.proveyu.chat.websocket.ChatWebSocketSessionManager;
import jakarta.annotation.PreDestroy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.stream.Collectors;

/**
 * Tells online users, over the chat WebSocket they already have open, that a new in-app notification exists
 * ({@code {"event":"notification.new"}}). The browser then loads its notifications once: nothing is polled. The signal goes out after
 * the surrounding transaction commits (so the load finds the new rows; a rollback sends nothing) and on a background thread (a slow
 * browser never holds up the request that created the notification). Users who are not online are skipped silently; this never throws.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class NotificationPush {

    static final Map<String, String> EVENT = Map.of("event", "notification.new");

    private final ChatWebSocketSessionManager sessions;
    private final ExecutorService pool = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "notification-push");
        t.setDaemon(true);
        return t;
    });

    public void toUsers(Collection<UUID> userIds) {
        Set<UUID> ids = userIds == null ? Set.of() : userIds.stream().filter(Objects::nonNull).collect(Collectors.toCollection(LinkedHashSet::new));
        if (ids.isEmpty()) return;
        try {
            if (TransactionSynchronizationManager.isSynchronizationActive()) {
                TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                    @Override public void afterCommit() { send(ids); }
                });
            } else {
                send(ids);
            }
        } catch (RuntimeException e) {
            log.warn("[NOTIFICATION PUSH] could not be scheduled: {}", e.getMessage());
        }
    }

    /** The same for user ids kept as text (the notifications table stores them as CHAR(36)). */
    public void toUserIds(Collection<String> userIds) {
        if (userIds == null) return;
        toUsers(userIds.stream().map(NotificationPush::uuid).filter(Objects::nonNull).toList());
    }

    private void send(Set<UUID> ids) {
        try {
            pool.execute(() -> {
                for (UUID id : ids) {
                    try {
                        if (sessions.isUserOnline(id)) sessions.sendToUser(id, EVENT);
                    } catch (RuntimeException e) {
                        log.warn("[NOTIFICATION PUSH] could not reach user=[{}]: {}", id, e.getMessage());
                    }
                }
            });
        } catch (RuntimeException e) { // e.g. the application is shutting down
            log.warn("[NOTIFICATION PUSH] not sent: {}", e.getMessage());
        }
    }

    private static UUID uuid(String s) {
        try {
            return s == null ? null : UUID.fromString(s);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    @PreDestroy
    void stop() { pool.shutdown(); }
}
