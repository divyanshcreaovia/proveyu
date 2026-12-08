package com.proveyu.exam.application;

import com.proveyu.college.application.AuditService;
import com.proveyu.college.domain.CollegeEnums.MemberRole;
import com.proveyu.college.security.CollegeContext;
import com.proveyu.exam.domain.ExamModel.*;
import com.proveyu.exam.domain.ExamRole;
import com.proveyu.exam.security.ExamContext;
import com.proveyu.notification.application.NotificationService;
import com.proveyu.shared.error.DomainException;
import com.proveyu.student.prep.application.ExamService;
import com.proveyu.student.prep.application.PrepService;
import com.proveyu.student.prep.application.TestSpreadsheet;
import com.proveyu.student.prep.domain.PrepModel.AdminTestSummary;
import com.proveyu.student.prep.domain.PrepModel.ExamSettings;
import com.proveyu.student.prep.infrastructure.PrepAttemptRepository;
import com.proveyu.student.prep.infrastructure.PrepTestRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Exam rounds (cycles) and their papers. A paper is a subject's exam: when it is held, who it is for (department, batch, sections), its proctoring and its
 * questions. The questions are an ordinary test, so the proctored test engine is reused as it is. A teacher uploads the questions; the examination head or
 * coordinator approves them; then the whole round is published to the students in one step.
 */
@Service
@RequiredArgsConstructor
public class ExamCycleService {
    private static final int MIN_WINDOW_MINUTES = 5;

    private final JdbcTemplate jdbc;
    private final PrepService prep;
    private final ExamService engineSettings;
    private final TestSpreadsheet spreadsheet;
    private final PrepAttemptRepository attempts;
    private final PrepTestRepository tests;
    private final NotificationService notifications;
    private final AuditService audit;

    // ------------------------------------------------------------------ cycles
    @Transactional(readOnly = true)
    public List<CycleRow> cycles(ExamContext ctx) {
        return jdbc.query("""
                select c.id, c.name, c.kind, c.academic_year, c.status, c.published_at,
                       (select count(*) from campus_exam_papers p where p.cycle_id = c.id),
                       (select count(*) from campus_exam_papers p where p.cycle_id = c.id and p.status = 'APPROVED'),
                       (select min(p.starts_at) from campus_exam_papers p where p.cycle_id = c.id),
                       (select max(p.ends_at) from campus_exam_papers p where p.cycle_id = c.id)
                  from campus_exam_cycles c where c.college_id = ? order by c.created_at desc""", (rs, i) -> cycleRow(rs), ctx.collegeId().toString());
    }

    @Transactional(readOnly = true)
    public CycleDetail cycle(ExamContext ctx, UUID id) {
        CycleRow c = ownCycle(ctx, id);
        return new CycleDetail(c, papers(ctx, c));
    }

    @Transactional
    public CycleRow createCycle(ExamContext ctx, CycleRequest r) {
        ctx.require(ctx.role().canRunExams(), "Only the examination head or coordinator can plan exam rounds");
        UUID id = UUID.randomUUID();
        try {
            jdbc.update("insert into campus_exam_cycles (id, college_id, name, kind, academic_year, created_by) values (?,?,?,?,?,?)", id.toString(), ctx.collegeId().toString(),
                    r.name().trim(), r.kind().name(), r.academicYear(), ctx.userId().toString());
        } catch (DuplicateKeyException e) {
            throw new DomainException("There is already an exam round called \"" + r.name().trim() + "\" for " + r.academicYear(), HttpStatus.CONFLICT, "CYCLE_EXISTS");
        }
        audit.log(ctx.collegeId(), ctx.userId(), ctx.fullName(), "EXAM_CYCLE_CREATED", "EXAM_CYCLE", id, "Created exam round \"" + r.name().trim() + "\" (" + r.academicYear() + ")", null);
        return ownCycle(ctx, id);
    }

    @Transactional
    public CycleRow updateCycle(ExamContext ctx, UUID id, CycleRequest r) {
        ctx.require(ctx.role().canRunExams(), "Only the examination head or coordinator can change exam rounds");
        CycleRow c = ownCycle(ctx, id);
        requireDraft(c);
        try {
            jdbc.update("update campus_exam_cycles set name = ?, kind = ?, academic_year = ? where id = ? and college_id = ?", r.name().trim(), r.kind().name(), r.academicYear(),
                    id.toString(), ctx.collegeId().toString());
        } catch (DuplicateKeyException e) {
            throw new DomainException("There is already an exam round called \"" + r.name().trim() + "\" for " + r.academicYear(), HttpStatus.CONFLICT, "CYCLE_EXISTS");
        }
        return ownCycle(ctx, id);
    }

    @Transactional
    public void deleteCycle(ExamContext ctx, UUID id) {
        ctx.require(ctx.role().canRunExams(), "Only the examination head or coordinator can delete exam rounds");
        CycleRow c = ownCycle(ctx, id);
        requireDraft(c);
        for (UUID testId : testIds(id)) prep.collegeDelete(ctx.collegeId(), testId);
        jdbc.update("delete from campus_exam_cycles where id = ? and college_id = ?", id.toString(), ctx.collegeId().toString());
        audit.log(ctx.collegeId(), ctx.userId(), ctx.fullName(), "EXAM_CYCLE_DELETED", "EXAM_CYCLE", id, "Deleted exam round \"" + c.name() + "\"", null);
    }

