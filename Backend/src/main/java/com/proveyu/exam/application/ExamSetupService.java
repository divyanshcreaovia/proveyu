package com.proveyu.exam.application;

import com.proveyu.college.application.AuditService;
import com.proveyu.college.application.BranchUsage;
import com.proveyu.college.application.ProgrammeService;
import com.proveyu.college.domain.CollegeBranch;
import com.proveyu.college.infrastructure.CollegeBranchRepository;
import com.proveyu.exam.domain.ExamModel.*;
import com.proveyu.exam.domain.ExamRole;
import com.proveyu.exam.security.ExamContext;
import com.proveyu.shared.error.DomainException;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.*;

/**
 * What an examination department sets up once: its departments (the college's branches), the sections of each batch, the subjects and the
 * teachers who take them, and which section and semester every student is in. Every query is scoped to the college of the signed-in member.
 */
@Service
@RequiredArgsConstructor
public class ExamSetupService {

    private final JdbcTemplate jdbc;
    private final AuditService audit;
    private final CollegeBranchRepository branches;
    private final BranchUsage branchUsage;
    private final ProgrammeService programmeService;

    // ------------------------------------------------------------------ me + departments
    @Transactional(readOnly = true)
    public MeView me(ExamContext ctx) {
        List<Dept> depts = departments(ctx);
        String c = ctx.collegeId().toString();
        long sections = count("select count(*) from campus_exam_sections where college_id = ?", c);
        long subjects = count("select count(*) from campus_exam_subjects where college_id = ?", c);
        long teachers = count("select count(*) from campus_exam_members where college_id = ? and role = 'TEACHER' and status = 'ACTIVE'", c);
        long students = count("select count(*) from college_students where college_id = ? and deleted_at is null", c);
        long mapped = count("select count(*) from campus_exam_student_profile p join college_students s on s.id = p.student_id where p.college_id = ? and s.deleted_at is null and p.section_id is not null", c);
        ExamRole r = ctx.role();
        return new MeView(ctx.userId(), ctx.fullName(), ctx.email(), r, r.label(), ctx.designation(), ctx.collegeId(), ctx.collegeName(), depts,
                new Permissions(r.canManageStaff(), r.canSetup(), r.canRunExams(), r.canUploadPaper(), r.seesAllDepartments(),
                        count("select count(*) from campus_exam_class_teachers where member_id = ?", ctx.memberId().toString()) > 0),
                new SetupProgress(depts.size(), sections, subjects, teachers, students, mapped),
                count("select count(*) from campus_exam_duties where member_id = ? and ends_at > utc_timestamp() - interval 1 day", ctx.memberId().toString()));
    }

    @Transactional(readOnly = true)
    public List<Dept> departments(ExamContext ctx) {
        List<Dept> all = jdbc.query("""
                select b.id, b.code, b.name, (select count(*) from college_students s where s.branch_id = b.id and s.deleted_at is null)
                  from college_branches b where b.college_id = ? order by b.code""",
                (rs, i) -> new Dept(UUID.fromString(rs.getString(1)), rs.getString(2), rs.getString(3), rs.getLong(4)), ctx.collegeId().toString());
        return all.stream().filter(d -> ctx.sees(d.id())).toList();
    }

    // ------------------------------------------------------------------ departments: the college's branches, the same list the placement cell edits
    @Transactional(readOnly = true)
    public List<DepartmentRow> departmentRows(ExamContext ctx) {
        // the same people as the menu entry; a teacher does not need the placement cell's counts (drives, tests, team) that "used by" carries
        ctx.require(ctx.role().canSetup() || ctx.role() == ExamRole.DEAN || ctx.role() == ExamRole.HOD, "The departments page is for the examination head, coordinator, dean and HOD");
        return departments(ctx).stream().map(d -> row(ctx, d)).toList();
    }

