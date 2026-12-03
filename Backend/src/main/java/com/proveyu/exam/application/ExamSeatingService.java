package com.proveyu.exam.application;

import com.proveyu.college.application.AuditService;
import com.proveyu.exam.domain.ExamModel.*;
import com.proveyu.exam.security.ExamContext;
import com.proveyu.notification.application.NotificationPush;
import com.proveyu.shared.error.DomainException;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * Labs and seats. A lab has a number of seats; a published paper's students are seated in the labs chosen for it, in roll number order. A seat of a lab is used by
 * one paper at a time (papers whose exam windows overlap never share a seat). The seats are told to the students when the examination team sends them.
 */
@Service
@RequiredArgsConstructor
public class ExamSeatingService {
    private static final DateTimeFormatter WHEN = DateTimeFormatter.ofPattern("EEE d MMM, h:mm a").withZone(ZoneId.of("Asia/Kolkata"));

    private final JdbcTemplate jdbc;
    private final ExamCycleService cycles;
    private final NotificationPush push;
    private final AuditService audit;

    private record Paper(UUID id, UUID cycleId, String code, String name, Instant startsAt, Instant endsAt, Instant sentAt, String cycleName) {}

    // ------------------------------------------------------------------ labs
    @Transactional(readOnly = true)
    public List<LabView> labs(ExamContext ctx) {
        return jdbc.query("select id, name, capacity from campus_exam_labs where college_id = ? order by name", (rs, i) -> new LabView(UUID.fromString(rs.getString(1)), rs.getString(2), rs.getInt(3)), ctx.collegeId().toString());
    }

    @Transactional
    public LabView createLab(ExamContext ctx, LabRequest r) {
        ctx.require(ctx.role().canSetup(), "Only the examination head or coordinator can add labs");
        UUID id = UUID.randomUUID();
        try {
            jdbc.update("insert into campus_exam_labs (id, college_id, name, capacity) values (?,?,?,?)", id.toString(), ctx.collegeId().toString(), r.name().trim(), r.capacity());
        } catch (DuplicateKeyException e) {
            throw new DomainException("A lab called \"" + r.name().trim() + "\" already exists", HttpStatus.CONFLICT, "LAB_EXISTS");
        }
        return new LabView(id, r.name().trim(), r.capacity());
    }

    @Transactional
    public LabView updateLab(ExamContext ctx, UUID id, LabRequest r) {
        ctx.require(ctx.role().canSetup(), "Only the examination head or coordinator can change labs");
        ownLab(ctx, id);
        long maxSeat = count("select coalesce(max(seat_no), 0) from campus_exam_seats where lab_id = ?", id.toString());
        if (r.capacity() < maxSeat) throw new DomainException("Seat " + maxSeat + " of this lab is already given to a student, so it cannot have fewer than " + maxSeat + " seats", HttpStatus.CONFLICT, "LAB_IN_USE");
        try {
            jdbc.update("update campus_exam_labs set name = ?, capacity = ? where id = ? and college_id = ?", r.name().trim(), r.capacity(), id.toString(), ctx.collegeId().toString());
        } catch (DuplicateKeyException e) {
            throw new DomainException("A lab called \"" + r.name().trim() + "\" already exists", HttpStatus.CONFLICT, "LAB_EXISTS");
        }
        return new LabView(id, r.name().trim(), r.capacity());
    }

    @Transactional
    public void deleteLab(ExamContext ctx, UUID id) {
        ctx.require(ctx.role().canSetup(), "Only the examination head or coordinator can delete labs");
        ownLab(ctx, id);
        if (count("select count(*) from campus_exam_seats where lab_id = ?", id.toString()) > 0) throw new DomainException("Students are seated in this lab. Clear the seating of those papers first.", HttpStatus.CONFLICT, "LAB_IN_USE");
        jdbc.update("delete from campus_exam_labs where id = ? and college_id = ?", id.toString(), ctx.collegeId().toString());
    }

    // ------------------------------------------------------------------ seating of a paper
    @Transactional(readOnly = true)
    public SeatingView seating(ExamContext ctx, UUID paperId) {
        Paper p = paper(ctx, paperId);
        return view(ctx, p);
    }

