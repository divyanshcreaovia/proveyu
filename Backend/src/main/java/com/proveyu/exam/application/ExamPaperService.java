package com.proveyu.exam.application;

import com.proveyu.college.application.AuditService;
import com.proveyu.college.domain.CollegeEnums.MemberRole;
import com.proveyu.college.security.CollegeContext;
import com.proveyu.exam.domain.ExamModel.LockOutcome;
import com.proveyu.exam.domain.ExamModel.PaperResultRow;
import com.proveyu.exam.domain.ExamRole;
import com.proveyu.exam.security.ExamContext;
import com.proveyu.shared.error.DomainException;
import com.proveyu.student.prep.application.ExamService;
import com.proveyu.student.prep.application.ExamService.ResultsOutcome;
import com.proveyu.student.prep.application.ProctorService;
import com.proveyu.student.prep.domain.PrepModel.ExamMonitor;
import com.proveyu.student.prep.domain.PrepModel.MonitorRow;
import com.proveyu.student.prep.domain.PrepModel.ProctorLog;
import com.proveyu.student.prep.domain.PrepModel.ReviewView;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.*;

/**
 * The exam day and what follows: watching a paper live, giving extra time, marking written answers, locking the marks and releasing the results. The work is
 * done by the test engine (the same code that runs the placement tests); this adds who may do what, and the exam round's own steps: marks are checked and
 * locked before the results are released, and a round's results are released paper by paper or all together.
 */
@Service
@RequiredArgsConstructor
public class ExamPaperService {
    private final JdbcTemplate jdbc;
    private final ExamService engine;
    private final ProctorService proctor;
    private final AuditService audit;

    private record Paper(UUID id, UUID cycleId, UUID subjectId, UUID testId, String status, String cycleStatus, String cycleName, String code, String name, Instant startsAt, Instant endsAt,
                         boolean locked) {}

    // ------------------------------------------------------------------ watching
    @Transactional(readOnly = true)
    public ExamMonitor monitor(ExamContext ctx, UUID paperId) {
        Paper p = paper(ctx, paperId, false);
        return engine.monitor(college(ctx), p.testId());
    }

    @Transactional
    public MonitorRow extend(ExamContext ctx, UUID paperId, UUID attemptId, int minutes) {
        ctx.require(ctx.role().canRunExams(), "Only the examination head or coordinator can give extra time");
        Paper p = paper(ctx, paperId, false);
        MonitorRow r = engine.extend(college(ctx), p.testId(), attemptId, minutes);
        audit.log(ctx.collegeId(), ctx.userId(), ctx.fullName(), "EXAM_TIME_EXTENDED", "EXAM_PAPER", paperId, "Gave " + minutes + " extra minutes to " + r.studentName() + " in " + p.code(), null);
        return r;
    }

    /** Opens a closed attempt again (crash, power cut, wrongly submitted); not once the paper's marks are locked. */
    @Transactional
    public MonitorRow reopen(ExamContext ctx, UUID paperId, UUID attemptId, int minutes) {
        ctx.require(ctx.role().canRunExams(), "Only the examination head or coordinator can open an attempt again");
        Paper p = paper(ctx, paperId, false);
        if (p.locked()) throw new DomainException("The marks of this paper are locked. Reopen the marks first", HttpStatus.CONFLICT, "MARKS_LOCKED");
        MonitorRow r = engine.reopen(college(ctx), p.testId(), attemptId, minutes);
        audit.log(ctx.collegeId(), ctx.userId(), ctx.fullName(), "EXAM_ATTEMPT_REOPENED", "EXAM_PAPER", paperId, "Opened the attempt of " + r.studentName() + " in " + p.code() + " again with " + minutes + " minutes", null);
        return r;
    }

    @Transactional(readOnly = true)
    public ProctorLog proctorLog(ExamContext ctx, UUID paperId, UUID attemptId) {
        Paper p = paper(ctx, paperId, false);
        return proctor.collegeLogOfTest(college(ctx), p.testId(), attemptId);
    }

    /** One camera snapshot of the proctoring log (the log shows a picture icon; this is what opens it). */
    @Transactional(readOnly = true)
    public ProctorService.Screenshot proctorScreenshot(ExamContext ctx, UUID paperId, UUID attemptId, UUID eventId) {
        Paper p = paper(ctx, paperId, false);
        return proctor.collegeScreenshotOfTest(college(ctx), p.testId(), attemptId, eventId);
    }

