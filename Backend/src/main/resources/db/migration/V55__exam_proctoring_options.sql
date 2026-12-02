-- What the college turns on for an exam's proctoring. Existing tests keep everything on (the behaviour before this migration).
-- max_*_warnings NULL = the platform default.
ALTER TABLE prep_tests
    ADD COLUMN proctor_camera TINYINT(1) NOT NULL DEFAULT 1 AFTER results_released,
    ADD COLUMN proctor_voice TINYINT(1) NOT NULL DEFAULT 1 AFTER proctor_camera,
    ADD COLUMN proctor_tab_switch TINYINT(1) NOT NULL DEFAULT 1 AFTER proctor_voice,
    ADD COLUMN proctor_screen TINYINT(1) NOT NULL DEFAULT 1 AFTER proctor_tab_switch,
    ADD COLUMN proctor_fullscreen TINYINT(1) NOT NULL DEFAULT 1 AFTER proctor_screen,
    ADD COLUMN max_tab_warnings INT NULL AFTER proctor_fullscreen,
    ADD COLUMN max_ai_warnings INT NULL AFTER max_tab_warnings;
