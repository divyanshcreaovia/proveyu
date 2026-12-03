package com.proveyu.exam.application;

import com.proveyu.college.application.AuditService;
import com.proveyu.exam.domain.ExamModel.*;
import com.proveyu.exam.domain.ExamRole;
import com.proveyu.exam.security.ExamContext;
import com.proveyu.shared.error.DomainException;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

/**
 * Electives. The class teacher of a section registers the students of the class for the electives; the teacher of a subject keeps that subject's list; the
 * examination head and coordinator can change any list. A paper of an elective goes only to the registered students. Every change is logged.
 */
@Service
@RequiredArgsConstructor
public class ExamRegistrationService {
    private final JdbcTemplate jdbc;
    private final AuditService audit;

    private record Subject(UUID id, String code, String name, UUID branchId, boolean elective) {}

    // ------------------------------------------------------------------ classes and class teachers
    @Transactional(readOnly = true)
    public List<ClassRow> classes(ExamContext ctx) {
        List<ClassRow> all = jdbc.query("""
                select x.id, x.branch_id, b.code, x.batch_year, x.name,
                       (select count(*) from campus_exam_student_profile p join college_students s on s.id = p.student_id where p.section_id = x.id and s.deleted_at is null),
                       ct.member_id, u.full_name
                  from campus_exam_sections x join college_branches b on b.id = x.branch_id
                  left join campus_exam_class_teachers ct on ct.section_id = x.id
                  left join campus_exam_members m on m.id = ct.member_id left join users u on u.id = m.user_id
                 where x.college_id = ? order by b.code, x.batch_year desc, x.name""", (rs, i) -> new ClassRow(UUID.fromString(rs.getString(1)), UUID.fromString(rs.getString(2)), rs.getString(3),
                rs.getInt(4), rs.getString(5), rs.getLong(6), rs.getString(7) == null ? null : UUID.fromString(rs.getString(7)), rs.getString(8),
                ctx.memberId().toString().equals(rs.getString(7))), ctx.collegeId().toString());
        return all.stream().filter(c -> ctx.role() == ExamRole.TEACHER ? c.mine() : ctx.sees(c.branchId())).toList();
    }

    @Transactional
    public void setClassTeacher(ExamContext ctx, UUID sectionId, UUID memberId) {
        ctx.require(ctx.role().canSetup(), "Only the examination head or coordinator can choose class teachers");
        if (count("select count(*) from campus_exam_sections where id = ? and college_id = ?", sectionId.toString(), ctx.collegeId().toString()) == 0) throw notFound("Class");
        if (memberId == null) {
            jdbc.update("delete from campus_exam_class_teachers where section_id = ?", sectionId.toString());
            return;
        }
        if (count("select count(*) from campus_exam_members where id = ? and college_id = ? and status = 'ACTIVE' and role in ('TEACHER','HOD')", memberId.toString(), ctx.collegeId().toString()) == 0) {
            throw new DomainException("Only an active teacher of this college can be a class teacher", HttpStatus.BAD_REQUEST, "BAD_TEACHER");
        }
        jdbc.update("insert into campus_exam_class_teachers (section_id, college_id, member_id) values (?,?,?) on duplicate key update member_id = values(member_id)", sectionId.toString(), ctx.collegeId().toString(), memberId.toString());
        audit.log(ctx.collegeId(), ctx.userId(), ctx.fullName(), "EXAM_CLASS_TEACHER_SET", "EXAM_SECTION", sectionId, "Chose a class teacher", null);
    }

    // ------------------------------------------------------------------ the class teacher's view: one class, one elective
    @Transactional(readOnly = true)
    public ClassRegistration classRegistration(ExamContext ctx, UUID subjectId, UUID sectionId) {
        Subject s = elective(ctx, subjectId);
        String label = requireClassAccess(ctx, s, sectionId);
        return buildClass(s, sectionId, label);
    }

    /** Makes the registered students of this class exactly the ones listed; the other classes are not touched. */
    @Transactional
    public ClassRegistration setClassRegistration(ExamContext ctx, UUID subjectId, UUID sectionId, List<UUID> studentIds) {
        Subject s = elective(ctx, subjectId);
        String label = requireClassAccess(ctx, s, sectionId);
        Set<UUID> inClass = classStudentIds(sectionId);
        Set<UUID> want = new HashSet<>(studentIds);
        want.retainAll(inClass);
        Set<UUID> have = new HashSet<>();
        jdbc.query("select student_id from campus_exam_subject_students where subject_id = ?", rs -> { have.add(UUID.fromString(rs.getString(1))); }, subjectId.toString());
        have.retainAll(inClass);
        int added = 0, removed = 0;
        for (UUID id : want) if (!have.contains(id)) { add(ctx, s, id); added++; }
        for (UUID id : have) if (!want.contains(id)) { remove(ctx, s, id); removed++; }
        if (added + removed > 0) audit.log(ctx.collegeId(), ctx.userId(), ctx.fullName(), "EXAM_ELECTIVE_CLASS_SET", "EXAM_SUBJECT", subjectId,
                s.code() + ": " + label + " — " + added + " added, " + removed + " removed", null);
        return buildClass(s, sectionId, label);
    }