    /**
     * Seats the students of the paper in the chosen labs, in roll number order. Students who already have a seat keep it unless {@code reshuffle}. The seats other papers
     * use at the same time are not given; if there are not enough free seats nothing is changed.
     */
    @Transactional
    public SeatingView arrange(ExamContext ctx, UUID paperId, List<UUID> labIds, boolean reshuffle) {
        ctx.require(ctx.role().canRunExams(), "Only the examination head or coordinator can arrange seats");
        Paper p = paper(ctx, paperId);
        Set<UUID> students = cycles.audienceOf(ctx.collegeId(), paperId);
        jdbc.update("delete from campus_exam_seats where paper_id = ? and student_id not in (select student_id from campus_exam_paper_students where paper_id = ?)", paperId.toString(), paperId.toString());
        if (reshuffle) jdbc.update("delete from campus_exam_seats where paper_id = ?", paperId.toString());
        Set<UUID> seated = new HashSet<>();
        jdbc.query("select student_id from campus_exam_seats where paper_id = ?", rs -> { seated.add(UUID.fromString(rs.getString(1))); }, paperId.toString());
        List<StudentLite> toSeat = new ArrayList<>();
        jdbc.query("select id, roll_number from college_students where college_id = ? and deleted_at is null and id in (" + ids(students) + ") order by roll_number",
                rs -> { UUID id = UUID.fromString(rs.getString(1)); if (!seated.contains(id)) toSeat.add(new StudentLite(id, rs.getString(2))); }, ctx.collegeId().toString());
        // free seats of each chosen lab, in the order the labs were given
        List<UUID> order = labIds.stream().distinct().toList();
        Map<UUID, Integer> capacity = new LinkedHashMap<>();
        for (UUID lab : order) {
            Integer cap = jdbc.query("select capacity from campus_exam_labs where id = ? and college_id = ?", rs -> rs.next() ? rs.getInt(1) : null, lab.toString(), ctx.collegeId().toString());
            if (cap == null) throw new DomainException("Lab not found", HttpStatus.NOT_FOUND, "NOT_FOUND");
            capacity.put(lab, cap);
        }
        Map<UUID, Set<Integer>> busy = new HashMap<>();
        jdbc.query("""
                select s.lab_id, s.seat_no from campus_exam_seats s join campus_exam_papers q on q.id = s.paper_id
                 where q.college_id = ? and q.id <> ? and q.starts_at < ? and q.ends_at > ?""", rs -> { busy.computeIfAbsent(UUID.fromString(rs.getString(1)), k -> new HashSet<>()).add(rs.getInt(2)); },
                ctx.collegeId().toString(), paperId.toString(), Timestamp.from(p.endsAt()), Timestamp.from(p.startsAt()));
        jdbc.query("select lab_id, seat_no from campus_exam_seats where paper_id = ?", rs -> { busy.computeIfAbsent(UUID.fromString(rs.getString(1)), k -> new HashSet<>()).add(rs.getInt(2)); }, paperId.toString());
        int freeSeats = 0;
        Map<UUID, List<Integer>> freeBy = new LinkedHashMap<>();
        for (Map.Entry<UUID, Integer> e : capacity.entrySet()) {
            List<Integer> f = new ArrayList<>();
            for (int n = 1; n <= e.getValue(); n++) if (!busy.getOrDefault(e.getKey(), Set.of()).contains(n)) f.add(n);
            freeBy.put(e.getKey(), f);
            freeSeats += f.size();
        }
        if (freeSeats < toSeat.size()) {
            throw new DomainException(toSeat.size() + " students need a seat but the chosen labs have only " + freeSeats + " free at this time. Choose another lab or add seats.", HttpStatus.CONFLICT, "NOT_ENOUGH_SEATS");
        }
        List<Object[]> batch = new ArrayList<>();
        Iterator<StudentLite> it = toSeat.iterator();
        List<UUID> labOrder = new ArrayList<>(freeBy.keySet());
        outer:
        for (UUID lab : labOrder) {
            for (int seat : freeBy.get(lab)) {
                if (!it.hasNext()) break outer;
                StudentLite s = it.next();
                batch.add(new Object[]{paperId.toString(), s.id().toString(), lab.toString(), seat});
            }
        }
        jdbc.batchUpdate("insert into campus_exam_seats (paper_id, student_id, lab_id, seat_no) values (?,?,?,?)", batch);
        audit.log(ctx.collegeId(), ctx.userId(), ctx.fullName(), "EXAM_SEATS_ARRANGED", "EXAM_PAPER", paperId, "Seated " + batch.size() + " students for " + p.code(), null);
        // seats that were already told: the ones given now are told too
        if (p.sentAt() != null) notifySeats(p, batch.stream().map(b -> UUID.fromString((String) b[1])).toList());
        return view(ctx, paper(ctx, paperId));
    }

