package com.proveyu.exam.application;

import com.proveyu.college.application.AuditService;
import com.proveyu.exam.security.ExamContext;
import com.proveyu.shared.error.DomainException;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.*;

/**
 * Invigilator duty: who sits in which lab during which time window (a shift), the roll call the invigilator takes, and the list of what to watch. Invigilators do not
 * proctor live; they are the people in the room, who call the roll, help students, and tell the head when something is wrong (see {@link ExamMessageService}).
 */
@Service
@RequiredArgsConstructor
public class ExamDutyService {
    static final int MAX_PER_LAB = 4;
    /** The roll may be taken from this long before the shift starts until this long after it ends. */
    private static final Duration GRACE = Duration.ofMinutes(30);
    private final JdbcTemplate jdbc;
    private final AuditService audit;
    private final ExamMessageService messages;

    public record DutyRow(UUID id, UUID labId, String labName, UUID memberId, String memberName, String roleLabel, Instant startsAt, Instant endsAt, String note) {}
    public record AssignRequest(UUID labId, List<UUID> memberIds, Instant startsAt, Instant endsAt, String note) {}
    public record CopyRequest(Instant fromStart, Instant fromEnd, Instant toStart, Instant toEnd) {}
    public record CopyResult(int copied, int skipped, List<String> reasons) {}
    public record DutyPaper(UUID paperId, String code, String subject, Instant startsAt, Instant endsAt, long seated) {}
    public record MyDuty(UUID id, UUID labId, String labName, Instant startsAt, Instant endsAt, String note, String state, List<String> withYou, List<DutyPaper> papers) {}
    public record RollRow(UUID paperId, String code, UUID studentId, String studentName, String rollNumber, int seatNo, String roll, String attempt) {}
    public record Roll(UUID dutyId, String labName, Instant startsAt, Instant endsAt, boolean open, List<RollRow> rows) {}
    public record MarkRequest(UUID paperId, UUID studentId, String status) {}

    // ------------------------------------------------------------------ the duty chart (head, coordinator; the others see their own)
    @Transactional(readOnly = true)
    public List<DutyRow> list(ExamContext ctx, Instant from, Instant to, UUID labId) {
        boolean all = ctx.role().canRunExams() || ctx.role() == com.proveyu.exam.domain.ExamRole.DEAN;
        StringBuilder sql = new StringBuilder("""
                select d.id, d.lab_id, l.name, d.member_id, u.full_name, m.role, d.starts_at, d.ends_at, d.note
                  from campus_exam_duties d join campus_exam_labs l on l.id = d.lab_id join campus_exam_members m on m.id = d.member_id join users u on u.id = m.user_id
                 where d.college_id = ? and d.ends_at >= ? and d.starts_at <= ?""");
        List<Object> a = new ArrayList<>(List.of(ctx.collegeId().toString(), Timestamp.from(from == null ? Instant.now().minusSeconds(86_400) : from), Timestamp.from(to == null ? Instant.now().plusSeconds(86_400L * 30) : to)));
        if (labId != null) { sql.append(" and d.lab_id = ?"); a.add(labId.toString()); }
        if (!all) { sql.append(" and d.member_id = ?"); a.add(ctx.memberId().toString()); }
        sql.append(" order by d.starts_at, l.name, u.full_name limit 1000");
        return jdbc.query(sql.toString(), (rs, i) -> new DutyRow(UUID.fromString(rs.getString(1)), UUID.fromString(rs.getString(2)), rs.getString(3), UUID.fromString(rs.getString(4)), rs.getString(5),
                com.proveyu.exam.domain.ExamRole.valueOf(rs.getString(6)).label(), rs.getTimestamp(7).toInstant(), rs.getTimestamp(8).toInstant(), rs.getString(9)), a.toArray());
    }

