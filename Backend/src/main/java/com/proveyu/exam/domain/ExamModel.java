package com.proveyu.exam.domain;

import jakarta.validation.constraints.*;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Request and response bodies of the Campus Examination portal. */
public final class ExamModel {
    private ExamModel() {}

    // ------------------------------------------------------------------ platform admin: the first account of a college
    public record CreateExamHeadRequest(@NotNull UUID collegeId, @NotBlank @Size(max = 150) String fullName, @NotBlank @Email @Size(max = 190) String email,
                                        @Size(max = 150) String designation, @NotBlank @Size(min = 8, max = 100) String password) {}

    public record ExamAccountRow(UUID userId, UUID memberId, String fullName, String email, String role, String designation, UUID collegeId,
                                 String collegeName, String status, boolean active, Instant lastLoginAt, Instant createdAt) {}

    // ------------------------------------------------------------------ staff
    public record CreateStaffRequest(@NotBlank @Size(max = 150) String fullName, @NotBlank @Email @Size(max = 190) String email, @NotNull ExamRole role,
                                     @Size(max = 150) String designation, List<UUID> departmentIds) {}

    public record UpdateStaffRequest(@NotNull ExamRole role, @Size(max = 150) String designation, List<UUID> departmentIds) {}

    public record StaffRow(UUID memberId, UUID userId, String fullName, String email, ExamRole role, String roleLabel, String designation,
                           List<UUID> departmentIds, List<String> departments, String status, Instant lastLoginAt, Instant createdAt) {}

    /** The temporary password is shown once, when the account is created or its password reset. */
    public record StaffCreated(StaffRow staff, String temporaryPassword) {}

    // ------------------------------------------------------------------ me
    public record Dept(UUID id, String code, String name, long students) {}

    /** A department on the Departments page: its size, and what still uses it (empty = it can be deleted). The same list as the placement cell's branches. */
    public record DepartmentRow(UUID id, String code, String name, long students, long sections, long subjects, List<String> usedBy) {}

    public record DepartmentRequest(@NotBlank @Size(max = 30)
                                    @Pattern(regexp = "^[A-Za-z0-9_-]+$", message = "Letters, numbers, - and _ only") String code,
                                    @NotBlank @Size(max = 150) String name) {}

    public record Permissions(boolean manageStaff, boolean setup, boolean runExams, boolean uploadPaper, boolean allDepartments, boolean classTeacher) {}

    public record SetupProgress(long departments, long sections, long subjects, long teachers, long students, long studentsMapped) {}

    public record MeView(UUID userId, String fullName, String email, ExamRole role, String roleLabel, String designation, UUID collegeId, String collegeName,
                         List<Dept> departments, Permissions permissions, SetupProgress setup, long dutyCount) {}

    // ------------------------------------------------------------------ sections
    public record SectionView(UUID id, UUID branchId, String branchCode, int batchYear, String name, long students) {}

    public record CreateSectionsRequest(@NotNull UUID branchId, @NotNull @Min(2000) @Max(2100) Integer batchYear, @NotEmpty @Size(max = 20) List<@NotBlank @Size(max = 40) String> names) {}

    public record RenameSectionRequest(@NotBlank @Size(max = 40) String name) {}

    // ------------------------------------------------------------------ subjects
    public record TeacherRef(UUID memberId, String name) {}

    public record SubjectView(UUID id, String code, String name, UUID branchId, String branchCode, Integer semester, boolean active, List<TeacherRef> teachers, boolean elective,
                              long registered) {}

    public record SubjectRequest(@NotBlank @Size(max = 30) String code, @NotBlank @Size(max = 150) String name, UUID branchId, @Min(1) @Max(12) Integer semester, Boolean elective) {}

    public record TeachersRequest(@NotNull List<UUID> memberIds) {}

    // ------------------------------------------------------------------ students
    /** courseYears = how long this student's course is; courseYearsSet = the examination office set it (otherwise it comes from the degree text). */
    public record StudentRow(UUID id, String rollNumber, String name, UUID branchId, String branchCode, int batchYear, int yearOfStudy, boolean finalYear,
                             UUID sectionId, String sectionName, Integer semester, String degree, int courseYears, boolean courseYearsSet) {}

    public record AssignRequest(List<UUID> studentIds, List<String> rolls, UUID sectionId, @Min(1) @Max(12) Integer semester, boolean clearSection, boolean clearSemester,
                                @Min(1) @Max(8) Integer courseYears, boolean clearCourseYears) {}

    /** The settings of the examination portal for the college. */
    public record ExamSettings(int academicYearStartMonth) {}

    public record ExamSettingsRequest(@Min(1) @Max(12) int academicYearStartMonth) {}

    public record AssignResult(int updated, List<String> skipped) {}

    // ------------------------------------------------------------------ exam cycles and papers
    public enum CycleKind {
        SESSIONAL_1("Sessional 1"), SESSIONAL_2("Sessional 2"), MID_SEMESTER("Mid semester"), END_SEMESTER("End semester"), PRE_FINAL("Pre-final"), OTHER("Other");
        private final String label;
        CycleKind(String label) { this.label = label; }
        public String label() { return label; }
    }

    public record CycleRequest(@NotBlank @Size(max = 150) String name, @NotNull CycleKind kind, @NotBlank @Pattern(regexp = "\\d{4}-\\d{2}", message = "Academic year looks like 2026-27") String academicYear) {}

