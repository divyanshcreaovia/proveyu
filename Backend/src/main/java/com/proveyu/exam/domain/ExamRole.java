package com.proveyu.exam.domain;

/**
 * What a person can do in the Campus Examination portal. The sign-in role is always EXAM_STAFF; this is the finer role, kept in campus_exam_members.
 * All permission questions are answered here, so the rules live in one place.
 */
public enum ExamRole {
    /** Runs the examination department: staff, setup, schedule, publish, marks lock, results. */
    EXAM_HEAD,
    /** Does the day-to-day work of the head: setup, schedule, approve papers, publish. Cannot manage staff. */
    EXAM_COORDINATOR,
    /** Leadership view across every department: read only. */
    DEAN,
    /** Sees and follows the exams of the own department(s). Read only. */
    HOD,
    /** Uploads papers and enters marks for the subjects assigned to them. */
    TEACHER;

    public boolean canManageStaff() { return this == EXAM_HEAD; }
    /** Sections, subjects, student mapping, teacher assignment. */
    public boolean canSetup() { return this == EXAM_HEAD || this == EXAM_COORDINATOR; }
    /** Create exam cycles, schedule, approve teachers' papers, publish, lock marks, release results. */
    public boolean canRunExams() { return this == EXAM_HEAD || this == EXAM_COORDINATOR; }
    /** Papers: upload a test for an assigned subject. */
    public boolean canUploadPaper() { return this == EXAM_HEAD || this == EXAM_COORDINATOR || this == TEACHER; }
    /** Sees every department. HOD and TEACHER are limited to their own. */
    public boolean seesAllDepartments() { return this != HOD && this != TEACHER; }
    public String label() {
        return switch (this) {
            case EXAM_HEAD -> "Examination head";
            case EXAM_COORDINATOR -> "Examination coordinator";
            case DEAN -> "Dean";
            case HOD -> "Head of department";
            case TEACHER -> "Teacher";
        };
    }
}
