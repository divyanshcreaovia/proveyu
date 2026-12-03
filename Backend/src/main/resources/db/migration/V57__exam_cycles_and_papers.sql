-- Campus Examination portal, part 2: an exam round (cycle) with its papers, who each paper is for, and the students it was published to.
-- Additive only: nothing existing changes. A paper's test is an ordinary prep_tests row (so the proctored test engine is reused as it is);
-- the link below is how the engine knows a test belongs to this portal.
CREATE TABLE campus_exam_cycles (
    id            CHAR(36)     NOT NULL,
    college_id    CHAR(36)     NOT NULL,
    name          VARCHAR(150) NOT NULL,
    kind          ENUM('SESSIONAL_1','SESSIONAL_2','MID_SEMESTER','END_SEMESTER','PRE_FINAL','OTHER') NOT NULL DEFAULT 'OTHER',
    academic_year VARCHAR(9)   NOT NULL,
    status        ENUM('DRAFT','PUBLISHED','CLOSED') NOT NULL DEFAULT 'DRAFT',
    published_at  DATETIME     NULL,
    published_by  CHAR(36)     NULL,
    created_by    CHAR(36)     NULL,
    created_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uq_exam_cycle_name (college_id, academic_year, name),
    KEY idx_exam_cycle_college (college_id, status),
    CONSTRAINT fk_exam_cycle_college FOREIGN KEY (college_id) REFERENCES organizations (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- One exam of a subject inside a cycle. status: AWAITING_PAPER (no test yet) -> SUBMITTED (a teacher uploaded it) -> APPROVED (head/coordinator).
-- The proctoring choices live here until the test exists, and are applied to the test whenever either changes.
CREATE TABLE campus_exam_papers (
    id                 CHAR(36)    NOT NULL,
    college_id         CHAR(36)    NOT NULL,
    cycle_id           CHAR(36)    NOT NULL,
    subject_id         CHAR(36)    NOT NULL,
    test_id            CHAR(36)    NULL,
    starts_at          DATETIME    NOT NULL,
    ends_at            DATETIME    NOT NULL,
    status             ENUM('AWAITING_PAPER','SUBMITTED','APPROVED') NOT NULL DEFAULT 'AWAITING_PAPER',
    review_note        VARCHAR(500) NULL,
    uploaded_by        CHAR(36)    NULL,
    uploaded_at        DATETIME    NULL,
    approved_by        CHAR(36)    NULL,
    approved_at        DATETIME    NULL,
    proctor_camera     TINYINT(1)  NOT NULL DEFAULT 0,
    proctor_voice      TINYINT(1)  NOT NULL DEFAULT 0,
    proctor_tab_switch TINYINT(1)  NOT NULL DEFAULT 1,
    proctor_screen     TINYINT(1)  NOT NULL DEFAULT 0,
    proctor_fullscreen TINYINT(1)  NOT NULL DEFAULT 0,
    max_tab_warnings   INT         NULL,
    max_ai_warnings    INT         NULL,
    created_by         CHAR(36)    NULL,
    created_at         DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at         DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uq_exam_paper_test (test_id),
    KEY idx_exam_paper_cycle (cycle_id),
    KEY idx_exam_paper_subject (subject_id),
    KEY idx_exam_paper_college (college_id),
    CONSTRAINT fk_exam_paper_cycle FOREIGN KEY (cycle_id) REFERENCES campus_exam_cycles (id) ON DELETE CASCADE,
    CONSTRAINT fk_exam_paper_subject FOREIGN KEY (subject_id) REFERENCES campus_exam_subjects (id),
    CONSTRAINT fk_exam_paper_test FOREIGN KEY (test_id) REFERENCES prep_tests (id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- Who a paper is for: a department and batch, in all of its sections (section_id NULL) or in one section. A paper has one or more rows.
CREATE TABLE campus_exam_paper_audience (
    id         CHAR(36) NOT NULL,
    paper_id   CHAR(36) NOT NULL,
    branch_id  CHAR(36) NOT NULL,
    batch_year INT      NOT NULL,
    section_id CHAR(36) NULL,
    PRIMARY KEY (id),
    KEY idx_exam_pa_paper (paper_id),
    CONSTRAINT fk_exam_pa_paper FOREIGN KEY (paper_id) REFERENCES campus_exam_papers (id) ON DELETE CASCADE,
    CONSTRAINT fk_exam_pa_branch FOREIGN KEY (branch_id) REFERENCES college_branches (id),
    CONSTRAINT fk_exam_pa_section FOREIGN KEY (section_id) REFERENCES campus_exam_sections (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- The students a paper was published to (resolved from the rules at the moment of publishing, so a later change of section does not shuffle an exam).
CREATE TABLE campus_exam_paper_students (
    paper_id   CHAR(36) NOT NULL,
    student_id CHAR(36) NOT NULL,
    PRIMARY KEY (paper_id, student_id),
    KEY idx_exam_ps_student (student_id),
    CONSTRAINT fk_exam_ps_paper FOREIGN KEY (paper_id) REFERENCES campus_exam_papers (id) ON DELETE CASCADE,
    CONSTRAINT fk_exam_ps_student FOREIGN KEY (student_id) REFERENCES college_students (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
