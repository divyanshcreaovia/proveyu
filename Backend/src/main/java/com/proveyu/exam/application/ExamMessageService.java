package com.proveyu.exam.application;

import com.proveyu.college.application.AuditService;
import com.proveyu.exam.domain.ExamRole;
import com.proveyu.exam.security.ExamContext;
import com.proveyu.notification.application.NotificationPush;
import com.proveyu.shared.error.DomainException;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.*;

/**
 * The message gateway of the examination staff. The head and the coordinators can write to anyone; everybody else (dean, head of department, teacher / invigilator)
 * can write only to the head and the coordinators. Help requests and "please check this student" asks are messages too, so every talk is in one inbox and on record.
 */
@Service
@RequiredArgsConstructor
public class ExamMessageService {
    static final String TYPE = "EXAM_MESSAGE";
    private final JdbcTemplate jdbc;
    private final NotificationPush push;
    private final AuditService audit;

    public record Person(UUID userId, String name, ExamRole role, String roleLabel, String designation) {}
    public record Row(UUID id, UUID threadId, String kind, String subject, String body, String senderName, String senderRole, String category, UUID cycleId, UUID paperId, UUID labId, UUID studentId,
                      Instant createdAt, boolean read, int replies, boolean mine) {}
    public record Talk(UUID threadId, String subject, String kind, List<Item> items) {}
    public record Item(UUID id, String senderName, String senderRole, String body, Instant createdAt, boolean mine, String kind) {}
    public record SendRequest(String mode, ExamRole role, List<UUID> userIds, String subject, String body, UUID cycleId) {}
    public record HelpRequest(String category, String text, UUID labId, UUID paperId, UUID studentId) {}
    public record Sent(UUID id, int recipients) {}

    private static final Set<String> CATEGORIES = Set.of("NETWORK", "POWER", "STUDENT", "MALPRACTICE", "PAPER", "OTHER");

    // ------------------------------------------------------------------ people
    /** Who this person may write to: everybody for the head / coordinator; the head and the coordinators for the others. */
    @Transactional(readOnly = true)
    public List<Person> people(ExamContext ctx) {
        String sql = "select m.user_id, u.full_name, m.role, m.designation from campus_exam_members m join users u on u.id = m.user_id where m.college_id = ? and m.status = 'ACTIVE' and m.user_id <> ?"
                + (ctx.role().canRunExams() ? "" : " and m.role in ('EXAM_HEAD','EXAM_COORDINATOR')") + " order by field(m.role,'EXAM_HEAD','EXAM_COORDINATOR','DEAN','HOD','TEACHER'), u.full_name";
        return jdbc.query(sql, (rs, i) -> new Person(UUID.fromString(rs.getString(1)), rs.getString(2), ExamRole.valueOf(rs.getString(3)), ExamRole.valueOf(rs.getString(3)).label(), rs.getString(4)),
                ctx.collegeId().toString(), ctx.userId().toString());
    }

