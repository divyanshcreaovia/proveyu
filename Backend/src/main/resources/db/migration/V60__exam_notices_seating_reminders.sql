-- Campus Examination portal, part 5: notices to students (with files), labs and seats, and the reminders sent before an exam.

-- A notice from the examination department. scope: ALL students, a whole exam round (CYCLE), one PAPER, or department / batch / section rules (RULES).
CREATE TABLE campus_exam_notices (
    id              CHAR(36)     NOT NULL,
    college_id      CHAR(36)     NOT NULL,
    title           VARCHAR(200) NOT NULL,
    body            TEXT         NOT NULL,
    scope           ENUM('ALL','CYCLE','PAPER','RULES') NOT NULL,
    cycle_id        CHAR(36)     NULL,
    paper_id        CHAR(36)     NULL,
    created_by      CHAR(36)     NULL,
    created_by_name VARCHAR(150) NULL,
    created_at      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_exam_notice_college (college_id, created_at),
    CONSTRAINT fk_exam_notice_college FOREIGN KEY (college_id) REFERENCES organizations (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE campus_exam_notice_rules (
    id         CHAR(36) NOT NULL,
    notice_id  CHAR(36) NOT NULL,
    branch_id  CHAR(36) NOT NULL,
    batch_year INT      NOT NULL,
    section_id CHAR(36) NULL,
    PRIMARY KEY (id),
    KEY idx_exam_nr_notice (notice_id),
    CONSTRAINT fk_exam_nr_notice FOREIGN KEY (notice_id) REFERENCES campus_exam_notices (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE campus_exam_notice_files (
    notice_id CHAR(36) NOT NULL,
    file_id   CHAR(36) NOT NULL,
    PRIMARY KEY (notice_id, file_id),
    CONSTRAINT fk_exam_nf_notice FOREIGN KEY (notice_id) REFERENCES campus_exam_notices (id) ON DELETE CASCADE,
    CONSTRAINT fk_exam_nf_file FOREIGN KEY (file_id) REFERENCES college_files (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- Who the notice reached (fixed when it is sent) and who opened it.
CREATE TABLE campus_exam_notice_recipients (
    notice_id  CHAR(36) NOT NULL,
    student_id CHAR(36) NOT NULL,
    read_at    DATETIME NULL,
    PRIMARY KEY (notice_id, student_id),
    KEY idx_exam_nrc_student (student_id),
    CONSTRAINT fk_exam_nrc_notice FOREIGN KEY (notice_id) REFERENCES campus_exam_notices (id) ON DELETE CASCADE,
    CONSTRAINT fk_exam_nrc_student FOREIGN KEY (student_id) REFERENCES college_students (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- Labs (rooms) where the online exams are written.
CREATE TABLE campus_exam_labs (
    id         CHAR(36)     NOT NULL,
    college_id CHAR(36)     NOT NULL,
    name       VARCHAR(100) NOT NULL,
    capacity   INT          NOT NULL,
    created_at DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uq_exam_lab_name (college_id, name),
    CONSTRAINT fk_exam_lab_college FOREIGN KEY (college_id) REFERENCES organizations (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- A student's seat for one paper. A seat of a lab is used by one paper at a time.
CREATE TABLE campus_exam_seats (
    paper_id   CHAR(36) NOT NULL,
    student_id CHAR(36) NOT NULL,
    lab_id     CHAR(36) NOT NULL,
    seat_no    INT      NOT NULL,
    PRIMARY KEY (paper_id, student_id),
    UNIQUE KEY uq_exam_seat (paper_id, lab_id, seat_no),
    KEY idx_exam_seat_lab (lab_id),
    CONSTRAINT fk_exam_seat_paper FOREIGN KEY (paper_id) REFERENCES campus_exam_papers (id) ON DELETE CASCADE,
    CONSTRAINT fk_exam_seat_student FOREIGN KEY (student_id) REFERENCES college_students (id) ON DELETE CASCADE,
    CONSTRAINT fk_exam_seat_lab FOREIGN KEY (lab_id) REFERENCES campus_exam_labs (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- When the seats were told to the students, and when the reminders before the exam went out (each only once).
ALTER TABLE campus_exam_papers
    ADD COLUMN seats_sent_at     DATETIME NULL AFTER marks_locked_by,
    ADD COLUMN reminded_day_at   DATETIME NULL AFTER seats_sent_at,
    ADD COLUMN reminded_soon_at  DATETIME NULL AFTER reminded_day_at;
