package com.proveyu.exam.application;

import com.proveyu.exam.domain.ExamModel.LateView;
import com.proveyu.exam.security.ExamContext;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.DateTimeException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.*;

/** What needs doing today, for the examination home page: today's papers, marks still to lock, students without a section, papers waiting for approval, students missing from a round. */
@Service
@RequiredArgsConstructor
public class ExamHomeService {
    private final JdbcTemplate jdbc;
    private final ExamCycleService cycles;

    public record TodayPaper(UUID paperId, UUID cycleId, String cycleName, String code, String subject, Instant startsAt, Instant endsAt, long students, String state) {}
    public record MarksPending(UUID cycleId, String cycleName, int papers) {}
    public record Todo(List<TodayPaper> today, List<MarksPending> marksPending, long withoutSection, long waitingApproval, long draftRounds, List<LateView> late) {}

    @Transactional(readOnly = true)
    public Todo todo(ExamContext ctx, String tz) {
        ZoneId zone;
        try { zone = ZoneId.of(tz == null || tz.isBlank() ? "Asia/Kolkata" : tz); } catch (DateTimeException e) { zone = ZoneId.of("Asia/Kolkata"); }
        Instant now = Instant.now();
        Instant dayStart = LocalDate.now(zone).atStartOfDay(zone).toInstant(), dayEnd = dayStart.plusSeconds(86_400);
        String college = ctx.collegeId().toString();
        boolean all = ctx.role().seesAllDepartments() || ctx.departmentIds().isEmpty();
        String own = all ? "" : " and st.branch_id in (" + String.join(",", Collections.nCopies(ctx.departmentIds().size(), "?")) + ")";
        List<Object> ownArgs = new ArrayList<>();
        if (!all) ctx.departmentIds().forEach(d -> ownArgs.add(d.toString()));

        List<Object> a = new ArrayList<>(List.of(college, Timestamp.from(dayEnd), Timestamp.from(dayStart), Timestamp.from(now), Timestamp.from(now)));
        List<TodayPaper> today = new ArrayList<>();
        // papers of published rounds that run today (or are on right now); the head count is the department's own for an HOD
        jdbc.query("""
                select p.id, c.id, c.name, s.code, s.name, p.starts_at, p.ends_at,
                       (select count(*) from campus_exam_paper_students ps join college_students st on st.id = ps.student_id and st.deleted_at is null where ps.paper_id = p.id""" + own + """
                       )
                  from campus_exam_papers p join campus_exam_cycles c on c.id = p.cycle_id and c.status = 'PUBLISHED' join campus_exam_subjects s on s.id = p.subject_id
                 where p.college_id = ? and p.test_id is not null and ((p.starts_at < ? and p.ends_at > ?) or (p.starts_at <= ? and p.ends_at > ?))
                 order by p.starts_at, s.code""",
                rs -> {
                    Instant st = rs.getTimestamp(6).toInstant(), en = rs.getTimestamp(7).toInstant();
                    long n = rs.getLong(8);
                    if (n == 0 && !all) return;   // none of the department's students: not its exam
                    today.add(new TodayPaper(UUID.fromString(rs.getString(1)), UUID.fromString(rs.getString(2)), rs.getString(3), rs.getString(4), rs.getString(5), st, en, n,
                            now.isBefore(st) ? "UPCOMING" : now.isBefore(en) ? "LIVE" : "ENDED"));
                }, concat(ownArgs, a).toArray());

        List<MarksPending> marks = new ArrayList<>();
        long waiting = 0, drafts = 0;
        List<LateView> late = List.of();
        if (ctx.role().canRunExams()) {
            jdbc.query("""
                    select c.id, c.name, count(*) from campus_exam_papers p join campus_exam_cycles c on c.id = p.cycle_id and c.status = 'PUBLISHED'
                     where p.college_id = ? and p.test_id is not null and p.ends_at < ? and p.marks_locked_at is null group by c.id, c.name order by min(p.ends_at)""",
                    rs -> { marks.add(new MarksPending(UUID.fromString(rs.getString(1)), rs.getString(2), rs.getInt(3))); }, college, Timestamp.from(now));
            waiting = count("select count(*) from campus_exam_papers p join campus_exam_cycles c on c.id = p.cycle_id and c.status = 'DRAFT' where p.college_id = ? and p.status = 'SUBMITTED'", college);
            drafts = count("select count(*) from campus_exam_cycles where college_id = ? and status = 'DRAFT'", college);
            late = cycles.lateAll(ctx);
        }
        List<Object> wa = new ArrayList<>(List.of(college));
        wa.addAll(ownArgs);
        long noSection = count("select count(*) from college_students st left join campus_exam_student_profile pr on pr.student_id = st.id where st.college_id = ? and st.deleted_at is null and pr.section_id is null" + own, wa.toArray());
        return new Todo(today, marks, noSection, waiting, drafts, late);
    }

    private static List<Object> concat(List<Object> first, List<Object> second) {
        List<Object> out = new ArrayList<>(first);
        out.addAll(second);
        return out;
    }

    private long count(String sql, Object... args) {
        Long n = jdbc.queryForObject(sql, Long.class, args);
        return n == null ? 0 : n;
    }
}