    // ------------------------------------------------------------------ the subject's list
    @Transactional(readOnly = true)
    public List<RegisteredStudent> subjectStudents(ExamContext ctx, UUID subjectId) {
        Subject s = elective(ctx, subjectId);
        boolean all = ctx.role().canSetup() || ctx.role() == ExamRole.DEAN || (ctx.role() == ExamRole.HOD && (s.branchId() == null || ctx.sees(s.branchId()))) || isSubjectTeacher(ctx, s.id());
        Set<UUID> mySections = all ? null : sectionsOfClassTeacher(ctx);
        if (!all && mySections.isEmpty()) throw new DomainException("You cannot see this list", HttpStatus.FORBIDDEN, "EXAM_FORBIDDEN");
        List<RegisteredStudent> rows = jdbc.query("""
                select s.id, s.roll_number, concat(s.first_name,' ',coalesce(s.last_name,'')), b.code, s.batch_year, x.name, x.id, s.branch_id
                  from campus_exam_subject_students ss join college_students s on s.id = ss.student_id and s.deleted_at is null
                  join college_branches b on b.id = s.branch_id left join campus_exam_student_profile p on p.student_id = s.id left join campus_exam_sections x on x.id = p.section_id
                 where ss.subject_id = ? order by s.roll_number""", (rs, i) -> new Object[]{new RegisteredStudent(UUID.fromString(rs.getString(1)), rs.getString(2), rs.getString(3).trim(), rs.getString(4),
                rs.getInt(5), rs.getString(6)), rs.getString(7), rs.getString(8)}, subjectId.toString()).stream()
                .filter(o -> all ? (ctx.role().seesAllDepartments() || ctx.sees(UUID.fromString((String) o[2]))) : o[1] != null && mySections.contains(UUID.fromString((String) o[1])))
                .map(o -> (RegisteredStudent) o[0]).toList();
        return rows;
    }

    /** Adds students (by id or roll number) to the elective: the head, the coordinator, or the teacher of the subject. */
    @Transactional
    public AssignResult register(ExamContext ctx, UUID subjectId, RegisterRequest r) {
        Subject s = elective(ctx, subjectId);
        ctx.require(ctx.role().canSetup() || isSubjectTeacher(ctx, s.id()), "Only the examination head, the coordinator or the teacher of the subject can change this list");
        List<String> skipped = new ArrayList<>();
        Map<UUID, String> found = new LinkedHashMap<>();
        for (UUID id : r.studentIds() == null ? List.<UUID>of() : r.studentIds()) {
            jdbc.query("select id, roll_number, branch_id from college_students where id = ? and college_id = ? and deleted_at is null", rs -> { found.put(UUID.fromString(rs.getString(1)), rs.getString(2) + "|" + rs.getString(3)); }, id.toString(), ctx.collegeId().toString());
            if (!found.containsKey(id)) skipped.add("A selected student was not found");
        }
        for (String roll : r.rolls() == null ? List.<String>of() : r.rolls()) {
            String t = roll == null ? "" : roll.trim();
            if (t.isEmpty()) continue;
            int before = found.size();
            jdbc.query("select id, roll_number, branch_id from college_students where roll_number = ? and college_id = ? and deleted_at is null", rs -> { found.put(UUID.fromString(rs.getString(1)), rs.getString(2) + "|" + rs.getString(3)); }, t, ctx.collegeId().toString());
            if (found.size() == before && !found.values().stream().anyMatch(v -> v.startsWith(t + "|"))) skipped.add(t + ": no such student");
        }
        int updated = 0;
        for (Map.Entry<UUID, String> e : found.entrySet()) {
            String[] parts = e.getValue().split("\\|");
            if (!ctx.sees(UUID.fromString(parts[1]))) { skipped.add(parts[0] + ": not in your department"); continue; }
            if (add(ctx, s, e.getKey())) updated++;
        }
        if (updated > 0) audit.log(ctx.collegeId(), ctx.userId(), ctx.fullName(), "EXAM_ELECTIVE_ADDED", "EXAM_SUBJECT", subjectId, s.code() + ": registered " + updated + " students", null);
        return new AssignResult(updated, skipped);
    }

    @Transactional
    public void unregister(ExamContext ctx, UUID subjectId, UUID studentId) {
        Subject s = elective(ctx, subjectId);
        ctx.require(ctx.role().canSetup() || isSubjectTeacher(ctx, s.id()), "Only the examination head, the coordinator or the teacher of the subject can change this list");
        if (remove(ctx, s, studentId)) audit.log(ctx.collegeId(), ctx.userId(), ctx.fullName(), "EXAM_ELECTIVE_REMOVED", "EXAM_SUBJECT", subjectId, s.code() + ": removed a student", null);
    }

