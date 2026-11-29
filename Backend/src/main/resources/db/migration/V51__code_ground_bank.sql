-- Code ground problem bank (scripts/codeground-bank): every topic and problem now lives in the database.
--  * code_ground_tests: the hidden tests of a problem (JSON, up to a few MB), read only on Submit, so the content cache stays small.
--  * code_ground_topics.position / prerequisites: the order of the topics on the roadmap and what to learn first.
-- Written so it can run twice (the same statements head the exported SQL in scripts/codeground-bank/sql/00-schema.sql).

CREATE TABLE IF NOT EXISTS code_ground_tests (
  problem_key  VARCHAR(60) NOT NULL,
  hidden_tests LONGTEXT    NOT NULL,              -- JSON array of {"input": ..., "output": ...}
  updated_at   DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (problem_key)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

SET @has_position := (SELECT COUNT(*) FROM information_schema.columns
                      WHERE table_schema = DATABASE() AND table_name = 'code_ground_topics' AND column_name = 'position');
SET @ddl := IF(@has_position = 0, 'ALTER TABLE code_ground_topics ADD COLUMN position INT NOT NULL DEFAULT 0 AFTER guide', 'SELECT 1');
PREPARE cg_stmt FROM @ddl;
EXECUTE cg_stmt;
DEALLOCATE PREPARE cg_stmt;

SET @has_prereq := (SELECT COUNT(*) FROM information_schema.columns
                    WHERE table_schema = DATABASE() AND table_name = 'code_ground_topics' AND column_name = 'prerequisites');
SET @ddl := IF(@has_prereq = 0, 'ALTER TABLE code_ground_topics ADD COLUMN prerequisites VARCHAR(300) NULL AFTER position', 'SELECT 1');
PREPARE cg_stmt FROM @ddl;
EXECUTE cg_stmt;
DEALLOCATE PREPARE cg_stmt;