    // ------------------------------------------------------------------ sending
    @Transactional
    public Sent send(ExamContext ctx, SendRequest r) {
        String subject = clean(r.subject(), 200, "Write a subject"), body = clean(r.body(), 4000, "Write the message");
        String mode = r.mode() == null ? "HEADS" : r.mode();
        Set<UUID> to = new LinkedHashSet<>();
        switch (mode) {
            case "ALL" -> { ctx.require(ctx.role().canRunExams(), "Only the examination head or a coordinator can write to everyone"); to.addAll(members(ctx, null)); }
            case "ROLE" -> {
                ctx.require(ctx.role().canRunExams(), "Only the examination head or a coordinator can write to a whole role");
                if (r.role() == null) throw bad("Choose the role", "ROLE_REQUIRED");
                to.addAll(members(ctx, List.of(r.role())));
            }
            case "HEADS" -> to.addAll(members(ctx, List.of(ExamRole.EXAM_HEAD, ExamRole.EXAM_COORDINATOR)));
            case "PEOPLE" -> {
                if (r.userIds() == null || r.userIds().isEmpty()) throw bad("Choose who to write to", "RECIPIENTS_REQUIRED");
                Set<UUID> allowed = new HashSet<>(); people(ctx).forEach(p -> allowed.add(p.userId()));
                for (UUID u : r.userIds()) {
                    if (!allowed.contains(u)) throw new DomainException("You can write only to the examination head and the coordinators", HttpStatus.FORBIDDEN, "EXAM_FORBIDDEN");
                    to.add(u);
                }
            }
            default -> throw bad("Unknown way of choosing who gets the message", "INVALID_MODE");
        }
        to.remove(ctx.userId());
        if (to.isEmpty()) throw bad("There is nobody to send this to", "NO_RECIPIENTS");
        UUID id = save(ctx.collegeId(), null, "MESSAGE", ctx.userId(), ctx.fullName(), ctx.role().label(), subject, body, null, r.cycleId(), null, null, null, to);
        audit.log(ctx.collegeId(), ctx.userId(), ctx.fullName(), "EXAM_MESSAGE_SENT", "EXAM_MESSAGE", id, "Wrote \"" + subject + "\" to " + to.size() + " people", null);
        return new Sent(id, to.size());
    }

    /** A request for help or a report, from anybody: it goes to the head and the coordinators. */
    @Transactional
    public Sent help(ExamContext ctx, HelpRequest r) {
        String cat = r.category() == null ? "OTHER" : r.category().toUpperCase(Locale.ROOT);
        if (!CATEGORIES.contains(cat)) throw bad("Unknown kind of problem", "INVALID_CATEGORY");
        String text = clean(r.text(), 2000, "Say what the problem is");
        String where = "";
        if (r.labId() != null) {
            List<String> n = jdbc.queryForList("select name from campus_exam_labs where id = ? and college_id = ?", String.class, r.labId().toString(), ctx.collegeId().toString());
            if (n.isEmpty()) throw bad("That lab does not exist", "NOT_FOUND");
            where = " (" + n.get(0) + ")";
        }
        Set<UUID> to = new LinkedHashSet<>(members(ctx, List.of(ExamRole.EXAM_HEAD, ExamRole.EXAM_COORDINATOR)));
        to.remove(ctx.userId());
        if (to.isEmpty()) throw bad("There is no head or coordinator to tell", "NO_RECIPIENTS");
        String subject = "Help: " + label(cat) + where;
        UUID id = save(ctx.collegeId(), null, "HELP", ctx.userId(), ctx.fullName(), ctx.role().label(), subject, text, cat, null, r.paperId(), r.labId(), r.studentId(), to);
        audit.log(ctx.collegeId(), ctx.userId(), ctx.fullName(), "EXAM_HELP_ASKED", "EXAM_MESSAGE", id, subject, null);
        return new Sent(id, to.size());
    }