    @Transactional
    public DepartmentRow addDepartment(ExamContext ctx, DepartmentRequest r) {
        ctx.require(ctx.role().canSetup(), "Only the examination head or coordinator can add departments");
        String code = r.code().trim().toUpperCase(Locale.ROOT);
        if (branches.existsByCollegeIdAndCodeIgnoreCase(ctx.collegeId(), code)) {
            throw new DomainException("Department code " + code + " already exists", HttpStatus.CONFLICT, "DUPLICATE_BRANCH");
        }
        CollegeBranch b = branches.saveAndFlush(CollegeBranch.builder().collegeId(ctx.collegeId()).code(code).name(r.name().trim()).build());
        audit.log(ctx.collegeId(), ctx.userId(), ctx.fullName(), "BRANCH_ADDED", "BRANCH", b.getId(), "Added department " + code + " (examination portal)", null);
        return rowOf(ctx, b.getId());
    }

    @Transactional
    public DepartmentRow updateDepartment(ExamContext ctx, UUID id, DepartmentRequest r) {
        ctx.require(ctx.role().canSetup(), "Only the examination head or coordinator can change departments");
        CollegeBranch b = branches.findByIdAndCollegeId(id, ctx.collegeId()).orElseThrow(() -> new DomainException("Department not found", HttpStatus.NOT_FOUND, "NOT_FOUND"));
        String code = r.code().trim().toUpperCase(Locale.ROOT);
        branches.findByCollegeIdAndCodeIgnoreCase(ctx.collegeId(), code).filter(x -> !x.getId().equals(id)).ifPresent(x -> {
            throw new DomainException("Department code " + code + " already exists", HttpStatus.CONFLICT, "DUPLICATE_BRANCH");
        });
        String before = b.getCode();
        b.setCode(code);
        b.setName(r.name().trim());
        branches.saveAndFlush(b); // read back with JDBC below
        audit.log(ctx.collegeId(), ctx.userId(), ctx.fullName(), "BRANCH_UPDATED", "BRANCH", id, "Changed department " + before + (before.equals(code) ? "" : " to " + code) + " (examination portal)", null);
        return rowOf(ctx, id);
    }

    /** Deletes a department nothing uses any more (students, exam sections, subjects, papers, notices, staff, drives, tests, team scopes). */
    @Transactional
    public void deleteDepartment(ExamContext ctx, UUID id) {
        ctx.require(ctx.role().canSetup(), "Only the examination head or coordinator can delete departments");
        CollegeBranch b = branches.findByIdAndCollegeId(id, ctx.collegeId()).orElseThrow(() -> new DomainException("Department not found", HttpStatus.NOT_FOUND, "NOT_FOUND"));
        List<String> uses = branchUsage.uses(ctx.collegeId(), id);
        if (!uses.isEmpty()) {
            throw new DomainException("Department " + b.getCode() + " is still used by " + String.join(", ", uses) + ". Move or remove those first.", HttpStatus.CONFLICT, "BRANCH_IN_USE");
        }
        branches.delete(b);
        branches.flush();
        audit.log(ctx.collegeId(), ctx.userId(), ctx.fullName(), "BRANCH_DELETED", "BRANCH", id, "Deleted department " + b.getCode() + " (examination portal)", null);
    }

    private DepartmentRow rowOf(ExamContext ctx, UUID id) {
        return departments(ctx).stream().filter(d -> d.id().equals(id)).findFirst().map(d -> row(ctx, d))
                .orElseThrow(() -> new DomainException("Department not found", HttpStatus.NOT_FOUND, "NOT_FOUND"));
    }

    private DepartmentRow row(ExamContext ctx, Dept d) {
        String id = d.id().toString();
        return new DepartmentRow(d.id(), d.code(), d.name(), d.students(),
                count("select count(*) from campus_exam_sections where branch_id = ?", id), count("select count(*) from campus_exam_subjects where branch_id = ?", id),
                branchUsage.uses(ctx.collegeId(), d.id()));
    }