    // ------------------------------------------------------------------ papers
    @Transactional
    public PaperView addPaper(ExamContext ctx, UUID cycleId, PaperRequest r) {
        ctx.require(ctx.role().canRunExams(), "Only the examination head or coordinator can add papers");
        CycleRow c = ownCycle(ctx, cycleId);
        requireDraft(c);
        validatePaper(ctx, r);
        UUID id = UUID.randomUUID();
        Proctoring p = r.proctoring();
        jdbc.update("""
                insert into campus_exam_papers (id, college_id, cycle_id, subject_id, starts_at, ends_at, proctor_camera, proctor_voice, proctor_tab_switch, proctor_screen,
                  proctor_fullscreen, max_tab_warnings, max_ai_warnings, created_by) values (?,?,?,?,?,?,?,?,?,?,?,?,?,?)""", id.toString(), ctx.collegeId().toString(), cycleId.toString(),
                r.subjectId().toString(), Timestamp.from(r.startsAt()), Timestamp.from(r.endsAt()), p.camera(), p.voice(), p.tabSwitch(), p.screen(), p.fullscreen(),
                p.maxTabWarnings(), p.maxAiWarnings(), ctx.userId().toString());
        writeAudience(id, r.audience() == null ? List.of() : r.audience());
        audit.log(ctx.collegeId(), ctx.userId(), ctx.fullName(), "EXAM_PAPER_ADDED", "EXAM_PAPER", id, "Added a paper to \"" + c.name() + "\"", null);
        return paper(ctx, id);
    }

    @Transactional
    public PaperView updatePaper(ExamContext ctx, UUID paperId, PaperRequest r) {
        ctx.require(ctx.role().canRunExams(), "Only the examination head or coordinator can change papers");
        PaperRow row = ownPaper(ctx, paperId);
        requireDraft(ownCycle(ctx, row.cycleId));
        validatePaper(ctx, r);
        Proctoring p = r.proctoring();
        jdbc.update("""
                update campus_exam_papers set subject_id = ?, starts_at = ?, ends_at = ?, proctor_camera = ?, proctor_voice = ?, proctor_tab_switch = ?, proctor_screen = ?,
                  proctor_fullscreen = ?, max_tab_warnings = ?, max_ai_warnings = ? where id = ? and college_id = ?""", r.subjectId().toString(), Timestamp.from(r.startsAt()),
                Timestamp.from(r.endsAt()), p.camera(), p.voice(), p.tabSwitch(), p.screen(), p.fullscreen(), p.maxTabWarnings(), p.maxAiWarnings(), paperId.toString(), ctx.collegeId().toString());
        jdbc.update("delete from campus_exam_paper_audience where paper_id = ?", paperId.toString());
        writeAudience(paperId, r.audience() == null ? List.of() : r.audience());
        if (row.testId != null) applySettings(ctx, paperId);
        return paper(ctx, paperId);
    }

    @Transactional
    public void deletePaper(ExamContext ctx, UUID paperId) {
        ctx.require(ctx.role().canRunExams(), "Only the examination head or coordinator can delete papers");
        PaperRow row = ownPaper(ctx, paperId);
        requireDraft(ownCycle(ctx, row.cycleId));
        jdbc.update("delete from campus_exam_papers where id = ? and college_id = ?", paperId.toString(), ctx.collegeId().toString());
        if (row.testId != null) prep.collegeDelete(ctx.collegeId(), row.testId);
    }

    /**
     * The questions of a paper, as an Excel or JSON file (the same formats as the placement tests). A teacher can upload only for a subject given to them, and
     * the paper then waits for approval; the head or coordinator can upload for any subject and the paper is approved at once.
     */
    @Transactional
    public PaperView upload(ExamContext ctx, UUID paperId, MultipartFile file) throws IOException {
        PaperRow row = ownPaper(ctx, paperId);
        requireDraft(ownCycle(ctx, row.cycleId));
        boolean runs = ctx.role().canRunExams();
        if (!runs && !(ctx.role() == ExamRole.TEACHER && isTeacherOf(ctx, row.subjectId))) {
            throw new DomainException("You can upload only the papers of subjects given to you", HttpStatus.FORBIDDEN, "EXAM_FORBIDDEN");
        }
        if (file == null || file.isEmpty() || file.getSize() > 2_000_000) throw new DomainException("Upload an Excel or JSON file up to 2 MB", HttpStatus.BAD_REQUEST, "INVALID_TEST");
        String name = file.getOriginalFilename() == null ? "" : file.getOriginalFilename().toLowerCase(Locale.ROOT);
        String raw = name.endsWith(".xlsx") ? spreadsheet.toJson(file.getInputStream()) : new String(file.getBytes(), StandardCharsets.UTF_8);
        if (row.testId != null) { // a new file replaces the old one, unless somebody already took it
            if (!attempts.findAllByTestIdOrderByStartedAtDesc(row.testId).isEmpty()) throw new DomainException("Students already started this paper", HttpStatus.CONFLICT, "PAPER_HAS_ATTEMPTS");
            prep.collegeDelete(ctx.collegeId(), row.testId);
            jdbc.update("update campus_exam_papers set test_id = null where id = ?", paperId.toString());
        }
        AdminTestSummary t = prep.collegeUpload(ctx.collegeId(), ctx.userId(), raw);
        tests.flush(); // the new test row must exist before the paper row points to it (the JDBC statements below do not go through JPA)
        jdbc.update("""
                update campus_exam_papers set test_id = ?, status = ?, review_note = null, uploaded_by = ?, uploaded_at = now(), approved_by = ?, approved_at = ?
                 where id = ? and college_id = ?""", t.id().toString(), runs ? "APPROVED" : "SUBMITTED", ctx.userId().toString(), runs ? ctx.userId().toString() : null,
                runs ? Timestamp.from(Instant.now()) : null, paperId.toString(), ctx.collegeId().toString());
        // the exam is called after its subject, whatever title the file carries (a re-used practice file would otherwise show up as "TCS NQT Pattern ...")
        jdbc.update("update prep_tests set title = (select concat(code, ' · ', name) from campus_exam_subjects where id = ?) where id = ?", row.subjectId.toString(), t.id().toString());
        applySettings(ctx, paperId);
        audit.log(ctx.collegeId(), ctx.userId(), ctx.fullName(), "EXAM_PAPER_UPLOADED", "EXAM_PAPER", paperId, "Uploaded the questions of " + subjectCode(row.subjectId)
                + (runs ? "" : " (waiting for approval)"), null);
        return paper(ctx, paperId);
    }