    /** The head asks whoever is on duty in the student's lab to go and look at the student. */
    @Transactional
    public Sent askToCheck(ExamContext ctx, UUID paperId, UUID studentId, String note) {
        ctx.require(ctx.role().canRunExams(), "Only the examination head or a coordinator can ask an invigilator to check");
        List<Map<String, Object>> seat = jdbc.queryForList("""
                select sd.lab_id, l.name lab, sd.seat_no, s.first_name, s.last_name, s.roll_number, p.starts_at, p.ends_at, sub.code
                  from campus_exam_seats sd join campus_exam_labs l on l.id = sd.lab_id join college_students s on s.id = sd.student_id
                  join campus_exam_papers p on p.id = sd.paper_id join campus_exam_subjects sub on sub.id = p.subject_id
                 where sd.paper_id = ? and sd.student_id = ? and p.college_id = ?""", paperId.toString(), studentId.toString(), ctx.collegeId().toString());
        if (seat.isEmpty()) throw new DomainException("This student has no seat in a lab, so nobody can be asked to check", HttpStatus.CONFLICT, "NO_SEAT");
        Map<String, Object> s = seat.get(0);
        Set<UUID> to = new LinkedHashSet<>();
        jdbc.query("""
                select m.user_id from campus_exam_duties d join campus_exam_members m on m.id = d.member_id
                 where d.lab_id = ? and m.status = 'ACTIVE' and d.starts_at <= ? and d.ends_at >= ?""",
                rs -> { to.add(UUID.fromString(rs.getString(1))); }, s.get("lab_id"), Timestamp.from(Instant.now()), Timestamp.from(Instant.now()));
        to.remove(ctx.userId());
        if (to.isEmpty()) throw new DomainException("Nobody is on duty in " + s.get("lab") + " right now", HttpStatus.CONFLICT, "NO_INVIGILATOR");
        String name = ((String) s.get("first_name") + " " + (s.get("last_name") == null ? "" : s.get("last_name"))).trim();
        String subject = "Please check " + name + " (" + s.get("lab") + ", seat " + s.get("seat_no") + ")";
        String body = name + ", roll no. " + s.get("roll_number") + ", is writing " + s.get("code") + " at seat " + s.get("seat_no") + " in " + s.get("lab") + "." + (note == null || note.isBlank() ? "" : "\n" + note.trim());
        UUID id = save(ctx.collegeId(), null, "CHECK", ctx.userId(), ctx.fullName(), ctx.role().label(), subject, body, null, null, paperId, UUID.fromString((String) s.get("lab_id")), studentId, to);
        audit.log(ctx.collegeId(), ctx.userId(), ctx.fullName(), "EXAM_CHECK_ASKED", "EXAM_MESSAGE", id, subject, null);
        return new Sent(id, to.size());
    }

    @Transactional
    public Sent reply(ExamContext ctx, UUID messageId, String text) {
        String body = clean(text, 4000, "Write the reply");
        Map<String, Object> m = one(ctx, messageId);
        UUID thread = UUID.fromString((String) m.get("thread_id"));
        requireParticipant(ctx, thread);
        Set<UUID> to = new LinkedHashSet<>();
        jdbc.query("select sender_user_id from campus_exam_messages where thread_id = ? and sender_user_id is not null", rs -> { to.add(UUID.fromString(rs.getString(1))); }, thread.toString());
        jdbc.query("select r.user_id from campus_exam_message_recipients r join campus_exam_messages x on x.id = r.message_id where x.thread_id = ? and x.id = ?",
                rs -> { to.add(UUID.fromString(rs.getString(1))); }, thread.toString(), thread.toString());
        to.remove(ctx.userId());
        if (!ctx.role().canRunExams()) { // the others answer the head and the coordinators only
            Set<UUID> allowed = new HashSet<>(members(ctx, List.of(ExamRole.EXAM_HEAD, ExamRole.EXAM_COORDINATOR)));
            to.retainAll(allowed);
        }
        if (to.isEmpty()) throw bad("There is nobody to answer", "NO_RECIPIENTS");
        String subject = (String) jdbc.queryForObject("select subject from campus_exam_messages where id = ?", String.class, thread.toString());
        UUID id = save(ctx.collegeId(), thread, "MESSAGE", ctx.userId(), ctx.fullName(), ctx.role().label(), subject.startsWith("Re: ") ? subject : "Re: " + subject, body, null, null, null, null, null, to);
        return new Sent(id, to.size());
    }

    /** From the portal itself (duty given, and so on). */
    @Transactional
    public void alert(UUID collegeId, Collection<UUID> to, String subject, String body, UUID labId) {
        Set<UUID> set = new LinkedHashSet<>(to);
        if (set.isEmpty()) return;
        save(collegeId, null, "ALERT", null, "Examination portal", null, subject, body, null, null, null, labId, null, set);
    }

