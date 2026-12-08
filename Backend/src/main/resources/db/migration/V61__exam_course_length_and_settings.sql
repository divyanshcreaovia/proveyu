-- The examination office can say how long a student's course is (lateral entry, a degree written in an unusual way). NULL = work it out from the degree text.
-- Kept in the examination portal's own profile table: the placement cell's student record is not touched.
ALTER TABLE campus_exam_student_profile ADD COLUMN course_years TINYINT NULL AFTER semester;

-- Settings of the examination portal for one college. The academic year starts in this month (June unless the college says otherwise); the year of study
-- of every student (1st year, final year...) is counted from it.
CREATE TABLE campus_exam_settings (
    college_id                CHAR(36)  NOT NULL,
    academic_year_start_month TINYINT   NOT NULL DEFAULT 6,
    updated_at                DATETIME  NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (college_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