    // ------------------------------------------------------------------ helpers
    private ClassRegistration buildClass(Subject s, UUID sectionId, String label) {
        List<ClassStudent> students = jdbc.query("""
                select s.id, s.roll_number, concat(s.first_name,' ',coalesce(s.last_name,'')), (select count(*) from campus_exam_subject_students ss where ss.subject_id = ? and ss.student_id = s.id)
                  from campus_exam_student_profile p join college_students s on s.id = p.student_id and s.deleted_at is null where p.section_id = ? order by s.roll_number""",
                (rs, i) -> new ClassStudent(UUID.fromString(rs.getString(1)), rs.getString(2), rs.getString(3).trim(), rs.getLong(4) > 0), s.id().toString(), sectionId.toString());
        return new ClassRegistration(s.id(), s.code(), s.name(), sectionId, label, students, students.stream().filter(ClassStudent::registered).count());
    }

    private Set<UUID> classStudentIds(UUID sectionId) {
        Set<UUID> out = new HashSet<>();
        jdbc.query("select p.student_id from campus_exam_student_profile p join college_students s on s.id = p.student_id and s.deleted_at is null where p.section_id = ?", rs -> { out.add(UUID.fromString(rs.getString(1))); }, sectionId.toString());
        return out;
    }

    private Set<UUID> sectionsOfClassTeacher(ExamContext ctx) {
        Set<UUID> out = new HashSet<>();
        jdbc.query("select section_id from campus_exam_class_teachers where member_id = ?", rs -> { out.add(UUID.fromString(rs.getString(1))); }, ctx.memberId().toString());
        return out;
    }

    /** The class label, when this member may change the registrations of that class for this subject: the head or coordinator, the class teacher of the class, or the teacher of the subject. */
    private String requireClassAccess(ExamContext ctx, Subject s, UUID sectionId) {
        List<Map<String, Object>> sec = jdbc.queryForList("select x.branch_id, x.batch_year, x.name, b.code from campus_exam_sections x join college_branches b on b.id = x.branch_id where x.id = ? and x.college_id = ?",
                sectionId.toString(), ctx.collegeId().toString());
        if (sec.isEmpty()) throw notFound("Class");
        UUID branch = UUID.fromString((String) sec.get(0).get("branch_id"));
        boolean ok = ctx.role().canSetup() || sectionsOfClassTeacher(ctx).contains(sectionId) || (ctx.role() == ExamRole.TEACHER && isSubjectTeacher(ctx, s.id()) && ctx.sees(branch));
        if (!ok) throw new DomainException("You can change the electives only of your own class or subject", HttpStatus.FORBIDDEN, "EXAM_FORBIDDEN");
        return sec.get(0).get("code") + " · " + sec.get(0).get("batch_year") + " · Section " + sec.get(0).get("name");
    }

    private Subject elective(ExamContext ctx, UUID subjectId) {
        List<Subject> f = jdbc.query("select id, code, name, branch_id, elective from campus_exam_subjects where id = ? and college_id = ?", (rs, i) -> new Subject(UUID.fromString(rs.getString(1)), rs.getString(2),
                rs.getString(3), rs.getString(4) == null ? null : UUID.fromString(rs.getString(4)), rs.getBoolean(5)), subjectId.toString(), ctx.collegeId().toString());
        if (f.isEmpty()) throw notFound("Subject");
        if (!f.get(0).elective()) throw new DomainException("This subject is not an elective. Its papers go to every student of the chosen class.", HttpStatus.CONFLICT, "NOT_ELECTIVE");
        return f.get(0);
    }

    private boolean isSubjectTeacher(ExamContext ctx, UUID subjectId) {
        return count("select count(*) from campus_exam_subject_teachers where subject_id = ? and member_id = ?", subjectId.toString(), ctx.memberId().toString()) > 0;
    }

    private boolean add(ExamContext ctx, Subject s, UUID studentId) {
        int n = jdbc.update("insert ignore into campus_exam_subject_students (subject_id, student_id, college_id, added_by) values (?,?,?,?)", s.id().toString(), studentId.toString(), ctx.collegeId().toString(), ctx.userId().toString());
        if (n > 0) log(ctx, s, studentId, "ADDED");
        return n > 0;
    }

    private boolean remove(ExamContext ctx, Subject s, UUID studentId) {
        int n = jdbc.update("delete from campus_exam_subject_students where subject_id = ? and student_id = ? and college_id = ?", s.id().toString(), studentId.toString(), ctx.collegeId().toString());
        if (n > 0) log(ctx, s, studentId, "REMOVED");
        return n > 0;
    }

    private void log(ExamContext ctx, Subject s, UUID studentId, String action) {
        jdbc.update("insert into campus_exam_registration_log (id, college_id, subject_id, student_id, action, by_user, by_name) values (?,?,?,?,?,?,?)", UUID.randomUUID().toString(), ctx.collegeId().toString(),
                s.id().toString(), studentId.toString(), action, ctx.userId().toString(), ctx.fullName());
    }

    private long count(String sql, Object... args) {
        Long n = jdbc.queryForObject(sql, Long.class, args);
        return n == null ? 0 : n;
    }

    private static DomainException notFound(String what) { return new DomainException(what + " not found", HttpStatus.NOT_FOUND, "NOT_FOUND"); }
}
