package com.proveyu.exam.application;

import com.proveyu.college.application.AuditService;
import com.proveyu.college.application.CollegeFileService;
import com.proveyu.college.domain.CollegeFile;
import com.proveyu.exam.domain.ExamModel.*;
import com.proveyu.exam.domain.ExamRole;
import com.proveyu.exam.security.ExamContext;
import com.proveyu.notification.application.NotificationPush;
import com.proveyu.shared.error.DomainException;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.*;
import java.util.stream.Collectors;

/**
 * Notices from the examination department to students: "the exam is in Lab 2", the seating list, instructions, with files attached. A notice goes to all
 * students, a whole exam round, one paper, or a department / batch / section. Who it reached is fixed when it is sent; each student is told in the bell.
 */
@Service
@RequiredArgsConstructor
public class ExamNoticeService {
    private static final int MAX_FILES = 4;
    static final String TYPE = "EXAM_NOTICE";

    private final JdbcTemplate jdbc;
    private final CollegeFileService files;
    private final ExamCycleService cycles;
    private final NotificationPush push;
    private final AuditService audit;
    private final jakarta.persistence.EntityManager em;

    // ------------------------------------------------------------------ staff
    @Transactional(readOnly = true)
    public List<NoticeRow> list(ExamContext ctx) {
        ctx.require(ctx.role().canRunExams() || ctx.role() == ExamRole.DEAN || ctx.role() == ExamRole.HOD, "Notices are for the examination team, the dean and the HODs");
        return jdbc.query("select id, title, body, scope, cycle_id, paper_id, created_by_name, created_at from campus_exam_notices where college_id = ? order by created_at desc limit 200",
                (rs, i) -> row(ctx.collegeId(), rs), ctx.collegeId().toString());
    }

    @Transactional
    public NoticeRow send(ExamContext ctx, String title, String body, NoticeScope scope, UUID cycleId, UUID paperId, List<AudienceRule> rules, List<MultipartFile> attachments) {
        ctx.require(ctx.role().canRunExams(), "Only the examination head or coordinator can send notices");
        if (title == null || title.isBlank()) throw new DomainException("Write a title for the notice", HttpStatus.BAD_REQUEST, "TITLE_REQUIRED");
        if (body == null || body.isBlank()) throw new DomainException("Write the notice", HttpStatus.BAD_REQUEST, "BODY_REQUIRED");
        List<MultipartFile> uploads = attachments == null ? List.of() : attachments.stream().filter(f -> f != null && !f.isEmpty()).toList();
        if (uploads.size() > MAX_FILES) throw new DomainException("At most " + MAX_FILES + " files can be attached", HttpStatus.BAD_REQUEST, "TOO_MANY_FILES");
        Set<UUID> to = recipients(ctx, scope, cycleId, paperId, rules);
        if (to.isEmpty()) throw new DomainException("No student matches this audience, so nobody would get the notice", HttpStatus.CONFLICT, "NO_RECIPIENTS");
        Set<String> allowed = new HashSet<>(CollegeFileService.DOC_EXT);
        allowed.addAll(CollegeFileService.SHEET_EXT);
        for (MultipartFile f : uploads) files.validate(f, allowed);
        UUID id = UUID.randomUUID();
        jdbc.update("insert into campus_exam_notices (id, college_id, title, body, scope, cycle_id, paper_id, created_by, created_by_name) values (?,?,?,?,?,?,?,?,?)", id.toString(), ctx.collegeId().toString(),
                title.trim(), body.trim(), scope.name(), scope == NoticeScope.CYCLE ? cycleId.toString() : null, scope == NoticeScope.PAPER ? paperId.toString() : null, ctx.userId().toString(), ctx.fullName());
        if (scope == NoticeScope.RULES) {
            for (AudienceRule a : rules) {
                List<UUID> sections = a.sectionIds() == null || a.sectionIds().isEmpty() ? java.util.Collections.singletonList(null) : a.sectionIds();
                for (UUID sec : sections) jdbc.update("insert into campus_exam_notice_rules (id, notice_id, branch_id, batch_year, section_id) values (?,?,?,?,?)", UUID.randomUUID().toString(), id.toString(),
                        a.branchId().toString(), a.batchYear(), sec == null ? null : sec.toString());
            }
        }
        for (MultipartFile f : uploads) {
            CollegeFile stored = files.store(ctx.collegeId(), ctx.userId(), f, "EXAM_NOTICE", allowed);
            em.flush(); // the file row must exist before the notice row points to it (the JDBC statement below does not go through JPA)
            jdbc.update("insert into campus_exam_notice_files (notice_id, file_id) values (?,?)", id.toString(), stored.getId().toString());
        }
        jdbc.batchUpdate("insert into campus_exam_notice_recipients (notice_id, student_id) values (?, ?)", to.stream().map(s -> new Object[]{id.toString(), s.toString()}).toList());
        // the bell: one message per student who has an account
        List<String> users = new ArrayList<>();
        for (UUID student : to) {
            String u = jdbc.query("select user_id from college_students where id = ?", rs -> rs.next() ? rs.getString(1) : null, student.toString());
            if (u != null) users.add(u);
        }
        notifyUsers(users, "Notice from the examination department: " + title.trim() + (uploads.isEmpty() ? "" : " (with " + uploads.size() + " file" + (uploads.size() == 1 ? "" : "s") + ")") + ". Open Examinations to read it.");
        audit.log(ctx.collegeId(), ctx.userId(), ctx.fullName(), "EXAM_NOTICE_SENT", "EXAM_NOTICE", id, "Sent the notice \"" + title.trim() + "\" to " + to.size() + " students", null);
        return jdbc.query("select id, title, body, scope, cycle_id, paper_id, created_by_name, created_at from campus_exam_notices where id = ?", (rs, i) -> row(ctx.collegeId(), rs), id.toString()).get(0);
    }

