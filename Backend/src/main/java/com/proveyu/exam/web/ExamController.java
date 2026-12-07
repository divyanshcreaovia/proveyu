package com.proveyu.exam.web;

import com.proveyu.exam.application.ExamSetupService;
import com.proveyu.exam.application.ExamSetupService.Page;
import com.proveyu.exam.application.ExamStaffService;
import com.proveyu.exam.domain.ExamModel.*;
import com.proveyu.exam.security.ExamContext;
import com.proveyu.shared.response.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/** Campus Examination portal: the signed-in member, the staff, and the one-time setup (departments, sections, subjects, students). */
@Tag(name = "Examination portal")
@RestController
@RequestMapping("/api/v1/exam")
@PreAuthorize("hasRole('EXAM_STAFF')")
@RequiredArgsConstructor
public class ExamController {
    private final ExamSetupService setup;
    private final ExamStaffService staff;
    private final com.proveyu.exam.application.ExamRegistrationService registrations;

    @GetMapping("/me")
    public ApiResponse<MeView> me(ExamContext ctx) {
        return ApiResponse.success(setup.me(ctx), "OK");
    }

    @GetMapping("/departments")
    public ApiResponse<List<Dept>> departments(ExamContext ctx) {
        return ApiResponse.success(setup.departments(ctx), "OK");
    }

    /** The Departments page: each department with its size and what still uses it. The same list as the placement cell's branches. */
    @GetMapping("/departments/manage")
    public ApiResponse<List<DepartmentRow>> departmentRows(ExamContext ctx) {
        return ApiResponse.success(setup.departmentRows(ctx), "OK");
    }