    @Transactional
    public List<DutyRow> assign(ExamContext ctx, AssignRequest r0) {
        ctx.require(ctx.role().canRunExams(), "Only the examination head or a coordinator can give duty");
        AssignRequest r = new AssignRequest(r0.labId(), r0.memberIds(), r0.startsAt() == null ? null : r0.startsAt().truncatedTo(java.time.temporal.ChronoUnit.SECONDS), r0.endsAt() == null ? null : r0.endsAt().truncatedTo(java.time.temporal.ChronoUnit.SECONDS), r0.note());
        if (r.labId() == null || r.memberIds() == null || r.memberIds().isEmpty() || r.startsAt() == null || r.endsAt() == null) throw bad("Choose the lab, the people and the time", "REQUIRED");
        if (!r.endsAt().isAfter(r.startsAt()) || Duration.between(r.startsAt(), r.endsAt()).compareTo(Duration.ofMinutes(5)) < 0) throw bad("The duty must last at least 5 minutes", "INVALID_WINDOW");
        if (Duration.between(r.startsAt(), r.endsAt()).compareTo(Duration.ofHours(24)) > 0) throw bad("A duty can last 24 hours at most", "INVALID_WINDOW");
        String lab = lab(ctx, r.labId());
        Set<UUID> people = new LinkedHashSet<>(r.memberIds());
        // one to four people in a lab at any time
        long overlapping = distinctOverlapping(r.labId(), r.startsAt(), r.endsAt(), people);
        if (overlapping + people.size() > MAX_PER_LAB) throw new DomainException(lab + " can have " + MAX_PER_LAB + " people on duty at a time; " + overlapping + " already " + (overlapping == 1 ? "is" : "are") + " on duty then", HttpStatus.CONFLICT, "TOO_MANY_ON_DUTY");
        List<DutyRow> added = new ArrayList<>();
        List<UUID> told = new ArrayList<>();
        for (UUID member : people) {
            String[] who = member(ctx, member);
            String clash = clash(member, r.labId(), r.startsAt(), r.endsAt());
            if (clash != null) throw new DomainException(who[0] + " is already on duty in " + clash + " at that time", HttpStatus.CONFLICT, "DUTY_CLASH");
            UUID id = UUID.randomUUID();
            int n = jdbc.update("insert ignore into campus_exam_duties (id, college_id, lab_id, member_id, starts_at, ends_at, note, created_by) values (?,?,?,?,?,?,?,?)",
                    id.toString(), ctx.collegeId().toString(), r.labId().toString(), member.toString(), Timestamp.from(r.startsAt()), Timestamp.from(r.endsAt()), r.note() == null || r.note().isBlank() ? null : r.note().trim(), ctx.userId().toString());
            if (n == 0) continue; // the same duty already exists
            told.add(UUID.fromString(who[1]));
            added.add(new DutyRow(id, r.labId(), lab, member, who[0], who[2], r.startsAt(), r.endsAt(), r.note()));
        }
        if (!added.isEmpty()) {
            messages.alert(ctx.collegeId(), told, "You are on duty in " + lab, "Duty in " + lab + " from " + r.startsAt() + " to " + r.endsAt() + ". Open My duty to call the roll and to ask for help.", r.labId());
            audit.log(ctx.collegeId(), ctx.userId(), ctx.fullName(), "EXAM_DUTY_ASSIGNED", "EXAM_LAB", r.labId(), "Gave duty in " + lab + " to " + added.size() + " people", null);
        }
        return added;
    }

    @Transactional
    public void remove(ExamContext ctx, UUID dutyId) {
        ctx.require(ctx.role().canRunExams(), "Only the examination head or a coordinator can change duty");
        List<Map<String, Object>> d = jdbc.queryForList("""
                select d.lab_id, l.name lab, m.user_id from campus_exam_duties d join campus_exam_labs l on l.id = d.lab_id join campus_exam_members m on m.id = d.member_id
                 where d.id = ? and d.college_id = ?""", dutyId.toString(), ctx.collegeId().toString());
        if (d.isEmpty()) throw notFound();
        jdbc.update("delete from campus_exam_duties where id = ?", dutyId.toString());
        messages.alert(ctx.collegeId(), List.of(UUID.fromString((String) d.get(0).get("user_id"))), "Your duty in " + d.get(0).get("lab") + " was cancelled", "The examination department took you off the duty in " + d.get(0).get("lab") + ".", null);
        audit.log(ctx.collegeId(), ctx.userId(), ctx.fullName(), "EXAM_DUTY_REMOVED", "EXAM_LAB", UUID.fromString((String) d.get(0).get("lab_id")), "Removed a duty in " + d.get(0).get("lab"), null);
    }