    // ------------------------------------------------------------------ sections
    @Transactional(readOnly = true)
    public List<SectionView> sections(ExamContext ctx, UUID branchId, Integer batchYear) {
        StringBuilder sql = new StringBuilder("""
                select x.id, x.branch_id, b.code, x.batch_year, x.name,
                       (select count(*) from campus_exam_student_profile p join college_students s on s.id = p.student_id
                         where p.section_id = x.id and s.deleted_at is null)
                  from campus_exam_sections x join college_branches b on b.id = x.branch_id where x.college_id = ?""");
        List<Object> args = new ArrayList<>(List.of(ctx.collegeId().toString()));
        if (branchId != null) { sql.append(" and x.branch_id = ?"); args.add(branchId.toString()); }
        if (batchYear != null) { sql.append(" and x.batch_year = ?"); args.add(batchYear); }
        sql.append(" order by b.code, x.batch_year desc, x.name");
        return jdbc.query(sql.toString(), (rs, i) -> new SectionView(UUID.fromString(rs.getString(1)), UUID.fromString(rs.getString(2)), rs.getString(3),
                rs.getInt(4), rs.getString(5), rs.getLong(6)), args.toArray()).stream().filter(s -> ctx.sees(s.branchId())).toList();
    }

    @Transactional
    public List<SectionView> createSections(ExamContext ctx, CreateSectionsRequest r) {
        ctx.require(ctx.role().canSetup(), "Only the examination head or coordinator can set up sections");
        requireBranch(ctx, r.branchId());
        Set<String> names = new LinkedHashSet<>();
        for (String n : r.names()) { String t = n.trim(); if (!t.isEmpty()) names.add(t); }
        if (names.isEmpty()) throw new DomainException("Enter at least one section name, for example A", HttpStatus.BAD_REQUEST, "NAME_REQUIRED");
        int created = 0;
        for (String n : names) {
            try {
                jdbc.update("insert into campus_exam_sections (id, college_id, branch_id, batch_year, name) values (?,?,?,?,?)", UUID.randomUUID().toString(),
                        ctx.collegeId().toString(), r.branchId().toString(), r.batchYear(), n);
                created++;
            } catch (DuplicateKeyException e) { /* already there: creating "A, B, C" again is harmless */ }
        }
        if (created > 0) audit.log(ctx.collegeId(), ctx.userId(), ctx.fullName(), "EXAM_SECTIONS_CREATED", "EXAM_SECTION", null,
                "Added sections " + String.join(", ", names) + " for batch " + r.batchYear(), null);
        return sections(ctx, r.branchId(), r.batchYear());
    }

    @Transactional
    public void renameSection(ExamContext ctx, UUID id, String name) {
        ctx.require(ctx.role().canSetup(), "Only the examination head or coordinator can change sections");
        ownSection(ctx, id);
        try {
            jdbc.update("update campus_exam_sections set name = ? where id = ? and college_id = ?", name.trim(), id.toString(), ctx.collegeId().toString());
        } catch (DuplicateKeyException e) {
            throw new DomainException("This department and batch already has a section with that name", HttpStatus.CONFLICT, "SECTION_EXISTS");
        }
    }

    @Transactional
    public void deleteSection(ExamContext ctx, UUID id) {
        ctx.require(ctx.role().canSetup(), "Only the examination head or coordinator can delete sections");
        ownSection(ctx, id);
        long used = count("select count(*) from campus_exam_paper_audience where section_id = ?", id.toString());
        if (used > 0) throw new DomainException("This section is used by an exam paper. Change the paper first.", HttpStatus.CONFLICT, "SECTION_IN_USE");
        long n = count("select count(*) from campus_exam_student_profile p join college_students s on s.id = p.student_id where p.section_id = ? and s.deleted_at is null", id.toString());
        if (n > 0) throw new DomainException(n + " students are in this section. Move them to another section first.", HttpStatus.CONFLICT, "SECTION_IN_USE");
        jdbc.update("delete from campus_exam_sections where id = ? and college_id = ?", id.toString(), ctx.collegeId().toString());
    }