    @Transactional
    public PaperView approve(ExamContext ctx, UUID paperId) {
        ctx.require(ctx.role().canRunExams(), "Only the examination head or coordinator can approve papers");
        PaperRow row = ownPaper(ctx, paperId);
        requireDraft(ownCycle(ctx, row.cycleId));
        if (row.testId == null) throw new DomainException("This paper has no questions yet", HttpStatus.CONFLICT, "NO_QUESTIONS");
        jdbc.update("update campus_exam_papers set status = 'APPROVED', review_note = null, approved_by = ?, approved_at = now() where id = ?", ctx.userId().toString(), paperId.toString());
        audit.log(ctx.collegeId(), ctx.userId(), ctx.fullName(), "EXAM_PAPER_APPROVED", "EXAM_PAPER", paperId, "Approved the paper of " + subjectCode(row.subjectId), null);
        return paper(ctx, paperId);
    }

    /** Sends the paper back: the questions are removed and the note tells the teacher what to fix. */
    @Transactional
    public PaperView reject(ExamContext ctx, UUID paperId, String note) {
        ctx.require(ctx.role().canRunExams(), "Only the examination head or coordinator can send papers back");
        PaperRow row = ownPaper(ctx, paperId);
        requireDraft(ownCycle(ctx, row.cycleId));
        if (row.testId == null) throw new DomainException("This paper has no questions yet", HttpStatus.CONFLICT, "NO_QUESTIONS");
        jdbc.update("update campus_exam_papers set test_id = null, status = 'AWAITING_PAPER', review_note = ?, approved_by = null, approved_at = null where id = ?",
                note == null || note.isBlank() ? "Please upload the paper again." : note.trim(), paperId.toString());
        prep.collegeDelete(ctx.collegeId(), row.testId);
        audit.log(ctx.collegeId(), ctx.userId(), ctx.fullName(), "EXAM_PAPER_REJECTED", "EXAM_PAPER", paperId, "Sent back the paper of " + subjectCode(row.subjectId), null);
        return paper(ctx, paperId);
    }

    // ------------------------------------------------------------------ publish
    @Transactional(readOnly = true)
    public PublishCheck check(ExamContext ctx, UUID cycleId) {
        ctx.require(ctx.role().canRunExams(), "Only the examination head or coordinator can publish an exam round");
        ownCycle(ctx, cycleId);
        return evaluate(ctx, cycleId, new HashMap<>());
    }

    /** One step: every paper of the round is opened to its students, who are told once. Nothing is published if anything is still missing. */
    @Transactional
    public CycleDetail publish(ExamContext ctx, UUID cycleId) {
        ctx.require(ctx.role().canRunExams(), "Only the examination head or coordinator can publish an exam round");
        CycleRow c = ownCycle(ctx, cycleId);
        requireDraft(c);
        Map<UUID, Set<UUID>> audience = new HashMap<>();
        PublishCheck check = evaluate(ctx, cycleId, audience);
        if (!check.ready()) throw new DomainException(check.blockers().get(0) + (check.blockers().size() > 1 ? " (and " + (check.blockers().size() - 1) + " more)" : ""), HttpStatus.CONFLICT, "NOT_READY");
        Instant now = Instant.now();
        Map<UUID, Integer> perStudent = new LinkedHashMap<>();
        for (Map.Entry<UUID, Set<UUID>> e : audience.entrySet()) {
            UUID paperId = e.getKey();
            jdbc.update("delete from campus_exam_paper_students where paper_id = ?", paperId.toString());
            for (UUID student : e.getValue()) {
                jdbc.update("insert into campus_exam_paper_students (paper_id, student_id) values (?, ?)", paperId.toString(), student.toString());
                perStudent.merge(student, 1, Integer::sum);
            }
            UUID testId = ownPaper(ctx, paperId).testId;
            tests.findById(testId).ifPresent(t -> { // open the test; the engine's "live now" notice is not used (it would reach every student of the department)
                t.setPublished(true);
                t.setLiveNotifiedAt(now);
                tests.save(t);
            });
        }
        jdbc.update("update campus_exam_cycles set status = 'PUBLISHED', published_at = ?, published_by = ? where id = ?", Timestamp.from(now), ctx.userId().toString(), cycleId.toString());
        notifyStudents(perStudent.keySet(), perStudent, "EXAM_SCHEDULE", n -> c.name() + ": " + (n == 1 ? "1 exam is" : n + " exams are") + " scheduled for you. Open Examinations to see the time-table.");
        audit.log(ctx.collegeId(), ctx.userId(), ctx.fullName(), "EXAM_CYCLE_PUBLISHED", "EXAM_CYCLE", cycleId,
                "Published \"" + c.name() + "\": " + check.papers().size() + " papers to " + check.totalStudents() + " students", null);
        return cycle(ctx, cycleId);
    }