    @Transactional
    public SeatingView clear(ExamContext ctx, UUID paperId) {
        ctx.require(ctx.role().canRunExams(), "Only the examination head or coordinator can clear the seating");
        Paper p = paper(ctx, paperId);
        if (p.sentAt() != null) throw new DomainException("The seats were already told to the students. Arrange them again instead of clearing.", HttpStatus.CONFLICT, "SEATS_SENT");
        jdbc.update("delete from campus_exam_seats where paper_id = ?", paperId.toString());
        return view(ctx, paper(ctx, paperId));
    }

    /** Tells every seated student their lab and seat (a notification each). */
    @Transactional
    public SeatingView send(ExamContext ctx, UUID paperId) {
        ctx.require(ctx.role().canRunExams(), "Only the examination head or coordinator can send the seats");
        Paper p = paper(ctx, paperId);
        List<UUID> seated = jdbc.query("select student_id from campus_exam_seats where paper_id = ?", (rs, i) -> UUID.fromString(rs.getString(1)), paperId.toString());
        if (seated.isEmpty()) throw new DomainException("No student has a seat yet. Arrange the seats first.", HttpStatus.CONFLICT, "NO_SEATS");
        jdbc.update("update campus_exam_papers set seats_sent_at = now() where id = ?", paperId.toString());
        notifySeats(p, seated);
        audit.log(ctx.collegeId(), ctx.userId(), ctx.fullName(), "EXAM_SEATS_SENT", "EXAM_PAPER", paperId, "Told " + seated.size() + " students their seats for " + p.code(), null);
        return view(ctx, paper(ctx, paperId));
    }

    @Transactional(readOnly = true)
    public byte[] export(ExamContext ctx, UUID paperId) {
        SeatingView v = view(ctx, paper(ctx, paperId));
        StringBuilder out = new StringBuilder("﻿Roll number,Name,Section,Lab,Seat\r\n");
        for (SeatRow r : v.students()) out.append(String.join(",", cell(r.rollNumber()), cell(r.name()), cell(r.sectionName()), cell(r.labName()), r.seatNo() == null ? "" : r.seatNo().toString())).append("\r\n");
        return out.toString().getBytes(StandardCharsets.UTF_8);
    }

    // ------------------------------------------------------------------ helpers
    private record StudentLite(UUID id, String roll) {}

    private SeatingView view(ExamContext ctx, Paper p) {
        Set<UUID> students = cycles.audienceOf(ctx.collegeId(), p.id());
        Map<UUID, Object[]> seats = new HashMap<>();
        jdbc.query("select s.student_id, s.lab_id, l.name, s.seat_no from campus_exam_seats s join campus_exam_labs l on l.id = s.lab_id where s.paper_id = ?", rs -> { seats.put(UUID.fromString(rs.getString(1)), new Object[]{UUID.fromString(rs.getString(2)), rs.getString(3), rs.getInt(4)}); }, p.id().toString());
        List<SeatRow> rows = new ArrayList<>();
        if (!students.isEmpty()) {
            jdbc.query("select s.id, s.roll_number, concat(s.first_name,' ',coalesce(s.last_name,'')), x.name from college_students s left join campus_exam_student_profile pr on pr.student_id = s.id left join campus_exam_sections x on x.id = pr.section_id where s.college_id = ? and s.deleted_at is null and s.id in ("
                    + ids(students) + ") order by s.roll_number", rs -> {
                UUID id = UUID.fromString(rs.getString(1));
                Object[] seat = seats.get(id);
                rows.add(new SeatRow(id, rs.getString(2), rs.getString(3).trim(), rs.getString(4), seat == null ? null : (UUID) seat[0], seat == null ? null : (String) seat[1], seat == null ? null : (Integer) seat[2]));
            }, ctx.collegeId().toString());
        }
        int seated = (int) rows.stream().filter(r -> r.seatNo() != null).count();
        return new SeatingView(p.id(), p.code(), p.name(), p.startsAt(), p.endsAt(), rows, labs(ctx), seated, rows.size() - seated, p.sentAt());
    }