    // ------------------------------------------------------------------ subjects
    @Transactional(readOnly = true)
    public List<SubjectView> subjects(ExamContext ctx) {
        Map<UUID, List<TeacherRef>> teachers = new HashMap<>();
        jdbc.query("""
                select st.subject_id, m.id, u.full_name from campus_exam_subject_teachers st
                  join campus_exam_members m on m.id = st.member_id join users u on u.id = m.user_id where st.college_id = ? order by u.full_name""", rs -> {
            teachers.computeIfAbsent(UUID.fromString(rs.getString(1)), k -> new ArrayList<>()).add(new TeacherRef(UUID.fromString(rs.getString(2)), rs.getString(3)));
        }, ctx.collegeId().toString());
        List<SubjectView> all = jdbc.query("""
                select s.id, s.code, s.name, s.branch_id, b.code, s.semester, s.active, s.elective, (select count(*) from campus_exam_subject_students x where x.subject_id = s.id)
                  from campus_exam_subjects s left join college_branches b on b.id = s.branch_id
                 where s.college_id = ? order by s.code""", (rs, i) -> new SubjectView(UUID.fromString(rs.getString(1)), rs.getString(2), rs.getString(3),
                rs.getString(4) == null ? null : UUID.fromString(rs.getString(4)), rs.getString(5), (Integer) rs.getObject(6), rs.getBoolean(7), List.of(), rs.getBoolean(8), rs.getLong(9)),
                ctx.collegeId().toString());
        return all.stream().filter(s -> s.branchId() == null || ctx.sees(s.branchId()))
                .map(s -> new SubjectView(s.id(), s.code(), s.name(), s.branchId(), s.branchCode(), s.semester(), s.active(), teachers.getOrDefault(s.id(), List.of()), s.elective(), s.registered())).toList();
    }

    @Transactional
    public void createSubject(ExamContext ctx, SubjectRequest r) {
        ctx.require(ctx.role().canSetup(), "Only the examination head or coordinator can add subjects");
        if (r.branchId() != null) requireBranch(ctx, r.branchId());
        try {
            jdbc.update("insert into campus_exam_subjects (id, college_id, code, name, branch_id, semester, elective) values (?,?,?,?,?,?,?)", UUID.randomUUID().toString(),
                    ctx.collegeId().toString(), r.code().trim().toUpperCase(Locale.ROOT), r.name().trim(), r.branchId() == null ? null : r.branchId().toString(), r.semester(), Boolean.TRUE.equals(r.elective()));
        } catch (DuplicateKeyException e) {
            throw new DomainException("A subject with the code " + r.code().trim().toUpperCase(Locale.ROOT) + " already exists", HttpStatus.CONFLICT, "SUBJECT_EXISTS");
        }
        audit.log(ctx.collegeId(), ctx.userId(), ctx.fullName(), "EXAM_SUBJECT_ADDED", "EXAM_SUBJECT", null, "Added subject " + r.code().trim().toUpperCase(Locale.ROOT) + " " + r.name().trim(), null);
    }

    @Transactional
    public void updateSubject(ExamContext ctx, UUID id, SubjectRequest r) {
        ctx.require(ctx.role().canSetup(), "Only the examination head or coordinator can change subjects");
        ownSubject(ctx, id);
        if (r.branchId() != null) requireBranch(ctx, r.branchId());
        try {
            jdbc.update("update campus_exam_subjects set code = ?, name = ?, branch_id = ?, semester = ?, elective = ? where id = ? and college_id = ?", r.code().trim().toUpperCase(Locale.ROOT),
                    r.name().trim(), r.branchId() == null ? null : r.branchId().toString(), r.semester(), Boolean.TRUE.equals(r.elective()), id.toString(), ctx.collegeId().toString());
        } catch (DuplicateKeyException e) {
            throw new DomainException("A subject with this code already exists", HttpStatus.CONFLICT, "SUBJECT_EXISTS");
        }
    }

