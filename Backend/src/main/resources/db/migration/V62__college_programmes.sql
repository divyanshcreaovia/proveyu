-- The programmes (degrees) of a college and how many years each one lasts: B.Tech 4, M.Tech 2, MBA 2, B.Arch 5, Integrated M.Tech 5...
-- A student's degree stays the free text of the student record; this list only says how long that degree is, so the year of study (1st year, final
-- year) comes out right for every course. name_key is the name without case, spaces and dots ("B.Tech" and "btech" are the same programme).
-- Nothing in the student record is changed or required: a degree that is not in the list falls back to the rules of the examination portal.
CREATE TABLE college_programmes (
    id           CHAR(36)     NOT NULL,
    college_id   CHAR(36)     NOT NULL,
    name         VARCHAR(100) NOT NULL,
    name_key     VARCHAR(100) NOT NULL,
    course_years TINYINT      NOT NULL,
    created_at   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uq_college_programme (college_id, name_key)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