    /** Takes the round back to draft, as long as no student has started a paper. */
    @Transactional
    public CycleDetail unpublish(ExamContext ctx, UUID cycleId) {
        ctx.require(ctx.role().canRunExams(), "Only the examination head or coordinator can withdraw an exam round");
        CycleRow c = ownCycle(ctx, cycleId);
        if (!"PUBLISHED".equals(c.status())) throw new DomainException("This round is not published", HttpStatus.CONFLICT, "NOT_PUBLISHED");
        for (UUID testId : testIds(cycleId)) {
            if (!attempts.findAllByTestIdOrderByStartedAtDesc(testId).isEmpty()) {
                throw new DomainException("Students have already started a paper of this round, so it cannot be withdrawn", HttpStatus.CONFLICT, "CYCLE_HAS_ATTEMPTS");
            }
        }
        Map<UUID, Integer> perStudent = new LinkedHashMap<>();
        jdbc.query("select ps.student_id from campus_exam_paper_students ps join campus_exam_papers p on p.id = ps.paper_id where p.cycle_id = ?",
                rs -> { perStudent.merge(UUID.fromString(rs.getString(1)), 1, Integer::sum); }, cycleId.toString());
        for (UUID testId : testIds(cycleId)) tests.findById(testId).ifPresent(t -> { t.setPublished(false); tests.save(t); });
        jdbc.update("delete ps from campus_exam_paper_students ps join campus_exam_papers p on p.id = ps.paper_id where p.cycle_id = ?", cycleId.toString());
        jdbc.update("update campus_exam_cycles set status = 'DRAFT', published_at = null, published_by = null where id = ?", cycleId.toString());
        notifyStudents(perStudent.keySet(), perStudent, "EXAM_SCHEDULE", n -> c.name() + " was withdrawn by the examination department. You will be told when it is scheduled again.");
        audit.log(ctx.collegeId(), ctx.userId(), ctx.fullName(), "EXAM_CYCLE_WITHDRAWN", "EXAM_CYCLE", cycleId, "Withdrew \"" + c.name() + "\"", null);
        return cycle(ctx, cycleId);
    }

    // ------------------------------------------------------------------ a student added or taken off a paper after it was published
    /** Gives a published paper to one more student (someone who joined late). The student is told. */
    @Transactional
    public long addStudentToPaper(ExamContext ctx, UUID paperId, UUID studentId) {
        ctx.require(ctx.role().canRunExams(), "Only the examination head or coordinator can add a student to a paper");
        PaperRow p = ownPaper(ctx, paperId);
        CycleRow c = ownCycle(ctx, p.cycleId);
        if (!"PUBLISHED".equals(c.status())) throw new DomainException("The round is not published. Add the student to the section or the elective list instead.", HttpStatus.CONFLICT, "NOT_PUBLISHED");
        List<Map<String, Object>> st = jdbc.queryForList("select user_id from college_students where id = ? and college_id = ? and deleted_at is null", studentId.toString(), ctx.collegeId().toString());
        if (st.isEmpty()) throw new DomainException("Student not found", HttpStatus.NOT_FOUND, "NOT_FOUND");
        int n = jdbc.update("insert ignore into campus_exam_paper_students (paper_id, student_id) values (?, ?)", paperId.toString(), studentId.toString());
        if (n > 0) {
            if (st.get(0).get("user_id") != null) notifications.notify(UUID.fromString((String) st.get(0).get("user_id")), "EXAM_SCHEDULE", c.name() + ": " + subjectCode(p.subjectId) + " was added to your exams. Open Examinations.");
            audit.log(ctx.collegeId(), ctx.userId(), ctx.fullName(), "EXAM_PAPER_STUDENT_ADDED", "EXAM_PAPER", paperId, "Added a student to " + subjectCode(p.subjectId), null);
        }
        return count("select count(*) from campus_exam_paper_students where paper_id = ?", paperId.toString());
    }

    /** Takes a student off a published paper, as long as the student has not started it. */
    @Transactional
    public long removeStudentFromPaper(ExamContext ctx, UUID paperId, UUID studentId) {
        ctx.require(ctx.role().canRunExams(), "Only the examination head or coordinator can remove a student from a paper");
        PaperRow p = ownPaper(ctx, paperId);
        if (p.testId != null && count("select count(*) from prep_attempts a join college_students s on s.user_id = a.user_id where a.test_id = ? and s.id = ?", p.testId.toString(), studentId.toString()) > 0) {
            throw new DomainException("This student has already started the paper", HttpStatus.CONFLICT, "STUDENT_HAS_ATTEMPT");
        }
        if (jdbc.update("delete from campus_exam_paper_students where paper_id = ? and student_id = ?", paperId.toString(), studentId.toString()) > 0) {
            audit.log(ctx.collegeId(), ctx.userId(), ctx.fullName(), "EXAM_PAPER_STUDENT_REMOVED", "EXAM_PAPER", paperId, "Took a student off " + subjectCode(p.subjectId), null);
        }
        return count("select count(*) from campus_exam_paper_students where paper_id = ?", paperId.toString());
    }

    // ------------------------------------------------------------------ students who came after publishing
    /** Who is missing from a published round: the students its rules reach today who were not in the list taken when it was published. */
    @Transactional(readOnly = true)
    public LateView late(ExamContext ctx, UUID cycleId) {
        CycleRow c = ownCycle(ctx, cycleId);
        return lateOf(c, lateByPaper(ctx, c));
    }