    public record CycleRow(UUID id, String name, CycleKind kind, String kindLabel, String academicYear, String status, int papers, int approved, Instant firstStart,
                           Instant lastEnd, Instant publishedAt) {}

    /** A department and batch, in all sections (empty list) or only the listed sections. */
    public record AudienceRule(@NotNull UUID branchId, @NotNull @Min(2000) @Max(2100) Integer batchYear, List<UUID> sectionIds) {}

    public record Proctoring(boolean camera, boolean voice, boolean tabSwitch, boolean screen, boolean fullscreen, Integer maxTabWarnings, Integer maxAiWarnings) {}

    public record PaperRequest(@NotNull UUID subjectId, @NotNull Instant startsAt, @NotNull Instant endsAt, List<@jakarta.validation.Valid AudienceRule> audience,
                               @NotNull Proctoring proctoring) {}

    public record AudienceView(UUID branchId, String branchCode, int batchYear, List<UUID> sectionIds, List<String> sectionNames) {}

    public record PaperView(UUID id, UUID cycleId, UUID subjectId, String subjectCode, String subjectName, Instant startsAt, Instant endsAt, Integer durationMinutes,
                            Integer maxMarks, Integer questions, String status, String reviewNote, UUID testId, String uploadedBy, List<AudienceView> audience, long students,
                            Proctoring proctoring, boolean mine, boolean canUpload, boolean elective) {}

    public record CycleDetail(CycleRow cycle, List<PaperView> papers) {}

    /** Students who now belong to a published round (they joined, or were put in a section, after it was published) but were not given its papers. Only papers that have not ended count. */
    /** The result of locking every paper of a round in one go: what was locked and, for the others, why not. */
    public record LockOutcome(UUID paperId, String subjectCode, boolean locked, boolean alreadyLocked, String reason) {}
    public record LatePaper(UUID paperId, String subjectCode, int students) {}
    public record LateView(UUID cycleId, String cycleName, int students, List<LatePaper> papers) {}
    public record LateAdded(int students, int papers) {}

    public record PaperCount(UUID paperId, String subjectCode, long students) {}

    /** What publishing the cycle would do right now: the reasons it cannot be published yet, and how many students each paper reaches. */
    public record PublishCheck(boolean ready, List<String> blockers, List<PaperCount> papers, long totalStudents) {}

    public record RejectRequest(@Size(max = 500) String note) {}

    // ------------------------------------------------------------------ exam day: monitor, marks, results
    /** One paper of a published round as the results page shows it: who took it, what is left to mark, and where the marks stand. */
    public record PaperResultRow(UUID paperId, UUID cycleId, String subjectCode, String subjectName, Instant startsAt, Instant endsAt, long assigned, int notStarted, int inProgress,
                                 int submitted, int pendingReview, Integer averagePercent, boolean locked, boolean released) {}

    public record ReleaseRequest(List<UUID> paperIds, boolean release) {}

    public record ExtendRequest(@Min(1) @Max(120) int minutes) {}

    public record MarksRequest(@NotEmpty java.util.Map<String, java.math.BigDecimal> marks) {}

    // ------------------------------------------------------------------ classes, class teachers and elective registration
    /** A class is a section of a department and batch. */
    public record ClassRow(UUID sectionId, UUID branchId, String branchCode, int batchYear, String name, long students, UUID classTeacherId, String classTeacherName, boolean mine) {}

    public record ClassTeacherRequest(UUID memberId) {}

    public record RegisteredStudent(UUID id, String rollNumber, String name, String branchCode, int batchYear, String sectionName) {}

    public record ClassStudent(UUID studentId, String rollNumber, String name, boolean registered) {}

    /** The students of a class for one elective: who took it and who did not. */
    public record ClassRegistration(UUID subjectId, String subjectCode, String subjectName, UUID sectionId, String sectionLabel, List<ClassStudent> students, long registered) {}

    public record SetRegistrationRequest(@NotNull List<UUID> studentIds) {}

    public record RegisterRequest(List<UUID> studentIds, List<String> rolls) {}

    public record AddToPaperRequest(@NotNull UUID studentId) {}

    // ------------------------------------------------------------------ notices, labs and seats
    public enum NoticeScope { ALL, CYCLE, PAPER, RULES }

    public record NoticeFile(UUID id, String name, long size) {}

    public record NoticeRow(UUID id, String title, String body, NoticeScope scope, String scopeLabel, int recipients, int read, List<NoticeFile> files, String createdBy, Instant createdAt) {}

    public record StudentNotice(UUID id, String title, String body, String from, List<NoticeFile> files, Instant createdAt, boolean read) {}

    public record LabView(UUID id, String name, int capacity) {}

    public record LabRequest(@NotBlank @Size(max = 100) String name, @Min(1) @Max(2000) int capacity) {}

    public record SeatRow(UUID studentId, String rollNumber, String name, String sectionName, UUID labId, String labName, Integer seatNo) {}

    public record SeatingView(UUID paperId, String subjectCode, String subjectName, Instant startsAt, Instant endsAt, List<SeatRow> students, List<LabView> labs, int seated, int unseated,
                              Instant sentAt) {}

    public record AutoSeatRequest(@NotEmpty List<UUID> labIds, boolean reshuffle) {}
}
