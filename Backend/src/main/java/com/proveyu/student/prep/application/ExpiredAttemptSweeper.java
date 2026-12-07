package com.proveyu.student.prep.application;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * Submits every test or exam attempt whose time has run out, with the answers saved so far. Before this, a student who closed the browser (or lost
 * the connection) and never came back kept an open attempt for ever: the examination office saw "still writing", could not lock the marks and could not
 * release the results. Runs every 30 seconds; each attempt is closed in its own transaction so one failure never blocks the others.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ExpiredAttemptSweeper {
    private final PrepService prep;

    @Scheduled(fixedDelayString = "${prep.auto-submit-check-ms:30000}", initialDelayString = "${prep.auto-submit-check-initial-ms:20000}")
    public void closeExpired() {
        int closed = 0;
        for (UUID id : prep.expiredOpenAttempts()) {
            try {
                if (prep.closeIfExpired(id)) closed++;
            } catch (RuntimeException e) {
                log.warn("[EXAM] could not close the expired attempt {}: {}", id, e.toString());
            }
        }
        if (closed > 0) log.info("[EXAM] {} expired attempt(s) submitted by the timer", closed);
    }
}