    @Transactional
    public void deleteSubject(ExamContext ctx, UUID id) {
        ctx.require(ctx.role().canSetup(), "Only the examination head or coordinator can delete subjects");
        ownSubject(ctx, id);
        if (count("select count(*) from campus_exam_papers where subject_id = ?", id.toString()) > 0) {
            throw new DomainException("This subject has exam papers. Delete them first.", HttpStatus.CONFLICT, "SUBJECT_IN_USE");
        }
        jdbc.update("delete from campus_exam_subjects where id = ? and college_id = ?", id.toString(), ctx.collegeId().toString());
    }

    /** Replaces the teachers of a subject. Only active teachers of this college are accepted. */
    @Transactional
    public void setTeachers(ExamContext ctx, UUID subjectId, List<UUID> memberIds) {
        ctx.require(ctx.role().canSetup(), "Only the examination head or coordinator can assign teachers");
        ownSubject(ctx, subjectId);
        List<UUID> ids = memberIds.stream().distinct().toList();
        for (UUID m : ids) {
            long ok = count("select count(*) from campus_exam_members where id = ? and college_id = ? and status = 'ACTIVE' and role in ('TEACHER','HOD')", m.toString(), ctx.collegeId().toString());
            if (ok == 0) throw new DomainException("Only active teachers of this college can take a subject", HttpStatus.BAD_REQUEST, "BAD_TEACHER");
        }
        jdbc.update("delete from campus_exam_subject_teachers where subject_id = ?", subjectId.toString());
        for (UUID m : ids) jdbc.update("insert into campus_exam_subject_teachers (id, college_id, subject_id, member_id) values (?,?,?,?)", UUID.randomUUID().toString(),
                ctx.collegeId().toString(), subjectId.toString(), m.toString());
    }

    // ------------------------------------------------------------------ students: section and semester
    /** year: "1".."8", "final" or "passed" (empty = every year); programme: the degree as listed (empty = every programme). */
    @Transactional(readOnly = true)
    public Page<StudentRow> students(ExamContext ctx, String q, UUID branchId, Integer batchYear, UUID sectionId, boolean unassigned, String year, String programme, int page, int size) {
        int sz = Math.max(1, Math.min(size, 200)), pg = Math.max(0, page);
        boolean yearFilter = year != null && !year.isBlank(), progFilter = programme != null && !programme.isBlank();
        List<Object> args = new ArrayList<>();
        String where = studentWhere(ctx, q, branchId, batchYear, sectionId, unassigned, args);
        String from = " from college_students s join college_branches b on b.id = s.branch_id left join campus_exam_student_profile p on p.student_id = s.id left join campus_exam_sections x on x.id = p.section_id";
        String cols = "select s.id, s.roll_number, concat(s.first_name,' ',coalesce(s.last_name,'')), s.branch_id, b.code, s.batch_year, s.degree, p.section_id, x.name, p.semester, p.course_years";
        Map<String, Integer> lengths = programmeService.lengths(ctx.collegeId());
        LocalDate today = LocalDate.now();
        int month = startMonth(ctx.collegeId());
        if (!yearFilter && !progFilter) {
            long total = count("select count(*)" + from + where, args.toArray());
            List<Object> pageArgs = new ArrayList<>(args);
            pageArgs.add(sz);
            pageArgs.add(pg * sz);
            List<StudentRow> rows = jdbc.query(cols + from + where + " order by s.roll_number limit ? offset ?", (rs, i) -> row(rs, lengths, today, month), pageArgs.toArray());
            return new Page<>(rows, total, pg, sz);
        }
        // the year of study is worked out (batch, course length, today), so a year or programme filter looks at every matching student and pages the result
        String pk = ProgrammeService.key(programme);
        List<StudentRow> all = jdbc.query(cols + from + where + " order by s.roll_number", (rs, i) -> row(rs, lengths, today, month), args.toArray()).stream()
                .filter(r -> !yearFilter || matchesYear(r, year))
                .filter(r -> !progFilter || ProgrammeService.key(r.degree()).equals(pk))
                .toList();
        int from0 = Math.min(all.size(), pg * sz);
        return new Page<>(all.subList(from0, Math.min(all.size(), from0 + sz)), all.size(), pg, sz);
    }