    // ------------------------------------------------------------------ marking
    @Transactional(readOnly = true)
    public ReviewView review(ExamContext ctx, UUID paperId, UUID attemptId) {
        Paper p = paper(ctx, paperId, true);
        return engine.review(college(ctx), p.testId(), attemptId);
    }

    /** Marks for written answers: the head, the coordinator, or the teacher of the subject. Not after the marks are locked. */
    @Transactional
    public ReviewView mark(ExamContext ctx, UUID paperId, UUID attemptId, Map<String, BigDecimal> marks) {
        Paper p = paper(ctx, paperId, true);
        if (p.locked()) throw new DomainException("The marks of this paper are locked. Reopen them to change a mark.", HttpStatus.CONFLICT, "MARKS_LOCKED");
        ReviewView v = engine.mark(college(ctx), p.testId(), attemptId, marks);
        audit.log(ctx.collegeId(), ctx.userId(), ctx.fullName(), "EXAM_MARKED", "EXAM_PAPER", paperId, "Marked the written answers of " + v.studentName() + " in " + p.code(), null);
        return v;
    }

    /** The marks are final: nobody is still writing and no written answer is left unmarked. Results can be released only after this. */
    @Transactional
    public PaperResultRow lock(ExamContext ctx, UUID paperId) {
        ctx.require(ctx.role().canRunExams(), "Only the examination head or coordinator can lock marks");
        Paper p = paper(ctx, paperId, false);
        ExamMonitor m = engine.monitor(college(ctx), p.testId());
        if (m.inProgress() > 0) throw new DomainException(m.inProgress() + " student" + (m.inProgress() == 1 ? " is" : "s are") + " still writing this paper.", HttpStatus.CONFLICT, "STILL_WRITING");
        if (m.pendingReview() > 0) throw new DomainException(m.pendingReview() + " written answer" + (m.pendingReview() == 1 ? " is" : "s are") + " not marked yet.", HttpStatus.CONFLICT, "NOT_MARKED");
        if (Instant.now().isBefore(p.endsAt())) throw new DomainException("The exam window is still open. Students who have not started can still write.", HttpStatus.CONFLICT, "WINDOW_OPEN");
        jdbc.update("update campus_exam_papers set marks_locked_at = now(), marks_locked_by = ? where id = ?", ctx.userId().toString(), paperId.toString());
        audit.log(ctx.collegeId(), ctx.userId(), ctx.fullName(), "EXAM_MARKS_LOCKED", "EXAM_PAPER", paperId, "Locked the marks of " + p.code(), null);
        return row(ctx, paper(ctx, paperId, false));
    }

    /** Tries to lock every paper of a published round. Each paper is judged on its own, so one that is still being marked does not hold up the others. */
    @Transactional
    public List<LockOutcome> lockAll(ExamContext ctx, UUID cycleId) {
        ctx.require(ctx.role().canRunExams(), "Only the examination head or coordinator can lock marks");
        if (count("select count(*) from campus_exam_cycles where id = ? and college_id = ?", cycleId.toString(), ctx.collegeId().toString()) == 0) {
            throw new DomainException("Exam round not found", HttpStatus.NOT_FOUND, "NOT_FOUND");
        }
        List<LockOutcome> out = new ArrayList<>();
        for (UUID id : jdbc.query("select p.id from campus_exam_papers p join campus_exam_cycles c on c.id = p.cycle_id where p.cycle_id = ? and c.status = 'PUBLISHED' and p.test_id is not null order by p.starts_at",
                (rs, i) -> UUID.fromString(rs.getString(1)), cycleId.toString())) {
            Paper p = paper(ctx, id, false);
            if (p.locked()) { out.add(new LockOutcome(id, p.code(), false, true, null)); continue; }
            try {
                lock(ctx, id);
                out.add(new LockOutcome(id, p.code(), true, false, null));
            } catch (DomainException e) {
                out.add(new LockOutcome(id, p.code(), false, false, e.getMessage()));
            }
        }
        return out;
    }