    // ------------------------------------------------------------------ reading
    @Transactional(readOnly = true)
    public List<Row> inbox(ExamContext ctx, String box, boolean unreadOnly) {
        boolean sent = "sent".equalsIgnoreCase(box);
        String u = ctx.userId().toString();
        String sql = sent
                ? """
                  select m.id, m.thread_id, m.kind, m.subject, m.body, m.sender_name, m.sender_role, m.category, m.cycle_id, m.paper_id, m.lab_id, m.student_id, m.created_at, 1 as is_read,
                         (select count(*) from campus_exam_messages x where x.thread_id = m.thread_id and x.id <> m.thread_id) replies, 1 as mine
                    from campus_exam_messages m where m.college_id = ? and m.sender_user_id = ? and m.id = m.thread_id order by m.created_at desc limit 200"""
                : """
                  select m.id, m.thread_id, m.kind, m.subject, m.body, m.sender_name, m.sender_role, m.category, m.cycle_id, m.paper_id, m.lab_id, m.student_id, m.created_at,
                         (r.read_at is not null) as is_read, (select count(*) from campus_exam_messages x where x.thread_id = m.thread_id and x.id <> m.thread_id) replies, 0 as mine
                    from campus_exam_messages m join campus_exam_message_recipients r on r.message_id = m.id
                   where m.college_id = ? and r.user_id = ?""" + (unreadOnly ? " and r.read_at is null" : "") + " order by m.created_at desc limit 200";
        return jdbc.query(sql, (rs, i) -> new Row(UUID.fromString(rs.getString(1)), UUID.fromString(rs.getString(2)), rs.getString(3), rs.getString(4), rs.getString(5), rs.getString(6), rs.getString(7), rs.getString(8),
                uuid(rs.getString(9)), uuid(rs.getString(10)), uuid(rs.getString(11)), uuid(rs.getString(12)), rs.getTimestamp(13).toInstant(), rs.getBoolean(14), rs.getInt(15), rs.getBoolean(16)),
                ctx.collegeId().toString(), u);
    }

    /** The whole talk, oldest first; opening it marks everything in it as read for this person. */
    @Transactional
    public Talk thread(ExamContext ctx, UUID threadId) {
        requireParticipant(ctx, threadId);
        List<Item> items = jdbc.query("select id, sender_name, sender_role, body, created_at, sender_user_id, kind from campus_exam_messages where thread_id = ? and college_id = ? order by created_at, id",
                (rs, i) -> new Item(UUID.fromString(rs.getString(1)), rs.getString(2), rs.getString(3), rs.getString(4), rs.getTimestamp(5).toInstant(), ctx.userId().toString().equals(rs.getString(6)), rs.getString(7)),
                threadId.toString(), ctx.collegeId().toString());
        if (items.isEmpty()) throw notFound();
        jdbc.update("update campus_exam_message_recipients r join campus_exam_messages m on m.id = r.message_id set r.read_at = utc_timestamp() where m.thread_id = ? and r.user_id = ? and r.read_at is null",
                threadId.toString(), ctx.userId().toString());
        String[] head = jdbc.queryForObject("select subject, kind from campus_exam_messages where id = ?", (rs, i) -> new String[]{rs.getString(1), rs.getString(2)}, threadId.toString());
        return new Talk(threadId, head[0], head[1], items);
    }

    @Transactional(readOnly = true)
    public long unread(ExamContext ctx) {
        Long n = jdbc.queryForObject("select count(*) from campus_exam_message_recipients r join campus_exam_messages m on m.id = r.message_id where r.user_id = ? and m.college_id = ? and r.read_at is null",
                Long.class, ctx.userId().toString(), ctx.collegeId().toString());
        return n == null ? 0 : n;
    }

    @Transactional
    public long readAll(ExamContext ctx) {
        return jdbc.update("update campus_exam_message_recipients r join campus_exam_messages m on m.id = r.message_id set r.read_at = utc_timestamp() where r.user_id = ? and m.college_id = ? and r.read_at is null",
                ctx.userId().toString(), ctx.collegeId().toString());
    }