    @Transactional
    public void delete(ExamContext ctx, UUID id) {
        ctx.require(ctx.role().canRunExams(), "Only the examination head or coordinator can delete notices");
        if (count("select count(*) from campus_exam_notices where id = ? and college_id = ?", id.toString(), ctx.collegeId().toString()) == 0) throw notFound();
        jdbc.update("delete from campus_exam_notices where id = ? and college_id = ?", id.toString(), ctx.collegeId().toString());
    }

    /** A file of a notice, for the examination staff. */
    @Transactional(readOnly = true)
    public Object[] staffFile(ExamContext ctx, UUID noticeId, UUID fileId) {
        ctx.require(ctx.role().canRunExams() || ctx.role() == ExamRole.DEAN || ctx.role() == ExamRole.HOD, "You cannot open this file");
        return file(ctx.collegeId(), noticeId, fileId);
    }

    // ------------------------------------------------------------------ student
    @Transactional(readOnly = true)
    public List<StudentNotice> forStudent(UUID userId) {
        List<StudentNotice> out = new ArrayList<>();
        jdbc.query("""
                select n.id, n.title, n.body, n.created_by_name, n.created_at, r.read_at, n.college_id
                  from campus_exam_notice_recipients r join campus_exam_notices n on n.id = r.notice_id join college_students s on s.id = r.student_id and s.user_id = ? and s.deleted_at is null
                 order by n.created_at desc limit 100""", rs -> {
            UUID id = UUID.fromString(rs.getString(1));
            out.add(new StudentNotice(id, rs.getString(2), rs.getString(3), rs.getString(4) == null ? "Examination department" : rs.getString(4), noticeFiles(id), rs.getTimestamp(5).toInstant(), rs.getTimestamp(6) != null));
        }, userId.toString());
        return out;
    }

    @Transactional
    public void markRead(UUID userId, UUID noticeId) {
        jdbc.update("update campus_exam_notice_recipients r join college_students s on s.id = r.student_id set r.read_at = now() where r.notice_id = ? and s.user_id = ? and r.read_at is null", noticeId.toString(), userId.toString());
    }

    @Transactional(readOnly = true)
    public Object[] studentFile(UUID userId, UUID noticeId, UUID fileId) {
        UUID college = jdbc.query("select n.college_id from campus_exam_notice_recipients r join campus_exam_notices n on n.id = r.notice_id join college_students s on s.id = r.student_id where r.notice_id = ? and s.user_id = ? limit 1",
                rs -> rs.next() ? UUID.fromString(rs.getString(1)) : null, noticeId.toString(), userId.toString());
        if (college == null) throw notFound();
        return file(college, noticeId, fileId);
    }

    // ------------------------------------------------------------------ helpers
    private Object[] file(UUID collegeId, UUID noticeId, UUID fileId) {
        if (count("select count(*) from campus_exam_notice_files nf join campus_exam_notices n on n.id = nf.notice_id where nf.notice_id = ? and nf.file_id = ? and n.college_id = ?", noticeId.toString(), fileId.toString(), collegeId.toString()) == 0) {
            throw new DomainException("File not found", HttpStatus.NOT_FOUND, "NOT_FOUND");
        }
        CollegeFile f = files.get(collegeId, fileId);
        Resource r = files.load(f);
        return new Object[]{r, f};
    }

    private List<NoticeFile> noticeFiles(UUID noticeId) {
        return jdbc.query("select f.id, f.original_name, f.size_bytes from campus_exam_notice_files nf join college_files f on f.id = nf.file_id where nf.notice_id = ? order by f.original_name",
                (rs, i) -> new NoticeFile(UUID.fromString(rs.getString(1)), rs.getString(2), rs.getLong(3)), noticeId.toString());
    }