    @PostMapping("/departments")
    public ResponseEntity<ApiResponse<DepartmentRow>> addDepartment(ExamContext ctx, @Valid @RequestBody DepartmentRequest r) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(setup.addDepartment(ctx, r), "Department added"));
    }

    @PutMapping("/departments/{id}")
    public ApiResponse<DepartmentRow> updateDepartment(ExamContext ctx, @PathVariable UUID id, @Valid @RequestBody DepartmentRequest r) {
        return ApiResponse.success(setup.updateDepartment(ctx, id, r), "Department saved");
    }

    @DeleteMapping("/departments/{id}")
    public ApiResponse<Void> deleteDepartment(ExamContext ctx, @PathVariable UUID id) {
        setup.deleteDepartment(ctx, id);
        return ApiResponse.success(null, "Department deleted");
    }

    // ---- staff
    @GetMapping("/staff")
    public ApiResponse<List<StaffRow>> staff(ExamContext ctx) {
        return ApiResponse.success(staff.list(ctx), "OK");
    }

    @PostMapping("/staff")
    public ResponseEntity<ApiResponse<StaffCreated>> addStaff(ExamContext ctx, @Valid @RequestBody CreateStaffRequest r) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(staff.create(ctx, r), "Staff member added"));
    }

    @PutMapping("/staff/{memberId}")
    public ApiResponse<StaffRow> updateStaff(ExamContext ctx, @PathVariable UUID memberId, @Valid @RequestBody UpdateStaffRequest r) {
        return ApiResponse.success(staff.update(ctx, memberId, r), "Saved");
    }

    @PostMapping("/staff/{memberId}/revoke")
    public ApiResponse<Void> revoke(ExamContext ctx, @PathVariable UUID memberId) {
        staff.setActive(ctx, memberId, false);
        return ApiResponse.success(null, "Access removed");
    }

    @PostMapping("/staff/{memberId}/restore")
    public ApiResponse<Void> restore(ExamContext ctx, @PathVariable UUID memberId) {
        staff.setActive(ctx, memberId, true);
        return ApiResponse.success(null, "Access restored");
    }

    @PostMapping("/staff/{memberId}/reset-password")
    public ApiResponse<StaffCreated> resetPassword(ExamContext ctx, @PathVariable UUID memberId) {
        return ApiResponse.success(staff.resetPassword(ctx, memberId), "Password reset");
    }

    // ---- sections
    @GetMapping("/sections")
    public ApiResponse<List<SectionView>> sections(ExamContext ctx, @RequestParam(required = false) UUID branchId, @RequestParam(required = false) Integer batchYear) {
        return ApiResponse.success(setup.sections(ctx, branchId, batchYear), "OK");
    }

    @PostMapping("/sections")
    public ResponseEntity<ApiResponse<List<SectionView>>> createSections(ExamContext ctx, @Valid @RequestBody CreateSectionsRequest r) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(setup.createSections(ctx, r), "Sections saved"));
    }

    @PutMapping("/sections/{id}")
    public ApiResponse<Void> renameSection(ExamContext ctx, @PathVariable UUID id, @Valid @RequestBody RenameSectionRequest r) {
        setup.renameSection(ctx, id, r.name());
        return ApiResponse.success(null, "Saved");
    }

    @DeleteMapping("/sections/{id}")
    public ApiResponse<Void> deleteSection(ExamContext ctx, @PathVariable UUID id) {
        setup.deleteSection(ctx, id);
        return ApiResponse.success(null, "Section deleted");
    }

    // ---- subjects
    @GetMapping("/subjects")
    public ApiResponse<List<SubjectView>> subjects(ExamContext ctx) {
        return ApiResponse.success(setup.subjects(ctx), "OK");
    }

    @PostMapping("/subjects")
    public ResponseEntity<ApiResponse<Void>> createSubject(ExamContext ctx, @Valid @RequestBody SubjectRequest r) {
        setup.createSubject(ctx, r);
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(null, "Subject added"));
    }

    @PutMapping("/subjects/{id}")
    public ApiResponse<Void> updateSubject(ExamContext ctx, @PathVariable UUID id, @Valid @RequestBody SubjectRequest r) {
        setup.updateSubject(ctx, id, r);
        return ApiResponse.success(null, "Saved");
    }

    @DeleteMapping("/subjects/{id}")
    public ApiResponse<Void> deleteSubject(ExamContext ctx, @PathVariable UUID id) {
        setup.deleteSubject(ctx, id);
        return ApiResponse.success(null, "Subject deleted");
    }

    @PutMapping("/subjects/{id}/teachers")
    public ApiResponse<Void> setTeachers(ExamContext ctx, @PathVariable UUID id, @Valid @RequestBody TeachersRequest r) {
        setup.setTeachers(ctx, id, r.memberIds());
        return ApiResponse.success(null, "Teachers saved");
    }

    // ---- students
    @GetMapping("/students")
    public ApiResponse<Page<StudentRow>> students(ExamContext ctx, @RequestParam(required = false) String q, @RequestParam(required = false) UUID branchId,
                                                  @RequestParam(required = false) Integer batchYear, @RequestParam(required = false) UUID sectionId,
                                                  @RequestParam(defaultValue = "false") boolean unassigned, @RequestParam(defaultValue = "0") int page,
                                                  @RequestParam(defaultValue = "25") int size) {
        return ApiResponse.success(setup.students(ctx, q, branchId, batchYear, sectionId, unassigned, page, size), "OK");
    }

    @PostMapping("/students/assign")
    public ApiResponse<AssignResult> assign(ExamContext ctx, @Valid @RequestBody AssignRequest r) {
        return ApiResponse.success(setup.assign(ctx, r), "Saved");
    }

    // ---- classes, class teachers and elective registration
    @GetMapping("/classes")
    public ApiResponse<List<ClassRow>> classes(ExamContext ctx) {
        return ApiResponse.success(registrations.classes(ctx), "OK");
    }

    @PutMapping("/classes/{sectionId}/class-teacher")
    public ApiResponse<Void> classTeacher(ExamContext ctx, @PathVariable UUID sectionId, @RequestBody ClassTeacherRequest r) {
        registrations.setClassTeacher(ctx, sectionId, r.memberId());
        return ApiResponse.success(null, "Saved");
    }

    @GetMapping("/subjects/{subjectId}/classes/{sectionId}")
    public ApiResponse<ClassRegistration> classRegistration(ExamContext ctx, @PathVariable UUID subjectId, @PathVariable UUID sectionId) {
        return ApiResponse.success(registrations.classRegistration(ctx, subjectId, sectionId), "OK");
    }

    @PutMapping("/subjects/{subjectId}/classes/{sectionId}")
    public ApiResponse<ClassRegistration> setClassRegistration(ExamContext ctx, @PathVariable UUID subjectId, @PathVariable UUID sectionId, @Valid @RequestBody SetRegistrationRequest r) {
        return ApiResponse.success(registrations.setClassRegistration(ctx, subjectId, sectionId, r.studentIds()), "Saved");
    }

    @GetMapping("/subjects/{subjectId}/students")
    public ApiResponse<List<RegisteredStudent>> subjectStudents(ExamContext ctx, @PathVariable UUID subjectId) {
        return ApiResponse.success(registrations.subjectStudents(ctx, subjectId), "OK");
    }

    @PostMapping("/subjects/{subjectId}/students")
    public ApiResponse<AssignResult> register(ExamContext ctx, @PathVariable UUID subjectId, @RequestBody RegisterRequest r) {
        return ApiResponse.success(registrations.register(ctx, subjectId, r), "Saved");
    }

    @DeleteMapping("/subjects/{subjectId}/students/{studentId}")
    public ApiResponse<Void> unregister(ExamContext ctx, @PathVariable UUID subjectId, @PathVariable UUID studentId) {
        registrations.unregister(ctx, subjectId, studentId);
        return ApiResponse.success(null, "Removed");
    }
}
