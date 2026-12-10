-- Student portal: resume builder. A student keeps several resumes; each is a JSON document (sections and items) plus a JSON theme
-- (template, colour, font, spacing). The ATS report of the last check is kept next to it so the list can show the score.
CREATE TABLE student_resumes (
    id             CHAR(36)     NOT NULL,
    user_id        CHAR(36)     NOT NULL,
    title          VARCHAR(120) NOT NULL,
    template_key   VARCHAR(30)  NOT NULL DEFAULT 'classic',
    theme          MEDIUMTEXT   NOT NULL,
    data           MEDIUMTEXT   NOT NULL,
    ats_score      TINYINT UNSIGNED NULL,
    ats_report     MEDIUMTEXT   NULL,
    ats_checked_at DATETIME     NULL,
    created_at     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_student_resume_user (user_id, updated_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
