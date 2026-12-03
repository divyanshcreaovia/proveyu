-- Campus Examination portal, part 1: staff accounts, departments' sections, subjects and the student -> section/semester mapping.
-- Additive only: no existing table loses or changes a column. The one existing table touched is users.role, which gains a value at the END
-- of its ENUM (existing rows and values are unchanged).
ALTER TABLE users MODIFY COLUMN role
    ENUM('CANDIDATE','RECRUITER','ORGANIZATION','ADMIN','COLLEGE_ADMIN','COLLEGE_COORDINATOR','COLLEGE_VIEWER','CXO','EXAM_STAFF') NOT NULL DEFAULT 'CANDIDATE';

-- One row per examination staff account (one college per account), the same shape as cxo_members / college_members.
-- department_ids = comma separated college_branches ids a HOD / teacher belongs to (empty = not limited to a department).
CREATE TABLE campus_exam_members (
    id             CHAR(36)     NOT NULL,
    college_id     CHAR(36)     NOT NULL,
    user_id        CHAR(36)     NOT NULL,
    role           ENUM('EXAM_HEAD','EXAM_COORDINATOR','DEAN','HOD','TEACHER') NOT NULL,
    designation    VARCHAR(150) NULL,
    department_ids TEXT         NULL,
    status         ENUM('ACTIVE','REVOKED') NOT NULL DEFAULT 'ACTIVE',
    created_by     CHAR(36)     NULL,
    last_login_at  DATETIME     NULL,
    created_at     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uq_exam_member_user (user_id),
    KEY idx_exam_member_college (college_id, role),
    CONSTRAINT fk_exam_member_college FOREIGN KEY (college_id) REFERENCES organizations (id),
    CONSTRAINT fk_exam_member_user FOREIGN KEY (user_id) REFERENCES users (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- A section (division) of a department for one batch, e.g. CSE · 2027 · Section A.
CREATE TABLE campus_exam_sections (
    id         CHAR(36)    NOT NULL,
    college_id CHAR(36)    NOT NULL,
    branch_id  CHAR(36)    NOT NULL,
    batch_year INT         NOT NULL,
    name       VARCHAR(40) NOT NULL,
    created_at DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uq_exam_section (college_id, branch_id, batch_year, name),
    CONSTRAINT fk_exam_section_college FOREIGN KEY (college_id) REFERENCES organizations (id),
    CONSTRAINT fk_exam_section_branch FOREIGN KEY (branch_id) REFERENCES college_branches (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- A subject (course). branch_id NULL = common to every department; semester NULL = not tied to one semester.
CREATE TABLE campus_exam_subjects (
    id         CHAR(36)     NOT NULL,
    college_id CHAR(36)     NOT NULL,
    code       VARCHAR(30)  NOT NULL,
    name       VARCHAR(150) NOT NULL,
    branch_id  CHAR(36)     NULL,
    semester   INT          NULL,
    active     TINYINT(1)   NOT NULL DEFAULT 1,
    created_at DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uq_exam_subject_code (college_id, code),
    CONSTRAINT fk_exam_subject_college FOREIGN KEY (college_id) REFERENCES organizations (id),
    CONSTRAINT fk_exam_subject_branch FOREIGN KEY (branch_id) REFERENCES college_branches (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- Which teacher(s) take a subject.
CREATE TABLE campus_exam_subject_teachers (
    id         CHAR(36) NOT NULL,
    college_id CHAR(36) NOT NULL,
    subject_id CHAR(36) NOT NULL,
    member_id  CHAR(36) NOT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uq_exam_subject_teacher (subject_id, member_id),
    KEY idx_exam_st_member (member_id),
    CONSTRAINT fk_exam_st_subject FOREIGN KEY (subject_id) REFERENCES campus_exam_subjects (id) ON DELETE CASCADE,
    CONSTRAINT fk_exam_st_member FOREIGN KEY (member_id) REFERENCES campus_exam_members (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- The section and semester of a student, kept here so the existing college_students table stays exactly as it is.
CREATE TABLE campus_exam_student_profile (
    student_id CHAR(36) NOT NULL,
    college_id CHAR(36) NOT NULL,
    section_id CHAR(36) NULL,
    semester   INT      NULL,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (student_id),
    KEY idx_exam_sp_college (college_id, section_id),
    CONSTRAINT fk_exam_sp_student FOREIGN KEY (student_id) REFERENCES college_students (id) ON DELETE CASCADE,
    CONSTRAINT fk_exam_sp_section FOREIGN KEY (section_id) REFERENCES campus_exam_sections (id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