    /** A published paper of this college that this member may arrange or see: the examination team and the dean (a published round only, since the students are fixed then). */
    private Paper paper(ExamContext ctx, UUID paperId) {
        ctx.require(ctx.role().canRunExams() || ctx.role() == com.proveyu.exam.domain.ExamRole.DEAN, "You cannot open the seating");
        List<Paper> f = jdbc.query("""
                select p.id, p.cycle_id, s.code, s.name, p.starts_at, p.ends_at, p.seats_sent_at, c.name, c.status from campus_exam_papers p join campus_exam_cycles c on c.id = p.cycle_id
                  join campus_exam_subjects s on s.id = p.subject_id where p.id = ? and p.college_id = ?""", (rs, i) -> {
            if (!"PUBLISHED".equals(rs.getString(9))) throw new DomainException("The seats are arranged after the exam round is published", HttpStatus.CONFLICT, "NOT_PUBLISHED");
            return new Paper(UUID.fromString(rs.getString(1)), UUID.fromString(rs.getString(2)), rs.getString(3), rs.getString(4), rs.getTimestamp(5).toInstant(), rs.getTimestamp(6).toInstant(),
                    rs.getTimestamp(7) == null ? null : rs.getTimestamp(7).toInstant(), rs.getString(8));
        }, paperId.toString(), ctx.collegeId().toString());
        if (f.isEmpty()) throw new DomainException("Paper not found", HttpStatus.NOT_FOUND, "NOT_FOUND");
        return f.get(0);
    }

    private void notifySeats(Paper p, Collection<UUID> studentIds) {
        List<Object[]> notes = new ArrayList<>();
        List<String> users = new ArrayList<>();
        for (UUID s : studentIds) {
            jdbc.query("select u.user_id, l.name, e.seat_no from campus_exam_seats e join campus_exam_labs l on l.id = e.lab_id join college_students u on u.id = e.student_id where e.paper_id = ? and e.student_id = ?", rs -> {
                if (rs.getString(1) == null) return;
                users.add(rs.getString(1));
                notes.add(new Object[]{UUID.randomUUID().toString(), rs.getString(1), "EXAM_SEAT", p.cycleName() + ": your seat for " + p.code() + " is " + rs.getString(2) + ", seat " + rs.getInt(3) + ". The exam is on " + WHEN.format(p.startsAt()) + "."});
            }, p.id().toString(), s.toString());
        }
        if (notes.isEmpty()) return;
        jdbc.batchUpdate("insert into notifications (id, user_id, type, message, is_read) values (?, ?, ?, ?, 0)", notes);
        push.toUserIds(users);
    }

    private void ownLab(ExamContext ctx, UUID id) {
        if (count("select count(*) from campus_exam_labs where id = ? and college_id = ?", id.toString(), ctx.collegeId().toString()) == 0) throw new DomainException("Lab not found", HttpStatus.NOT_FOUND, "NOT_FOUND");
    }

    private long count(String sql, Object... args) {
        Long n = jdbc.queryForObject(sql, Long.class, args);
        return n == null ? 0 : n;
    }

    /** UUIDs as a SQL list (nothing to escape: they are UUIDs); an empty set gives a list that matches nothing. */
    private static String ids(Collection<UUID> ids) {
        return ids.isEmpty() ? "'-'" : String.join(",", ids.stream().map(s -> "'" + s + "'").toList());
    }

    private static String cell(String v) {
        if (v == null) return "";
        String s = v.matches("^[=+\\-@].*") ? "'" + v : v;
        return s.contains(",") || s.contains("\"") ? "\"" + s.replace("\"", "\"\"") + "\"" : s;
    }
}