    /** How many of the students (with the same search / department / batch / section filter) are in each year, and in each programme: the numbers on the filter chips. */
    public record StudentSummary(long total, long[] years, long finalYear, long passed, List<ProgrammeCount> programmes) {}
    public record ProgrammeCount(String name, long students) {}

    @Transactional(readOnly = true)
    public StudentSummary studentSummary(ExamContext ctx, String q, UUID branchId, Integer batchYear, UUID sectionId, boolean unassigned) {
        List<Object> args = new ArrayList<>();
        String where = studentWhere(ctx, q, branchId, batchYear, sectionId, unassigned, args);
        String from = " from college_students s join college_branches b on b.id = s.branch_id left join campus_exam_student_profile p on p.student_id = s.id left join campus_exam_sections x on x.id = p.section_id";
        Map<String, Integer> lengths = programmeService.lengths(ctx.collegeId());
        LocalDate today = LocalDate.now();
        int month = startMonth(ctx.collegeId());
        List<StudentRow> all = jdbc.query("select s.id, s.roll_number, concat(s.first_name,' ',coalesce(s.last_name,'')), s.branch_id, b.code, s.batch_year, s.degree, p.section_id, x.name, p.semester, p.course_years"
                + from + where, (rs, i) -> row(rs, lengths, today, month), args.toArray());
        long[] years = new long[9];
        long fin = 0, passed = 0;
        Map<String, long[]> progs = new LinkedHashMap<>();
        Map<String, String> names = new HashMap<>();
        for (StudentRow r : all) {
            if (r.yearOfStudy() == 0) passed++; else years[Math.min(8, r.yearOfStudy())]++;
            if (r.finalYear()) fin++;
            String k = ProgrammeService.key(r.degree());
            progs.computeIfAbsent(k, x -> new long[1])[0]++;
            names.merge(k, r.degree() == null ? "" : r.degree().trim(), (o, n) -> o);
        }
        List<ProgrammeCount> pc = new ArrayList<>();
        progs.forEach((k, v) -> { if (!k.isEmpty()) pc.add(new ProgrammeCount(names.get(k), v[0])); });
        pc.sort(Comparator.comparingLong(ProgrammeCount::students).reversed().thenComparing(ProgrammeCount::name));
        return new StudentSummary(all.size(), years, fin, passed, pc);
    }

    private static boolean matchesYear(StudentRow r, String year) {
        String y = year.trim().toLowerCase(Locale.ROOT);
        if (y.equals("final")) return r.finalYear();
        if (y.equals("passed")) return r.yearOfStudy() == 0;
        try { return r.yearOfStudy() == Integer.parseInt(y); } catch (NumberFormatException e) { return false; }
    }

    private String studentWhere(ExamContext ctx, String q, UUID branchId, Integer batchYear, UUID sectionId, boolean unassigned, List<Object> args) {
        StringBuilder where = new StringBuilder(" where s.college_id = ? and s.deleted_at is null");
        args.add(ctx.collegeId().toString());
        if (!ctx.role().seesAllDepartments() && !ctx.departmentIds().isEmpty()) {
            where.append(" and s.branch_id in (").append(String.join(",", Collections.nCopies(ctx.departmentIds().size(), "?"))).append(")");
            ctx.departmentIds().forEach(d -> args.add(d.toString()));
        }
        if (q != null && !q.isBlank()) {
            where.append(" and (s.roll_number like ? or s.first_name like ? or s.last_name like ? or concat(s.first_name,' ',s.last_name) like ?)");
            String like = "%" + q.trim() + "%";
            for (int i = 0; i < 4; i++) args.add(like);
        }
        if (branchId != null) { where.append(" and s.branch_id = ?"); args.add(branchId.toString()); }
        if (batchYear != null) { where.append(" and s.batch_year = ?"); args.add(batchYear); }
        if (sectionId != null) { where.append(" and p.section_id = ?"); args.add(sectionId.toString()); }
        if (unassigned) where.append(" and p.section_id is null");
        return where.toString();
    }