    /** Every published round of the college that has students missing (for the home page). Only the people who run exams see it. */
    @Transactional(readOnly = true)
    public List<LateView> lateAll(ExamContext ctx) {
        if (!ctx.role().canRunExams()) return List.of();
        List<LateView> out = new ArrayList<>();
        for (UUID id : jdbc.query("select id from campus_exam_cycles where college_id = ? and status = 'PUBLISHED' order by published_at desc limit 20", (rs, i) -> UUID.fromString(rs.getString(1)), ctx.collegeId().toString())) {
            CycleRow c = ownCycle(ctx, id);
            LateView v = lateOf(c, lateByPaper(ctx, c));
            if (v.students() > 0) out.add(v);
        }
        return out;
    }

    /** Gives the missing students the papers that have not ended yet. Each is told once. Nothing is taken from anyone. */
    @Transactional
    public LateAdded addLate(ExamContext ctx, UUID cycleId) {
        ctx.require(ctx.role().canRunExams(), "Only the examination head or coordinator can add students to a published round");
        CycleRow c = ownCycle(ctx, cycleId);
        Map<PaperRow, Set<UUID>> missing = lateByPaper(ctx, c);
        Map<UUID, Integer> perStudent = new LinkedHashMap<>();
        int papers = 0;
        for (Map.Entry<PaperRow, Set<UUID>> e : missing.entrySet()) {
            int added = 0;
            for (UUID st : e.getValue()) {
                added += jdbc.update("insert ignore into campus_exam_paper_students (paper_id, student_id) values (?, ?)", e.getKey().id.toString(), st.toString());
                perStudent.merge(st, 1, Integer::sum);
            }
            if (added > 0) papers++;
        }
        if (perStudent.isEmpty()) return new LateAdded(0, 0);
        notifyStudents(perStudent.keySet(), perStudent, "EXAM_SCHEDULE", n -> c.name() + ": " + (n == 1 ? "1 exam was" : n + " exams were") + " added to your time-table. Open Examinations to see it.");
        audit.log(ctx.collegeId(), ctx.userId(), ctx.fullName(), "EXAM_LATE_STUDENTS_ADDED", "EXAM_CYCLE", cycleId,
                "Added " + perStudent.size() + " late student" + (perStudent.size() == 1 ? "" : "s") + " to " + papers + " paper" + (papers == 1 ? "" : "s") + " of \"" + c.name() + "\"", null);
        return new LateAdded(perStudent.size(), papers);
    }

    private Map<PaperRow, Set<UUID>> lateByPaper(ExamContext ctx, CycleRow c) {
        Map<PaperRow, Set<UUID>> out = new LinkedHashMap<>();
        if (!"PUBLISHED".equals(c.status())) return out;
        Instant now = Instant.now();
        for (PaperRow p : paperRows(c.id())) {
            if (!p.endsAt.isAfter(now)) continue;
            Set<UUID> given = new HashSet<>();
            jdbc.query("select student_id from campus_exam_paper_students where paper_id = ?", rs -> { given.add(UUID.fromString(rs.getString(1))); }, p.id.toString());
            Set<UUID> now2 = resolveStudents(ctx.collegeId(), p.id);
            now2.removeAll(given);
            if (!now2.isEmpty()) out.put(p, now2);
        }
        return out;
    }

    private LateView lateOf(CycleRow c, Map<PaperRow, Set<UUID>> m) {
        Set<UUID> all = new HashSet<>();
        List<LatePaper> papers = new ArrayList<>();
        m.forEach((p, set) -> { all.addAll(set); papers.add(new LatePaper(p.id, subjectCode(p.subjectId), set.size())); });
        return new LateView(c.id(), c.name(), all.size(), papers);
    }

    // ------------------------------------------------------------------ internals
    private PublishCheck evaluate(ExamContext ctx, UUID cycleId, Map<UUID, Set<UUID>> audienceOut) {
        List<String> blockers = new ArrayList<>();
        List<PaperRow> rows = paperRows(cycleId);
        if (rows.isEmpty()) blockers.add("Add at least one paper to this exam round.");
        Instant now = Instant.now();
        List<PaperCount> counts = new ArrayList<>();
        Set<UUID> all = new HashSet<>();
        for (PaperRow p : rows) {
            String code = subjectCode(p.subjectId);
            if (p.testId == null) blockers.add(code + ": the paper has not been uploaded yet.");
            else if (!"APPROVED".equals(p.status)) blockers.add(code + ": the paper is waiting for your approval.");
            if (!p.endsAt.isAfter(now)) blockers.add(code + ": the exam window has already ended. Change its date or time.");
            Set<UUID> students = resolveStudents(ctx.collegeId(), p.id);
            audienceOut.put(p.id, students);
            all.addAll(students);
            counts.add(new PaperCount(p.id, code, students.size()));
            if (students.isEmpty()) blockers.add(code + (count("select count(*) from campus_exam_subjects where id = ? and elective = 1", p.subjectId.toString()) > 0
                    ? ": no student is registered for this elective yet. The class teacher or the subject teacher registers them." : ": no students match its department, batch and sections."));
            if (p.testId != null) {
                Integer minutes = jdbc.queryForObject("select duration_minutes from prep_tests where id = ?", Integer.class, p.testId.toString());
                if (minutes != null && Duration.between(p.startsAt, p.endsAt).toMinutes() < minutes) {
                    blockers.add(code + ": the exam window is shorter than the " + minutes + " minute test. Make the window longer.");
                }
            }
        }
        for (int i = 0; i < rows.size(); i++) {
            for (int j = i + 1; j < rows.size(); j++) {
                PaperRow a = rows.get(i), b = rows.get(j);
                if (!(a.startsAt.isBefore(b.endsAt) && b.startsAt.isBefore(a.endsAt))) continue;
                Set<UUID> both = new HashSet<>(audienceOut.getOrDefault(a.id, Set.of()));
                both.retainAll(audienceOut.getOrDefault(b.id, Set.of()));
                if (!both.isEmpty()) blockers.add(subjectCode(a.subjectId) + " and " + subjectCode(b.subjectId) + " are at the same time for " + both.size() + " student" + (both.size() == 1 ? "" : "s") + ".");
            }
        }
        return new PublishCheck(blockers.isEmpty(), blockers, counts, all.size());
    }