    // ------------------------------------------------------------------ helpers
    private UUID save(UUID college, UUID thread, String kind, UUID senderUser, String senderName, String senderRole, String subject, String body, String category, UUID cycle, UUID paper, UUID lab, UUID student, Set<UUID> to) {
        UUID id = UUID.randomUUID();
        UUID th = thread == null ? id : thread;
        jdbc.update("insert into campus_exam_messages (id, college_id, thread_id, kind, sender_user_id, sender_name, sender_role, subject, body, category, cycle_id, paper_id, lab_id, student_id) values (?,?,?,?,?,?,?,?,?,?,?,?,?,?)",
                id.toString(), college.toString(), th.toString(), kind, senderUser == null ? null : senderUser.toString(), senderName, senderRole, subject, body, category,
                cycle == null ? null : cycle.toString(), paper == null ? null : paper.toString(), lab == null ? null : lab.toString(), student == null ? null : student.toString());
        jdbc.batchUpdate("insert into campus_exam_message_recipients (message_id, user_id) values (?, ?)", to.stream().map(u -> new Object[]{id.toString(), u.toString()}).toList());
        jdbc.batchUpdate("insert into notifications (id, user_id, type, message, is_read) values (?, ?, ?, ?, 0)",
                to.stream().map(u -> new Object[]{UUID.randomUUID().toString(), u.toString(), TYPE, ("ALERT".equals(kind) ? "" : senderName + ": ") + subject}).toList());
        push.toUserIds(to.stream().map(UUID::toString).toList());
        return id;
    }

    private List<UUID> members(ExamContext ctx, List<ExamRole> roles) {
        String sql = "select user_id from campus_exam_members where college_id = ? and status = 'ACTIVE'";
        List<Object> a = new ArrayList<>(List.of(ctx.collegeId().toString()));
        if (roles != null) { sql += " and role in (" + String.join(",", Collections.nCopies(roles.size(), "?")) + ")"; roles.forEach(x -> a.add(x.name())); }
        return jdbc.query(sql, (rs, i) -> UUID.fromString(rs.getString(1)), a.toArray());
    }

    private Map<String, Object> one(ExamContext ctx, UUID id) {
        List<Map<String, Object>> l = jdbc.queryForList("select thread_id from campus_exam_messages where id = ? and college_id = ?", id.toString(), ctx.collegeId().toString());
        if (l.isEmpty()) throw notFound();
        return l.get(0);
    }

    private void requireParticipant(ExamContext ctx, UUID threadId) {
        Long n = jdbc.queryForObject("""
                select count(*) from campus_exam_messages m where m.thread_id = ? and m.college_id = ?
                   and (m.sender_user_id = ? or exists (select 1 from campus_exam_message_recipients r where r.message_id = m.id and r.user_id = ?))""",
                Long.class, threadId.toString(), ctx.collegeId().toString(), ctx.userId().toString(), ctx.userId().toString());
        if (n == null || n == 0) throw notFound();
    }

    private static String label(String cat) {
        return switch (cat) {
            case "NETWORK" -> "network or internet problem";
            case "POWER" -> "power or computer problem";
            case "STUDENT" -> "a student needs help";
            case "MALPRACTICE" -> "suspected malpractice";
            case "PAPER" -> "problem with the paper";
            default -> "other problem";
        };
    }

    private static String clean(String s, int max, String missing) {
        String t = s == null ? "" : s.trim();
        if (t.isEmpty()) throw bad(missing, "REQUIRED");
        if (t.length() > max) throw bad("That is too long (" + max + " characters at most)", "TOO_LONG");
        return t;
    }

    private static UUID uuid(String s) { return s == null ? null : UUID.fromString(s); }
    private static DomainException bad(String m, String code) { return new DomainException(m, HttpStatus.BAD_REQUEST, code); }
    private static DomainException notFound() { return new DomainException("Not found", HttpStatus.NOT_FOUND, "NOT_FOUND"); }
}
