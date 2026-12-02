package com.proveyu.notification.application;

import com.proveyu.chat.websocket.ChatWebSocketSessionManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.after;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class NotificationPushTest {

    private final ChatWebSocketSessionManager sessions = mock(ChatWebSocketSessionManager.class);
    private final NotificationPush push = new NotificationPush(sessions);
    private final UUID online = UUID.randomUUID(), offline = UUID.randomUUID();

    @AfterEach
    void cleanUp() {
        push.stop();
        if (TransactionSynchronizationManager.isSynchronizationActive()) TransactionSynchronizationManager.clearSynchronization();
    }

    @Test
    void tellsOnlineUsersOnceAndSkipsOfflineOnes() {
        when(sessions.isUserOnline(online)).thenReturn(true);
        when(sessions.isUserOnline(offline)).thenReturn(false);

        push.toUsers(List.of(online, offline, online)); // the same user twice is told once

        verify(sessions, timeout(2000).times(1)).sendToUser(online, NotificationPush.EVENT);
        verify(sessions, after(200).never()).sendToUser(org.mockito.ArgumentMatchers.eq(offline), any());
    }

    @Test
    void insideATransactionNothingGoesOutBeforeTheCommit() {
        when(sessions.isUserOnline(online)).thenReturn(true);
        TransactionSynchronizationManager.initSynchronization();

        push.toUsers(List.of(online));
        verify(sessions, after(300).never()).sendToUser(any(), any()); // not committed yet: the browser would find nothing

        TransactionSynchronizationManager.getSynchronizations().forEach(TransactionSynchronization::afterCommit);
        verify(sessions, timeout(2000)).sendToUser(online, NotificationPush.EVENT);
    }

    @Test
    void aRolledBackTransactionSendsNothing() {
        when(sessions.isUserOnline(online)).thenReturn(true);
        TransactionSynchronizationManager.initSynchronization();

        push.toUsers(List.of(online));
        TransactionSynchronizationManager.getSynchronizations().forEach(s -> s.afterCompletion(TransactionSynchronization.STATUS_ROLLED_BACK));

        verify(sessions, after(300).never()).sendToUser(any(), any());
    }

    @Test
    void aFailureNeverReachesTheCallerAndDoesNotStopTheOthers() {
        UUID broken = UUID.randomUUID();
        when(sessions.isUserOnline(broken)).thenThrow(new IllegalStateException("socket gone"));
        when(sessions.isUserOnline(online)).thenReturn(true);

        assertDoesNotThrow(() -> push.toUsers(List.of(broken, online)));
        assertDoesNotThrow(() -> push.toUsers(null));
        assertDoesNotThrow(() -> push.toUserIds(List.of("not-a-uuid", online.toString())));

        verify(sessions, timeout(2000).atLeastOnce()).sendToUser(online, NotificationPush.EVENT);
    }
}
