package com.proveyu.exam.application;

import com.proveyu.notification.application.NotificationPush;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * Reminders before an exam, to the students the paper was published to: one when the exam is within a day, one shortly before it starts, each only once. The
 * message carries the seat when the seats were told. A paper published less than a day before its exam gets the day reminder at once.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ExamReminderService {
    static final String TYPE = "EXAM_REMINDER";
    private static final Duration DAY = Duration.ofHours(24), SOON = Duration.ofMinutes(20);
    private static final DateTimeFormatter WHEN = DateTimeFormatter.ofPattern("EEE d MMM, h:mm a").withZone(ZoneId.of("Asia/Kolkata"));

    private final JdbcTemplate jdbc;
    private final NotificationPush push;

    @Scheduled(fixedDelayString = "${exam.reminder-check-ms:60000}", initialDelayString = "${exam.reminder-check-initial-ms:60000}")
    public void remind() {
        try {
            runOnce(Instant.now());
        } catch (RuntimeException e) {
            log.warn("Exam reminders failed: {}", e.toString());
        }
    }

    /** Sends the reminders that are due at {@code now}; returns how many notices went out. */
    @Transactional
    public int runOnce(Instant now) {
        int sent = 0;
        List<Map<String, Object>> due = jdbc.query("""
                select p.id, p.starts_at, p.reminded_day_at, p.reminded_soon_at, s.code, s.name, c.name as cycle
                  from campus_exam_papers p join campus_exam_cycles c on c.id = p.cycle_id and c.status = 'PUBLISHED' join campus_exam_subjects s on s.id = p.subject_id
                 where p.test_id is not null and p.starts_at > ? and p.starts_at <= ? and (p.reminded_day_at is null or p.reminded_soon_at is null)""", (rs, i) -> {
            Map<String, Object> m = new HashMap<>();
            m.put("id", rs.getString("id"));
            m.put("starts_at", rs.getTimestamp("starts_at"));
            m.put("reminded_day_at", rs.getTimestamp("reminded_day_at"));
            m.put("reminded_soon_at", rs.getTimestamp("reminded_soon_at"));
            m.put("code", rs.getString("code"));
            m.put("name", rs.getString("name"));
            m.put("cycle", rs.getString("cycle"));
            return m;
        }, Timestamp.from(now), Timestamp.from(now.plus(DAY)));
        for (Map<String, Object> p : due) {
            Instant starts = ((Timestamp) p.get("starts_at")).toInstant();
            boolean soon = !starts.isAfter(now.plus(SOON));
            boolean dayDone = p.get("reminded_day_at") != null, soonDone = p.get("reminded_soon_at") != null;
            if (soon && !soonDone) { sent += remind((String) p.get("id"), p, starts, now, true); jdbc.update("update campus_exam_papers set reminded_soon_at = ?, reminded_day_at = coalesce(reminded_day_at, ?) where id = ?", Timestamp.from(now), Timestamp.from(now), p.get("id")); }
            else if (!soon && !dayDone) { sent += remind((String) p.get("id"), p, starts, now, false); jdbc.update("update campus_exam_papers set reminded_day_at = ? where id = ?", Timestamp.from(now), p.get("id")); }
        }
        return sent;
    }

    private int remind(String paperId, Map<String, Object> p, Instant starts, Instant now, boolean soon) {
        List<Object[]> notes = new ArrayList<>();
        List<String> users = new ArrayList<>();
        long minutes = Math.max(1, Math.round(Duration.between(now, starts).toSeconds() / 60.0));
        String head = soon ? p.get("code") + " (" + p.get("name") + ") starts in " + minutes + " minute" + (minutes == 1 ? "" : "s") : "Reminder: " + p.get("code") + " (" + p.get("name") + ") is on " + WHEN.format(starts);
        jdbc.query("""
                select st.user_id, l.name, e.seat_no, pp.seats_sent_at from campus_exam_paper_students ps join college_students st on st.id = ps.student_id and st.deleted_at is null and st.user_id is not null
                  join campus_exam_papers pp on pp.id = ps.paper_id left join campus_exam_seats e on e.paper_id = ps.paper_id and e.student_id = ps.student_id left join campus_exam_labs l on l.id = e.lab_id
                 where ps.paper_id = ?""", rs -> {
            String seat = rs.getTimestamp(4) != null && rs.getString(2) != null ? ". Your seat: " + rs.getString(2) + ", seat " + rs.getInt(3) : "";
            users.add(rs.getString(1));
            notes.add(new Object[]{UUID.randomUUID().toString(), rs.getString(1), TYPE, head + seat + ". Open Examinations."});
        }, paperId);
        if (notes.isEmpty()) return 0;
        jdbc.batchUpdate("insert into notifications (id, user_id, type, message, is_read) values (?, ?, ?, ?, 0)", notes);
        push.toUserIds(users);
        return notes.size();
    }
}