    /** Opens the marks again (the results are hidden too, so a student never sees a score that is about to change). */
    @Transactional
    public PaperResultRow unlock(ExamContext ctx, UUID paperId) {
        ctx.require(ctx.role().canRunExams(), "Only the examination head or coordinator can reopen marks");
        Paper p = paper(ctx, paperId, false);
        engine.setResults(college(ctx), List.of(p.testId()), false, true);
        jdbc.update("update campus_exam_papers set marks_locked_at = null, marks_locked_by = null where id = ?", paperId.toString());
        audit.log(ctx.collegeId(), ctx.userId(), ctx.fullName(), "EXAM_MARKS_REOPENED", "EXAM_PAPER", paperId, "Reopened the marks of " + p.code(), null);
        return row(ctx, paper(ctx, paperId, false));
    }

    // ------------------------------------------------------------------ results
    /** The papers of a published round with where each one stands. */
    @Transactional(readOnly = true)
    public List<PaperResultRow> results(ExamContext ctx, UUID cycleId) {
        long own = count("select count(*) from campus_exam_cycles where id = ? and college_id = ?", cycleId.toString(), ctx.collegeId().toString());
        if (own == 0) throw new DomainException("Exam round not found", HttpStatus.NOT_FOUND, "NOT_FOUND");
        List<PaperResultRow> out = new ArrayList<>();
        for (UUID id : jdbc.query("select p.id from campus_exam_papers p join campus_exam_cycles c on c.id = p.cycle_id where p.cycle_id = ? and c.status = 'PUBLISHED' and p.test_id is not null order by p.starts_at",
                (rs, i) -> UUID.fromString(rs.getString(1)), cycleId.toString())) {
            try { out.add(row(ctx, paper(ctx, id, false))); } catch (DomainException e) { /* a paper this member may not see */ }
        }
        return out;
    }

    /** Releases (or hides again) the results of some papers of a round, or of all its locked papers. The students who took them are told once. */
    @Transactional
    public List<ResultsOutcome> release(ExamContext ctx, UUID cycleId, List<UUID> paperIds, boolean release) {
        ctx.require(ctx.role().canRunExams(), "Only the examination head or coordinator can release results");
        if (count("select count(*) from campus_exam_cycles where id = ? and college_id = ?", cycleId.toString(), ctx.collegeId().toString()) == 0) {
            throw new DomainException("Exam round not found", HttpStatus.NOT_FOUND, "NOT_FOUND");
        }
        List<Paper> papers = new ArrayList<>();
        if (paperIds == null || paperIds.isEmpty()) {
            for (UUID id : jdbc.query("select id from campus_exam_papers where cycle_id = ? and college_id = ? and test_id is not null", (rs, i) -> UUID.fromString(rs.getString(1)), cycleId.toString(), ctx.collegeId().toString())) {
                Paper p = paper(ctx, id, false);
                if (!release || p.locked()) papers.add(p); // "all" means every paper that is ready
            }
        } else {
            for (UUID id : new LinkedHashSet<>(paperIds)) {
                Paper p = paper(ctx, id, false);
                if (!p.cycleId().equals(cycleId)) throw new DomainException("Paper not found", HttpStatus.NOT_FOUND, "NOT_FOUND");
                papers.add(p);
            }
        }
        if (papers.isEmpty()) throw new DomainException("No paper of this round has its marks locked yet. Lock the marks first.", HttpStatus.CONFLICT, "NOTHING_READY");
        if (release) {
            List<String> notLocked = papers.stream().filter(p -> !p.locked()).map(Paper::code).toList();
            if (!notLocked.isEmpty()) throw new DomainException("Lock the marks first: " + String.join(", ", notLocked) + ".", HttpStatus.CONFLICT, "MARKS_NOT_LOCKED");
        }
        List<ResultsOutcome> out = engine.setResults(college(ctx), papers.stream().map(Paper::testId).toList(), release, false);
        for (ResultsOutcome o : out) {
            if (!o.changed()) continue;
            Paper p = papers.stream().filter(x -> x.testId().equals(o.testId())).findFirst().orElseThrow();
            audit.log(ctx.collegeId(), ctx.userId(), ctx.fullName(), release ? "EXAM_RESULTS_RELEASED" : "EXAM_RESULTS_HIDDEN", "EXAM_PAPER", p.id(),
                    (release ? "Released the results of " : "Hid the results of ") + p.code() + " (" + p.cycleName() + ")", null);
        }
        return out;
    }

    /** The marks register of a paper (CSV): every student it was given to, the absent ones included. */
    @Transactional(readOnly = true)
    public byte[] export(ExamContext ctx, UUID paperId) {
        Paper p = paper(ctx, paperId, false);
        return engine.exportCsv(college(ctx), p.testId());
    }