    /** "Same as the previous shift": every duty of the old window is repeated in the new one. Someone who would clash is skipped and listed. */
    @Transactional
    public CopyResult copy(ExamContext ctx, CopyRequest r0) {
        ctx.require(ctx.role().canRunExams(), "Only the examination head or a coordinator can give duty");
        var sec = java.time.temporal.ChronoUnit.SECONDS;
        CopyRequest r = new CopyRequest(r0.fromStart() == null ? null : r0.fromStart().truncatedTo(sec), r0.fromEnd() == null ? null : r0.fromEnd().truncatedTo(sec), r0.toStart() == null ? null : r0.toStart().truncatedTo(sec), r0.toEnd() == null ? null : r0.toEnd().truncatedTo(sec));
        if (r.fromStart() == null || r.fromEnd() == null || r.toStart() == null || r.toEnd() == null) throw bad("Give the old and the new time", "REQUIRED");
        List<Map<String, Object>> old = jdbc.queryForList("select lab_id, member_id, note from campus_exam_duties where college_id = ? and starts_at = ? and ends_at = ?",
                ctx.collegeId().toString(), Timestamp.from(r.fromStart()), Timestamp.from(r.fromEnd()));
        if (old.isEmpty()) throw new DomainException("There is no duty in the old time to copy", HttpStatus.NOT_FOUND, "NOTHING_TO_COPY");
        int copied = 0, skipped = 0; List<String> why = new ArrayList<>();
        for (Map<String, Object> o : old) {
            UUID lab = UUID.fromString((String) o.get("lab_id")), member = UUID.fromString((String) o.get("member_id"));
            try {
                List<DutyRow> done = assign(ctx, new AssignRequest(lab, List.of(member), r.toStart(), r.toEnd(), (String) o.get("note")));
                if (done.isEmpty()) { skipped++; why.add("Already on duty"); } else copied++;
            } catch (DomainException e) { skipped++; why.add(e.getMessage()); }
        }
        return new CopyResult(copied, skipped, why);
    }

    // ------------------------------------------------------------------ my duty
    @Transactional(readOnly = true)
    public List<MyDuty> mine(ExamContext ctx) {
        Instant now = Instant.now();
        List<DutyRow> mine = jdbc.query("""
                select d.id, d.lab_id, l.name, d.member_id, u.full_name, m.role, d.starts_at, d.ends_at, d.note
                  from campus_exam_duties d join campus_exam_labs l on l.id = d.lab_id join campus_exam_members m on m.id = d.member_id join users u on u.id = m.user_id
                 where d.member_id = ? and d.ends_at >= ? order by d.starts_at limit 100""",
                (rs, i) -> new DutyRow(UUID.fromString(rs.getString(1)), UUID.fromString(rs.getString(2)), rs.getString(3), UUID.fromString(rs.getString(4)), rs.getString(5), "", rs.getTimestamp(7).toInstant(), rs.getTimestamp(8).toInstant(), rs.getString(9)),
                ctx.memberId().toString(), Timestamp.from(now.minus(Duration.ofHours(12))));
        List<MyDuty> out = new ArrayList<>();
        for (DutyRow d : mine) {
            List<String> with = jdbc.queryForList("""
                    select u.full_name from campus_exam_duties x join campus_exam_members m on m.id = x.member_id join users u on u.id = m.user_id
                     where x.lab_id = ? and x.member_id <> ? and x.starts_at < ? and x.ends_at > ? order by u.full_name""", String.class,
                    d.labId().toString(), ctx.memberId().toString(), Timestamp.from(d.endsAt()), Timestamp.from(d.startsAt()));
            String state = now.isBefore(d.startsAt()) ? "UPCOMING" : now.isAfter(d.endsAt()) ? "DONE" : "NOW";
            out.add(new MyDuty(d.id(), d.labId(), d.labName(), d.startsAt(), d.endsAt(), d.note(), state, with, papers(d)));
        }
        return out;
    }