    private static StudentRow row(java.sql.ResultSet rs, Map<String, Integer> lengths, LocalDate today, int month) throws java.sql.SQLException {
        int batch = rs.getInt(6);
        String degree = rs.getString(7);
        Integer set = (Integer) rs.getObject(11);
        int years = AcademicYear.courseYears(degree, set, lengths);
        int year = AcademicYear.yearOfStudy(batch, years, today, month);
        return new StudentRow(UUID.fromString(rs.getString(1)), rs.getString(2), rs.getString(3).trim(), UUID.fromString(rs.getString(4)), rs.getString(5), batch,
                year, AcademicYear.isFinalYear(year, years),
                rs.getString(8) == null ? null : UUID.fromString(rs.getString(8)), rs.getString(9), (Integer) rs.getObject(10), degree, years, set != null && set >= 1 && set <= 8);
    }

    /** Sets (or clears) the section and semester of many students at once, chosen by id or by roll number. A student whose department or batch does not match the section is skipped with a reason. */
    @Transactional
    public AssignResult assign(ExamContext ctx, AssignRequest r) {
        ctx.require(ctx.role().canSetup(), "Only the examination head or coordinator can set sections, semesters and course lengths");
        boolean wantsSection = r.sectionId() != null || r.clearSection(), wantsSemester = r.semester() != null || r.clearSemester();
        boolean wantsCourse = r.courseYears() != null || r.clearCourseYears();
        if (!wantsSection && !wantsSemester && !wantsCourse) throw new DomainException("Choose a section, a semester or a course length to set", HttpStatus.BAD_REQUEST, "NOTHING_TO_SET");
        Map<String, Object> section = null;
        if (r.sectionId() != null) {
            List<Map<String, Object>> found = jdbc.queryForList("select branch_id, batch_year, name from campus_exam_sections where id = ? and college_id = ?", r.sectionId().toString(), ctx.collegeId().toString());
            if (found.isEmpty()) throw new DomainException("Section not found", HttpStatus.NOT_FOUND, "NOT_FOUND");
            section = found.get(0);
        }
        List<String> skipped = new ArrayList<>();
        Map<String, Map<String, Object>> students = new LinkedHashMap<>();
        if (r.studentIds() != null && !r.studentIds().isEmpty()) {
            for (UUID id : new LinkedHashSet<>(r.studentIds())) {
                List<Map<String, Object>> f = jdbc.queryForList("select id, roll_number, branch_id, batch_year from college_students where id = ? and college_id = ? and deleted_at is null", id.toString(), ctx.collegeId().toString());
                if (f.isEmpty()) skipped.add("A selected student was not found"); else students.put(String.valueOf(f.get(0).get("id")), f.get(0));
            }
        }
        if (r.rolls() != null) {
            for (String roll : new LinkedHashSet<>(r.rolls())) {
                String t = roll == null ? "" : roll.trim();
                if (t.isEmpty()) continue;
                List<Map<String, Object>> f = jdbc.queryForList("select id, roll_number, branch_id, batch_year from college_students where roll_number = ? and college_id = ? and deleted_at is null", t, ctx.collegeId().toString());
                if (f.isEmpty()) skipped.add(t + ": no such student"); else students.put(String.valueOf(f.get(0).get("id")), f.get(0));
            }
        }
        int updated = 0;
        for (Map<String, Object> s : students.values()) {
            String roll = String.valueOf(s.get("roll_number"));
            UUID branch = UUID.fromString(String.valueOf(s.get("branch_id")));
            if (!ctx.sees(branch)) { skipped.add(roll + ": not in your department"); continue; }
            if (section != null && (!String.valueOf(section.get("branch_id")).equals(branch.toString()) || ((Number) section.get("batch_year")).intValue() != ((Number) s.get("batch_year")).intValue())) {
                skipped.add(roll + ": belongs to another department or batch than section " + section.get("name"));
                continue;
            }
            jdbc.update("insert into campus_exam_student_profile (student_id, college_id) values (?, ?) on duplicate key update college_id = college_id", String.valueOf(s.get("id")), ctx.collegeId().toString());
            if (wantsSection) jdbc.update("update campus_exam_student_profile set section_id = ? where student_id = ?", r.clearSection() ? null : r.sectionId().toString(), String.valueOf(s.get("id")));
            if (wantsSemester) jdbc.update("update campus_exam_student_profile set semester = ? where student_id = ?", r.clearSemester() ? null : r.semester(), String.valueOf(s.get("id")));
            if (wantsCourse) jdbc.update("update campus_exam_student_profile set course_years = ? where student_id = ?", r.clearCourseYears() ? null : r.courseYears(), String.valueOf(s.get("id")));
            updated++;
        }
        if (updated > 0) audit.log(ctx.collegeId(), ctx.userId(), ctx.fullName(), "EXAM_STUDENTS_MAPPED", "EXAM_STUDENT", null,
                "Set section, semester or course length for " + updated + " students", null);
        return new AssignResult(updated, skipped);
    }