    /** The students a paper is for: the ones it was published to, or (before that) the ones its rules reach now. */
    Set<UUID> audienceOf(UUID collegeId, UUID paperId) {
        Set<UUID> snap = new HashSet<>();
        jdbc.query("select student_id from campus_exam_paper_students where paper_id = ?", rs -> { snap.add(UUID.fromString(rs.getString(1))); }, paperId.toString());
        return snap.isEmpty() ? resolveStudents(collegeId, paperId) : snap;
    }

    /** The students the rules of a paper reach: department and batch, and the listed sections (none listed = every section, also students without one). */
    Set<UUID> resolveStudents(UUID collegeId, UUID paperId) {
        Set<UUID> out = new HashSet<>();
        List<Map<String, Object>> rules = jdbc.queryForList("select branch_id, batch_year, section_id from campus_exam_paper_audience where paper_id = ?", paperId.toString());
        // an elective goes to the students registered for it; the rules, when there are any, only narrow that list
        Set<UUID> registered = null;
        if (count("select count(*) from campus_exam_papers p join campus_exam_subjects s on s.id = p.subject_id where p.id = ? and s.elective = 1", paperId.toString()) > 0) {
            registered = new HashSet<>();
            Set<UUID> reg = registered;
            jdbc.query("select ss.student_id from campus_exam_papers p join campus_exam_subject_students ss on ss.subject_id = p.subject_id join college_students st on st.id = ss.student_id and st.deleted_at is null where p.id = ? and st.college_id = ?",
                    rs -> { reg.add(UUID.fromString(rs.getString(1))); }, paperId.toString(), collegeId.toString());
            if (rules.isEmpty()) return registered;
        }
        for (Map<String, Object> rule : rules) {
            // a rule row with a section_id is one section; the rows of one department and batch without any section_id mean all of it
            String section = (String) rule.get("section_id");
            StringBuilder sql = new StringBuilder("select s.id from college_students s left join campus_exam_student_profile p on p.student_id = s.id where s.college_id = ? and s.deleted_at is null and s.branch_id = ? and s.batch_year = ?");
            List<Object> args = new ArrayList<>(List.of(collegeId.toString(), rule.get("branch_id"), rule.get("batch_year")));
            if (section != null) { sql.append(" and p.section_id = ?"); args.add(section); }
            jdbc.query(sql.toString(), rs -> { out.add(UUID.fromString(rs.getString(1))); }, args.toArray());
        }
        if (registered != null) out.retainAll(registered);
        return out;
    }

    private void validatePaper(ExamContext ctx, PaperRequest r) {
        Map<String, Object> subject = jdbc.queryForList("select branch_id, elective from campus_exam_subjects where id = ? and college_id = ?", r.subjectId().toString(), ctx.collegeId().toString()).stream().findFirst()
                .orElseThrow(() -> new DomainException("Subject not found", HttpStatus.NOT_FOUND, "NOT_FOUND"));
        boolean elective = Boolean.TRUE.equals(subject.get("elective")) || (subject.get("elective") instanceof Number n && n.intValue() == 1);
        if ((r.audience() == null || r.audience().isEmpty()) && !elective) throw new DomainException("Choose the students: a department, a batch and its sections", HttpStatus.BAD_REQUEST, "AUDIENCE_REQUIRED");
        String subjectBranch = (String) subject.get("branch_id");
        if (subjectBranch != null) ctx.require(ctx.sees(UUID.fromString(subjectBranch)), "This subject is not in your department");
        if (!r.endsAt().isAfter(r.startsAt().plus(Duration.ofMinutes(MIN_WINDOW_MINUTES)))) throw new DomainException("The exam must end at least " + MIN_WINDOW_MINUTES + " minutes after it starts", HttpStatus.BAD_REQUEST, "WINDOW_INVALID");
        if (Duration.between(r.startsAt(), r.endsAt()).toDays() > 30) throw new DomainException("The exam window can be at most 30 days", HttpStatus.BAD_REQUEST, "WINDOW_INVALID");
        Proctoring p = r.proctoring();
        if (p.maxTabWarnings() != null && (p.maxTabWarnings() < 0 || p.maxTabWarnings() > 10)) throw new DomainException("Leave-the-test warnings must be 0-10", HttpStatus.BAD_REQUEST, "INVALID_WARNINGS");
        if (p.maxAiWarnings() != null && (p.maxAiWarnings() < 1 || p.maxAiWarnings() > 50)) throw new DomainException("Camera/microphone warnings must be 1-50", HttpStatus.BAD_REQUEST, "INVALID_WARNINGS");
        for (AudienceRule a : r.audience() == null ? List.<AudienceRule>of() : r.audience()) {
            long branch = count("select count(*) from college_branches where id = ? and college_id = ?", a.branchId().toString(), ctx.collegeId().toString());
            if (branch == 0) throw new DomainException("Department not found", HttpStatus.NOT_FOUND, "NOT_FOUND");
            ctx.require(ctx.sees(a.branchId()), "This department is not yours");
            for (UUID s : a.sectionIds() == null ? List.<UUID>of() : a.sectionIds()) {
                long ok = count("select count(*) from campus_exam_sections where id = ? and college_id = ? and branch_id = ? and batch_year = ?", s.toString(), ctx.collegeId().toString(), a.branchId().toString(), a.batchYear());
                if (ok == 0) throw new DomainException("A chosen section does not belong to that department and batch", HttpStatus.BAD_REQUEST, "BAD_SECTION");
            }
        }
    }

