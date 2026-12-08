-- Campus Examination portal, part 6: invigilator duties and roll call, the message gateway between the examination staff, and re-opening an attempt after a crash.

-- Tab switches that were already on record when an invigilator re-opened an attempt (only later ones count towards the limit).
ALTER TABLE prep_attempts ADD COLUMN switch_base INT NOT NULL DEFAULT 0;

-- A member of staff on duty in one lab for a time window (a shift). A lab has one to four people on duty in a window.
CREATE TABLE campus_exam_duties (
    id         CHAR(36)     NOT NULL,
    college_id CHAR(36)     NOT NULL,
    lab_id     CHAR(36)     NOT NULL,
    member_id  CHAR(36)     NOT NULL,
    starts_at  DATETIME     NOT NULL,
    ends_at    DATETIME     NOT NULL,
    note       VARCHAR(200) NULL,
    created_by CHAR(36)     NULL,
    created_at DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uq_exam_duty (lab_id, member_id, starts_at, ends_at),
    KEY idx_exam_duty_member (member_id, starts_at),
    KEY idx_exam_duty_lab (college_id, lab_id, starts_at),
    CONSTRAINT fk_exam_duty_lab FOREIGN KEY (lab_id) REFERENCES campus_exam_labs (id) ON DELETE CASCADE,
    CONSTRAINT fk_exam_duty_member FOREIGN KEY (member_id) REFERENCES campus_exam_members (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- Roll call: the invigilator marks each seated student present or absent for a paper.
CREATE TABLE campus_exam_rollcall (
    paper_id   CHAR(36)    NOT NULL,
    student_id CHAR(36)    NOT NULL,
    status     ENUM('PRESENT','ABSENT') NOT NULL,
    marked_by  CHAR(36)    NULL,
    marked_at  DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (paper_id, student_id),
    CONSTRAINT fk_exam_rc_paper FOREIGN KEY (paper_id) REFERENCES campus_exam_papers (id) ON DELETE CASCADE,
    CONSTRAINT fk_exam_rc_student FOREIGN KEY (student_id) REFERENCES college_students (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- A message between examination staff. kind: MESSAGE (written by a person), HELP (an invigilator or anyone asking for help or reporting), CHECK (the head asking an invigilator to look at a student), ALERT (sent by the portal).
CREATE TABLE campus_exam_messages (
    id              CHAR(36)     NOT NULL,
    college_id      CHAR(36)     NOT NULL,
    thread_id       CHAR(36)     NOT NULL,
    kind            ENUM('MESSAGE','HELP','CHECK','ALERT') NOT NULL DEFAULT 'MESSAGE',
    sender_user_id  CHAR(36)     NULL,
    sender_name     VARCHAR(150) NOT NULL,
    sender_role     VARCHAR(40)  NULL,
    subject         VARCHAR(200) NOT NULL,
    body            TEXT         NOT NULL,
    category        VARCHAR(40)  NULL,
    cycle_id        CHAR(36)     NULL,
    paper_id        CHAR(36)     NULL,
    lab_id          CHAR(36)     NULL,
    student_id      CHAR(36)     NULL,
    created_at      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_exam_msg_thread (thread_id, created_at),
    KEY idx_exam_msg_college (college_id, created_at),
    CONSTRAINT fk_exam_msg_college FOREIGN KEY (college_id) REFERENCES organizations (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE campus_exam_message_recipients (
    message_id CHAR(36) NOT NULL,
    user_id    CHAR(36) NOT NULL,
    read_at    DATETIME NULL,
    PRIMARY KEY (message_id, user_id),
    KEY idx_exam_mr_user (user_id, read_at),
    CONSTRAINT fk_exam_mr_msg FOREIGN KEY (message_id) REFERENCES campus_exam_messages (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