    private NoticeRow row(UUID collegeId, java.sql.ResultSet rs) throws java.sql.SQLException {
        UUID id = UUID.fromString(rs.getString(1));
        NoticeScope scope = NoticeScope.valueOf(rs.getString(4));
        String label = switch (scope) {
            case ALL -> "All students";
            case CYCLE -> "Round: " + jdbc.query("select name from campus_exam_cycles where id = ?", r -> r.next() ? r.getString(1) : "?", rs.getString(5));
            case PAPER -> "Paper: " + jdbc.query("select s.code from campus_exam_papers p join campus_exam_subjects s on s.id = p.subject_id where p.id = ?", r -> r.next() ? r.getString(1) : "?", rs.getString(6));
            case RULES -> String.join("; ", jdbc.query("""
                    select concat(b.code, ' ', n.batch_year, coalesce(concat(' · ', group_concat(x.name order by x.name separator ', ')), ' · all sections')) from campus_exam_notice_rules n
                      join college_branches b on b.id = n.branch_id left join campus_exam_sections x on x.id = n.section_id where n.notice_id = ? group by n.branch_id, n.batch_year, b.code""",
                    (r, i) -> r.getString(1), id.toString()));
        };
        return new NoticeRow(id, rs.getString(2), rs.getString(3), scope, label, (int) count("select count(*) from campus_exam_notice_recipients where notice_id = ?", id.toString()),
                (int) count("select count(*) from campus_exam_notice_recipients where notice_id = ? and read_at is not null", id.toString()), noticeFiles(id), rs.getString(7), rs.getTimestamp(8).toInstant());
    }

    private Set<UUID> recipients(ExamContext ctx, NoticeScope scope, UUID cycleId, UUID paperId, List<AudienceRule> rules) {
        String c = ctx.collegeId().toString();
        Set<UUID> out = new LinkedHashSet<>();
        switch (scope) {
            case ALL -> jdbc.query("select id from college_students where college_id = ? and deleted_at is null", rs -> { out.add(UUID.fromString(rs.getString(1))); }, c);
            case CYCLE -> {
                if (cycleId == null || count("select count(*) from campus_exam_cycles where id = ? and college_id = ?", cycleId.toString(), c) == 0) throw notFound();
                for (UUID p : jdbc.query("select id from campus_exam_papers where cycle_id = ?", (rs, i) -> UUID.fromString(rs.getString(1)), cycleId.toString())) out.addAll(cycles.audienceOf(ctx.collegeId(), p));
            }
            case PAPER -> {
                if (paperId == null || count("select count(*) from campus_exam_papers where id = ? and college_id = ?", paperId.toString(), c) == 0) throw notFound();
                out.addAll(cycles.audienceOf(ctx.collegeId(), paperId));
            }
            case RULES -> {
                if (rules == null || rules.isEmpty()) throw new DomainException("Choose a department and batch", HttpStatus.BAD_REQUEST, "AUDIENCE_REQUIRED");
                for (AudienceRule a : rules) {
                    if (count("select count(*) from college_branches where id = ? and college_id = ?", a.branchId().toString(), c) == 0) throw notFound();
                    for (UUID sec : a.sectionIds() == null ? List.<UUID>of() : a.sectionIds()) {
                        if (count("select count(*) from campus_exam_sections where id = ? and college_id = ? and branch_id = ? and batch_year = ?", sec.toString(), c, a.branchId().toString(), a.batchYear()) == 0) {
                            throw new DomainException("A chosen section does not belong to that department and batch", HttpStatus.BAD_REQUEST, "BAD_SECTION");
                        }
                    }
                    StringBuilder sql = new StringBuilder("select s.id from college_students s left join campus_exam_student_profile p on p.student_id = s.id where s.college_id = ? and s.deleted_at is null and s.branch_id = ? and s.batch_year = ?");
                    List<Object> args = new ArrayList<>(List.of(c, a.branchId().toString(), a.batchYear()));
                    if (a.sectionIds() != null && !a.sectionIds().isEmpty()) {
                        sql.append(" and p.section_id in (").append(a.sectionIds().stream().map(x -> "?").collect(Collectors.joining(","))).append(")");
                        a.sectionIds().forEach(x -> args.add(x.toString()));
                    }
                    jdbc.query(sql.toString(), rs -> { out.add(UUID.fromString(rs.getString(1))); }, args.toArray());
                }
            }
        }
        return out;
    }

    private void notifyUsers(Collection<String> users, String message) {
        if (users.isEmpty()) return;
        jdbc.batchUpdate("insert into notifications (id, user_id, type, message, is_read) values (?, ?, ?, ?, 0)", users.stream().distinct().map(u -> new Object[]{UUID.randomUUID().toString(), u, TYPE, message}).toList());
        push.toUserIds(users);
    }

    private long count(String sql, Object... args) {
        Long n = jdbc.queryForObject(sql, Long.class, args);
        return n == null ? 0 : n;
    }

    private static DomainException notFound() { return new DomainException("Not found", HttpStatus.NOT_FOUND, "NOT_FOUND"); }
}