    private void writeAudience(UUID paperId, List<AudienceRule> rules) {
        for (AudienceRule a : rules) {
            List<UUID> sections = a.sectionIds() == null ? List.of() : a.sectionIds().stream().distinct().toList();
            if (sections.isEmpty()) {
                jdbc.update("insert into campus_exam_paper_audience (id, paper_id, branch_id, batch_year, section_id) values (?,?,?,?,null)", UUID.randomUUID().toString(), paperId.toString(), a.branchId().toString(), a.batchYear());
            } else {
                for (UUID s : sections) jdbc.update("insert into campus_exam_paper_audience (id, paper_id, branch_id, batch_year, section_id) values (?,?,?,?,?)", UUID.randomUUID().toString(), paperId.toString(),
                        a.branchId().toString(), a.batchYear(), s.toString());
            }
        }
    }

    /** Applies the window, audience (department and batch only, for the engine's own lists) and proctoring of the paper to its test. */
    private void applySettings(ExamContext ctx, UUID paperId) {
        PaperRow p = ownPaper(ctx, paperId);
        if (p.testId == null) return;
        List<UUID> branches = new ArrayList<>();
        List<Integer> years = new ArrayList<>();
        jdbc.query("select distinct branch_id, batch_year from campus_exam_paper_audience where paper_id = ?", rs -> {
            UUID b = UUID.fromString(rs.getString(1));
            if (!branches.contains(b)) branches.add(b);
            if (!years.contains(rs.getInt(2))) years.add(rs.getInt(2));
        }, paperId.toString());
        CollegeContext engine = new CollegeContext(ctx.collegeId(), ctx.userId(), ctx.memberId(), MemberRole.COLLEGE_ADMIN, Set.of(), ctx.fullName());
        engineSettings.saveSettings(engine, p.testId, new ExamSettings("EXAM", p.startsAt, p.endsAt, branches, years, false, false, false, false,
                p.camera, p.voice, p.tabSwitch, p.screen, p.fullscreen, p.maxTab, p.maxAi));
    }

    private void notifyStudents(Collection<UUID> studentIds, Map<UUID, Integer> papersPerStudent, String type, java.util.function.IntFunction<String> message) {
        for (UUID student : studentIds) {
            UUID userId = jdbc.query("select user_id from college_students where id = ?", rs -> rs.next() && rs.getString(1) != null ? UUID.fromString(rs.getString(1)) : null, student.toString());
            if (userId != null) notifications.notify(userId, type, message.apply(papersPerStudent.getOrDefault(student, 1)));
        }
    }

    private boolean isTeacherOf(ExamContext ctx, UUID subjectId) {
        return count("select count(*) from campus_exam_subject_teachers where subject_id = ? and member_id = ?", subjectId.toString(), ctx.memberId().toString()) > 0;
    }

    private String subjectCode(UUID subjectId) {
        return jdbc.queryForObject("select code from campus_exam_subjects where id = ?", String.class, subjectId.toString());
    }

    private List<UUID> testIds(UUID cycleId) {
        return jdbc.query("select test_id from campus_exam_papers where cycle_id = ? and test_id is not null", (rs, i) -> UUID.fromString(rs.getString(1)), cycleId.toString());
    }

    private long count(String sql, Object... args) {
        Long n = jdbc.queryForObject(sql, Long.class, args);
        return n == null ? 0 : n;
    }

    private CycleRow cycleRow(java.sql.ResultSet rs) throws java.sql.SQLException {
        CycleKind kind = CycleKind.valueOf(rs.getString(3));
        return new CycleRow(UUID.fromString(rs.getString(1)), rs.getString(2), kind, kind.label(), rs.getString(4), rs.getString(5), rs.getInt(7), rs.getInt(8),
                rs.getTimestamp(9) == null ? null : rs.getTimestamp(9).toInstant(), rs.getTimestamp(10) == null ? null : rs.getTimestamp(10).toInstant(),
                rs.getTimestamp(6) == null ? null : rs.getTimestamp(6).toInstant());
    }

    private CycleRow ownCycle(ExamContext ctx, UUID id) {
        List<CycleRow> found = jdbc.query("""
                select c.id, c.name, c.kind, c.academic_year, c.status, c.published_at,
                       (select count(*) from campus_exam_papers p where p.cycle_id = c.id),
                       (select count(*) from campus_exam_papers p where p.cycle_id = c.id and p.status = 'APPROVED'),
                       (select min(p.starts_at) from campus_exam_papers p where p.cycle_id = c.id),
                       (select max(p.ends_at) from campus_exam_papers p where p.cycle_id = c.id)
                  from campus_exam_cycles c where c.id = ? and c.college_id = ?""", (rs, i) -> cycleRow(rs), id.toString(), ctx.collegeId().toString());
        if (found.isEmpty()) throw new DomainException("Exam round not found", HttpStatus.NOT_FOUND, "NOT_FOUND");
        return found.get(0);
    }

    private void requireDraft(CycleRow c) {
        if (!"DRAFT".equals(c.status())) throw new DomainException("This exam round is published. Withdraw it first to change it.", HttpStatus.CONFLICT, "CYCLE_PUBLISHED");
    }