    // ------------------------------------------------------------------ settings: the month the academic year starts in
    @Transactional(readOnly = true)
    public ExamSettings settings(ExamContext ctx) { return new ExamSettings(startMonth(ctx.collegeId())); }

    @Transactional
    public ExamSettings updateSettings(ExamContext ctx, ExamSettingsRequest r) {
        ctx.require(ctx.role().canSetup(), "Only the examination head or coordinator can change the settings");
        jdbc.update("insert into campus_exam_settings (college_id, academic_year_start_month) values (?, ?) on duplicate key update academic_year_start_month = values(academic_year_start_month)",
                ctx.collegeId().toString(), r.academicYearStartMonth());
        audit.log(ctx.collegeId(), ctx.userId(), ctx.fullName(), "EXAM_SETTINGS_CHANGED", "EXAM_SETTINGS", null, "The academic year now starts in month " + r.academicYearStartMonth(), null);
        return new ExamSettings(r.academicYearStartMonth());
    }

    /** The month the college's academic year starts in (June when it has not chosen). */
    public int startMonth(UUID collegeId) {
        List<Integer> m = jdbc.query("select academic_year_start_month from campus_exam_settings where college_id = ?", (rs, i) -> rs.getInt(1), collegeId.toString());
        return m.isEmpty() ? AcademicYear.DEFAULT_START_MONTH : AcademicYear.validMonth(m.get(0));
    }

    // ------------------------------------------------------------------ helpers
    public record Page<T>(List<T> content, long total, int page, int size) {}

    private long count(String sql, Object... args) {
        Long n = jdbc.queryForObject(sql, Long.class, args);
        return n == null ? 0 : n;
    }

    private void requireBranch(ExamContext ctx, UUID branchId) {
        long ok = count("select count(*) from college_branches where id = ? and college_id = ?", branchId.toString(), ctx.collegeId().toString());
        if (ok == 0) throw new DomainException("Department not found", HttpStatus.NOT_FOUND, "NOT_FOUND");
        if (!ctx.sees(branchId)) throw new DomainException("This department is not yours", HttpStatus.FORBIDDEN, "EXAM_FORBIDDEN");
    }

    private void ownSection(ExamContext ctx, UUID id) {
        if (count("select count(*) from campus_exam_sections where id = ? and college_id = ?", id.toString(), ctx.collegeId().toString()) == 0)
            throw new DomainException("Section not found", HttpStatus.NOT_FOUND, "NOT_FOUND");
    }

    private void ownSubject(ExamContext ctx, UUID id) {
        if (count("select count(*) from campus_exam_subjects where id = ? and college_id = ?", id.toString(), ctx.collegeId().toString()) == 0)
            throw new DomainException("Subject not found", HttpStatus.NOT_FOUND, "NOT_FOUND");
    }
}
