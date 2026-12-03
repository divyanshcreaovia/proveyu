-- Campus Examination portal, part 4: electives. A subject can be an elective: its papers go only to the students registered for it. A class (a section of a
-- department and batch) has a class teacher, who registers the students of the class for the electives; the teacher of a subject keeps the list of that subject.
ALTER TABLE campus_exam_subjects ADD COLUMN elective TINYINT(1) NOT NULL DEFAULT 0 AFTER semester;

-- The class teacher of a section (one per section).
CREATE TABLE campus_exam_class_teachers (
    section_id CHAR(36) NOT NULL,
    college_id CHAR(36) NOT NULL,
    member_id  CHAR(36) NOT NULL,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (section_id),
    KEY idx_exam_ct_member (member_id),
    CONSTRAINT fk_exam_ct_section FOREIGN KEY (section_id) REFERENCES campus_exam_sections (id) ON DELETE CASCADE,
    CONSTRAINT fk_exam_ct_member FOREIGN KEY (member_id) REFERENCES campus_exam_members (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- Which students took which elective.
CREATE TABLE campus_exam_subject_students (
    subject_id CHAR(36) NOT NULL,
    student_id CHAR(36) NOT NULL,
    college_id CHAR(36) NOT NULL,
    added_by   CHAR(36) NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (subject_id, student_id),
    KEY idx_exam_ss_student (student_id),
    CONSTRAINT fk_exam_ss_subject FOREIGN KEY (subject_id) REFERENCES campus_exam_subjects (id) ON DELETE CASCADE,
    CONSTRAINT fk_exam_ss_student FOREIGN KEY (student_id) REFERENCES college_students (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- Who added or removed whom, so a wrong list can be traced. No foreign keys: the history stays when a subject or student is deleted.
CREATE TABLE campus_exam_registration_log (
    id         CHAR(36)     NOT NULL,
    college_id CHAR(36)     NOT NULL,
    subject_id CHAR(36)     NOT NULL,
    student_id CHAR(36)     NOT NULL,
    action     ENUM('ADDED','REMOVED') NOT NULL,
    by_user    CHAR(36)     NULL,
    by_name    VARCHAR(150) NULL,
    created_at DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_exam_rl_subject (subject_id, created_at),
    KEY idx_exam_rl_college (college_id, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