    /** A paper row with its raw columns, the college and the cycle checked. */
    private static final class PaperRow {
        UUID id, cycleId, subjectId, testId;
        Instant startsAt, endsAt;
        String status, note;
        boolean camera, voice, tabSwitch, screen, fullscreen;
        Integer maxTab, maxAi;
    }

    private PaperRow map(java.sql.ResultSet rs) throws java.sql.SQLException {
        PaperRow p = new PaperRow();
        p.id = UUID.fromString(rs.getString("id"));
        p.cycleId = UUID.fromString(rs.getString("cycle_id"));
        p.subjectId = UUID.fromString(rs.getString("subject_id"));
        p.testId = rs.getString("test_id") == null ? null : UUID.fromString(rs.getString("test_id"));
        p.startsAt = rs.getTimestamp("starts_at").toInstant();
        p.endsAt = rs.getTimestamp("ends_at").toInstant();
        p.status = rs.getString("status");
        p.note = rs.getString("review_note");
        p.camera = rs.getBoolean("proctor_camera");
        p.voice = rs.getBoolean("proctor_voice");
        p.tabSwitch = rs.getBoolean("proctor_tab_switch");
        p.screen = rs.getBoolean("proctor_screen");
        p.fullscreen = rs.getBoolean("proctor_fullscreen");
        p.maxTab = (Integer) rs.getObject("max_tab_warnings");
        p.maxAi = (Integer) rs.getObject("max_ai_warnings");
        return p;
    }

    private List<PaperRow> paperRows(UUID cycleId) {
        return jdbc.query("select * from campus_exam_papers where cycle_id = ? order by starts_at, created_at", (rs, i) -> map(rs), cycleId.toString());
    }

    private PaperRow ownPaper(ExamContext ctx, UUID id) {
        List<PaperRow> f = jdbc.query("select * from campus_exam_papers where id = ? and college_id = ?", (rs, i) -> map(rs), id.toString(), ctx.collegeId().toString());
        if (f.isEmpty()) throw new DomainException("Paper not found", HttpStatus.NOT_FOUND, "NOT_FOUND");
        return f.get(0);
    }

    private PaperView paper(ExamContext ctx, UUID id) {
        PaperRow p = ownPaper(ctx, id);
        CycleRow c = ownCycle(ctx, p.cycleId);
        return view(ctx, c, p);
    }

    private List<PaperView> papers(ExamContext ctx, CycleRow c) {
        return paperRows(c.id()).stream().map(p -> view(ctx, c, p)).filter(Objects::nonNull).toList();
    }

    private PaperView view(ExamContext ctx, CycleRow c, PaperRow p) {
        Map<String, Object> subject = jdbc.queryForMap("select code, name, branch_id from campus_exam_subjects where id = ?", p.subjectId.toString());
        List<AudienceView> audience = audience(p.id);
        boolean mine = isTeacherOf(ctx, p.subjectId);
        // an HOD or a teacher sees the papers of their own department only
        boolean visible = ctx.role().seesAllDepartments() || ctx.departmentIds().isEmpty() || audience.stream().anyMatch(a -> ctx.sees(a.branchId())) || mine;
        if (!visible) return null;
        Integer minutes = null, marks = null, questions = null;
        String uploader = null;
        if (p.testId != null) {
            Map<String, Object> t = jdbc.queryForMap("select duration_minutes, total_marks, question_count from prep_tests where id = ?", p.testId.toString());
            minutes = (Integer) t.get("duration_minutes"); marks = (Integer) t.get("total_marks"); questions = (Integer) t.get("question_count");
            uploader = jdbc.query("select u.full_name from campus_exam_papers x join users u on u.id = x.uploaded_by where x.id = ?", rs -> rs.next() ? rs.getString(1) : null, p.id.toString());
        }
        long students = "PUBLISHED".equals(c.status()) ? count("select count(*) from campus_exam_paper_students where paper_id = ?", p.id.toString()) : resolveStudents(ctx.collegeId(), p.id).size();
        boolean canUpload = "DRAFT".equals(c.status()) && (ctx.role().canRunExams() || (ctx.role() == ExamRole.TEACHER && mine));
        return new PaperView(p.id, p.cycleId, p.subjectId, (String) subject.get("code"), (String) subject.get("name"), p.startsAt, p.endsAt, minutes, marks, questions, p.status, p.note,
                p.testId, uploader, audience, students, new Proctoring(p.camera, p.voice, p.tabSwitch, p.screen, p.fullscreen, p.maxTab, p.maxAi), mine, canUpload,
                count("select count(*) from campus_exam_subjects where id = ? and elective = 1", p.subjectId.toString()) > 0);
    }

    private List<AudienceView> audience(UUID paperId) {
        Map<String, AudienceView> out = new LinkedHashMap<>();
        Map<String, List<UUID>> ids = new HashMap<>();
        Map<String, List<String>> names = new HashMap<>();
        jdbc.query("""
                select a.branch_id, b.code, a.batch_year, a.section_id, x.name from campus_exam_paper_audience a join college_branches b on b.id = a.branch_id
                  left join campus_exam_sections x on x.id = a.section_id where a.paper_id = ? order by b.code, a.batch_year, x.name""", rs -> {
            String key = rs.getString(1) + "|" + rs.getInt(3);
            out.putIfAbsent(key, new AudienceView(UUID.fromString(rs.getString(1)), rs.getString(2), rs.getInt(3), new ArrayList<>(), new ArrayList<>()));
            if (rs.getString(4) != null) { out.get(key).sectionIds().add(UUID.fromString(rs.getString(4))); out.get(key).sectionNames().add(rs.getString(5)); }
        }, paperId.toString());
        return new ArrayList<>(out.values());
    }
}
