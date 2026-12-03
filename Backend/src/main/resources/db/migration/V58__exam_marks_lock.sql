-- Campus Examination portal, part 3: once the marks of a paper are checked, the head or coordinator locks them. Results are released only for locked papers.
ALTER TABLE campus_exam_papers
    ADD COLUMN marks_locked_at DATETIME NULL AFTER approved_at,
    ADD COLUMN marks_locked_by CHAR(36) NULL AFTER marks_locked_at;