    // ------------------------------------------------------------------ helpers
    private PaperResultRow row(ExamContext ctx, Paper p) {
        ExamMonitor m = engine.monitor(college(ctx), p.testId());
        List<MonitorRow> scored = m.rows().stream().filter(r -> r.score() != null && r.maxScore() > 0 && "SUBMITTED".equals(r.status())).toList();
        Integer avg = scored.isEmpty() ? null : (int) Math.round(scored.stream().mapToDouble(r -> r.score().doubleValue() * 100 / r.maxScore()).average().orElse(0));
        Boolean released = jdbc.queryForObject("select results_released from prep_tests where id = ?", Boolean.class, p.testId().toString());
        return new PaperResultRow(p.id(), p.cycleId(), p.code(), p.name(), p.startsAt(), p.endsAt(), m.eligible(), m.notStarted(), m.inProgress(), m.submitted(), m.pendingReview(), avg, p.locked(),
                Boolean.TRUE.equals(released));
    }

    /**
     * A published paper this member may open. Viewing: the examination head, coordinator and dean; the HOD of the department; the teacher of the subject. Marking:
     * the head, the coordinator and the teacher of the subject.
     */
    private Paper paper(ExamContext ctx, UUID paperId, boolean forMarking) {
        List<Paper> found = jdbc.query("""
                select p.id, p.cycle_id, p.subject_id, p.test_id, p.status, c.status, c.name, s.code, s.name, p.starts_at, p.ends_at, p.marks_locked_at
                  from campus_exam_papers p join campus_exam_cycles c on c.id = p.cycle_id join campus_exam_subjects s on s.id = p.subject_id
                 where p.id = ? and p.college_id = ?""", (rs, i) -> new Paper(UUID.fromString(rs.getString(1)), UUID.fromString(rs.getString(2)), UUID.fromString(rs.getString(3)),
                rs.getString(4) == null ? null : UUID.fromString(rs.getString(4)), rs.getString(5), rs.getString(6), rs.getString(7), rs.getString(8), rs.getString(9),
                rs.getTimestamp(10).toInstant(), rs.getTimestamp(11).toInstant(), rs.getTimestamp(12) != null), paperId.toString(), ctx.collegeId().toString());
        if (found.isEmpty()) throw new DomainException("Paper not found", HttpStatus.NOT_FOUND, "NOT_FOUND");
        Paper p = found.get(0);
        if (!"PUBLISHED".equals(p.cycleStatus()) || p.testId() == null) throw new DomainException("This paper is not published yet", HttpStatus.CONFLICT, "NOT_PUBLISHED");
        boolean mine = count("select count(*) from campus_exam_subject_teachers where subject_id = ? and member_id = ?", p.subjectId().toString(), ctx.memberId().toString()) > 0;
        ExamRole r = ctx.role();
        boolean ownDepartment = r != ExamRole.HOD || count("select count(*) from campus_exam_paper_audience where paper_id = ? and branch_id in (" + csvIds(ctx) + ")", paperId.toString()) > 0;
        boolean may = forMarking ? (r.canRunExams() || (r == ExamRole.TEACHER && mine)) : (r.canRunExams() || r == ExamRole.DEAN || (r == ExamRole.HOD && ownDepartment) || (r == ExamRole.TEACHER && mine));
        if (!may) throw new DomainException("You cannot open this paper", HttpStatus.FORBIDDEN, "EXAM_FORBIDDEN");
        return p;
    }

    /** The ids of the member's departments as a SQL list (UUIDs only, so nothing to escape); a member with none gets a list that matches nothing. */
    private static String csvIds(ExamContext ctx) {
        return ctx.departmentIds().isEmpty() ? "'-'" : String.join(",", ctx.departmentIds().stream().map(id -> "'" + id + "'").toList());
    }

    /** The test engine's own tenant context: the college of the member, all departments. The member's rights were checked above. */
    private static CollegeContext college(ExamContext ctx) {
        return new CollegeContext(ctx.collegeId(), ctx.userId(), ctx.memberId(), MemberRole.COLLEGE_ADMIN, Set.of(), ctx.fullName());
    }

    private long count(String sql, Object... args) {
        Long n = jdbc.queryForObject(sql, Long.class, args);
        return n == null ? 0 : n;
    }
}