    private List<DutyPaper> papers(DutyRow d) {
        return jdbc.query("""
                select p.id, sub.code, sub.name, p.starts_at, p.ends_at, count(*)
                  from campus_exam_seats sd join campus_exam_papers p on p.id = sd.paper_id join campus_exam_subjects sub on sub.id = p.subject_id
                 where sd.lab_id = ? and p.starts_at < ? and p.ends_at > ? group by p.id, sub.code, sub.name, p.starts_at, p.ends_at order by p.starts_at""",
                (rs, i) -> new DutyPaper(UUID.fromString(rs.getString(1)), rs.getString(2), rs.getString(3), rs.getTimestamp(4).toInstant(), rs.getTimestamp(5).toInstant(), rs.getLong(6)),
                d.labId().toString(), Timestamp.from(d.endsAt()), Timestamp.from(d.startsAt()));
    }

    // ------------------------------------------------------------------ roll call
    @Transactional(readOnly = true)
    public Roll roll(ExamContext ctx, UUID dutyId) {
        DutyRow d = duty(ctx, dutyId);
        Instant now = Instant.now();
        List<RollRow> rows = jdbc.query("""
                select p.id, sub.code, s.id, s.first_name, s.last_name, s.roll_number, sd.seat_no, rc.status,
                       case when a.id is null then 'NOT_STARTED' when a.submitted_at is not null then 'SUBMITTED' else 'WRITING' end
                  from campus_exam_seats sd join campus_exam_papers p on p.id = sd.paper_id join campus_exam_subjects sub on sub.id = p.subject_id
                  join college_students s on s.id = sd.student_id
                  left join campus_exam_rollcall rc on rc.paper_id = sd.paper_id and rc.student_id = sd.student_id
                  left join prep_attempts a on a.test_id = p.test_id and a.user_id = s.user_id
                 where sd.lab_id = ? and p.starts_at < ? and p.ends_at > ? order by p.starts_at, sd.seat_no""",
                (rs, i) -> new RollRow(UUID.fromString(rs.getString(1)), rs.getString(2), UUID.fromString(rs.getString(3)), (rs.getString(4) + " " + (rs.getString(5) == null ? "" : rs.getString(5))).trim(), rs.getString(6),
                        rs.getInt(7), rs.getString(8), rs.getString(9)),
                d.labId().toString(), Timestamp.from(d.endsAt()), Timestamp.from(d.startsAt()));
        return new Roll(d.id(), d.labName(), d.startsAt(), d.endsAt(), open(d, now), rows);
    }

    @Transactional
    public void mark(ExamContext ctx, UUID dutyId, MarkRequest r) {
        DutyRow d = duty(ctx, dutyId);
        if (!open(d, Instant.now()) && !ctx.role().canRunExams()) throw new DomainException("The roll can be taken from 30 minutes before the duty until 30 minutes after it", HttpStatus.CONFLICT, "DUTY_NOT_OPEN");
        if (r.paperId() == null || r.studentId() == null || r.status() == null || !(r.status().equals("PRESENT") || r.status().equals("ABSENT") || r.status().equals("CLEAR"))) throw bad("Choose the student and present or absent", "INVALID");
        Long seat = jdbc.queryForObject("select count(*) from campus_exam_seats where paper_id = ? and student_id = ? and lab_id = ?", Long.class, r.paperId().toString(), r.studentId().toString(), d.labId().toString());
        if (seat == null || seat == 0) throw new DomainException("This student is not seated in " + d.labName() + " for that paper", HttpStatus.CONFLICT, "NOT_SEATED_HERE");
        if (r.status().equals("CLEAR")) jdbc.update("delete from campus_exam_rollcall where paper_id = ? and student_id = ?", r.paperId().toString(), r.studentId().toString());
        else jdbc.update("insert into campus_exam_rollcall (paper_id, student_id, status, marked_by) values (?,?,?,?) on duplicate key update status = values(status), marked_by = values(marked_by), marked_at = utc_timestamp()",
                r.paperId().toString(), r.studentId().toString(), r.status(), ctx.userId().toString());
    }

    // ------------------------------------------------------------------ helpers
    private DutyRow duty(ExamContext ctx, UUID id) {
        List<DutyRow> l = jdbc.query("""
                select d.id, d.lab_id, l.name, d.member_id, u.full_name, m.role, d.starts_at, d.ends_at, d.note
                  from campus_exam_duties d join campus_exam_labs l on l.id = d.lab_id join campus_exam_members m on m.id = d.member_id join users u on u.id = m.user_id
                 where d.id = ? and d.college_id = ?""",
                (rs, i) -> new DutyRow(UUID.fromString(rs.getString(1)), UUID.fromString(rs.getString(2)), rs.getString(3), UUID.fromString(rs.getString(4)), rs.getString(5), "", rs.getTimestamp(7).toInstant(), rs.getTimestamp(8).toInstant(), rs.getString(9)),
                id.toString(), ctx.collegeId().toString());
        if (l.isEmpty()) throw notFound();
        DutyRow d = l.get(0);
        if (!ctx.role().canRunExams() && !d.memberId().equals(ctx.memberId())) throw notFound(); // somebody else's duty does not exist for this person
        return d;
    }

    private static boolean open(DutyRow d, Instant now) { return !now.isBefore(d.startsAt().minus(GRACE)) && !now.isAfter(d.endsAt().plus(GRACE)); }

    private String lab(ExamContext ctx, UUID id) {
        List<String> n = jdbc.queryForList("select name from campus_exam_labs where id = ? and college_id = ?", String.class, id.toString(), ctx.collegeId().toString());
        if (n.isEmpty()) throw new DomainException("That lab does not exist", HttpStatus.NOT_FOUND, "NOT_FOUND");
        return n.get(0);
    }

    /** name, user id, role label */
    private String[] member(ExamContext ctx, UUID id) {
        List<String[]> l = jdbc.query("select u.full_name, m.user_id, m.role from campus_exam_members m join users u on u.id = m.user_id where m.id = ? and m.college_id = ? and m.status = 'ACTIVE'",
                (rs, i) -> new String[]{rs.getString(1), rs.getString(2), com.proveyu.exam.domain.ExamRole.valueOf(rs.getString(3)).label()}, id.toString(), ctx.collegeId().toString());
        if (l.isEmpty()) throw new DomainException("That person is not an active member of the examination staff", HttpStatus.NOT_FOUND, "NOT_FOUND");
        return l.get(0);
    }

    private long distinctOverlapping(UUID lab, Instant from, Instant to, Set<UUID> except) {
        Long n = jdbc.queryForObject("select count(distinct member_id) from campus_exam_duties where lab_id = ? and starts_at < ? and ends_at > ?", Long.class, lab.toString(), Timestamp.from(to), Timestamp.from(from));
        long already = n == null ? 0 : n;
        long same = except.isEmpty() ? 0 : jdbc.queryForObject("select count(distinct member_id) from campus_exam_duties where lab_id = ? and starts_at < ? and ends_at > ? and member_id in (" + String.join(",", Collections.nCopies(except.size(), "?")) + ")",
                Long.class, concat(lab.toString(), Timestamp.from(to), Timestamp.from(from), except.stream().map(UUID::toString).toArray()));
        return already - same;
    }

    /** The lab the person is already in at that time (another lab), or null. */
    private String clash(UUID member, UUID lab, Instant from, Instant to) {
        List<String> l = jdbc.queryForList("select l.name from campus_exam_duties d join campus_exam_labs l on l.id = d.lab_id where d.member_id = ? and d.lab_id <> ? and d.starts_at < ? and d.ends_at > ? limit 1",
                String.class, member.toString(), lab.toString(), Timestamp.from(to), Timestamp.from(from));
        return l.isEmpty() ? null : l.get(0);
    }

    private static Object[] concat(Object a, Object b, Object c, Object[] rest) {
        Object[] o = new Object[3 + rest.length]; o[0] = a; o[1] = b; o[2] = c; System.arraycopy(rest, 0, o, 3, rest.length); return o;
    }

    private static DomainException bad(String m, String code) { return new DomainException(m, HttpStatus.BAD_REQUEST, code); }
    private static DomainException notFound() { return new DomainException("Not found", HttpStatus.NOT_FOUND, "NOT_FOUND"); }
}
