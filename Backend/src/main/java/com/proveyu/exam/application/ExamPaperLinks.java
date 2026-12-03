package com.proveyu.exam.application;

import com.proveyu.shared.error.DomainException;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * The only thing the test engine knows about the Examination portal: which tests are exam papers and which students a published paper is for.
 * Exam papers are ordinary tests (the proctored engine is reused), but they are NOT placement tests: the placement lists and the placement
 * team's tools leave them out, and a student may open one only if the paper was published to them.
 */
@Component
@RequiredArgsConstructor
public class ExamPaperLinks {
    private final JdbcTemplate jdbc;

    /** Tests of this college that belong to an exam paper. */
    public Set<UUID> linkedTestIds(UUID collegeId) {
        if (collegeId == null) return Set.of();
        Set<UUID> out = new HashSet<>();
        jdbc.query("select test_id from campus_exam_papers where college_id = ? and test_id is not null", rs -> {
            out.add(UUID.fromString(rs.getString(1)));
        }, collegeId.toString());
        return out;
    }

    public boolean isPaperTest(UUID testId) {
        Long n = jdbc.queryForObject("select count(*) from campus_exam_papers where test_id = ?", Long.class, testId.toString());
        return n != null && n > 0;
    }

    /** The paper was published to this student and its cycle is still published. */
    public boolean attends(UUID testId, UUID userId) {
        Long n = jdbc.queryForObject("""
                select count(*) from campus_exam_papers p
                  join campus_exam_cycles c on c.id = p.cycle_id and c.status = 'PUBLISHED'
                  join campus_exam_paper_students ps on ps.paper_id = p.id
                  join college_students s on s.id = ps.student_id and s.deleted_at is null
                 where p.test_id = ? and s.user_id = ?""", Long.class, testId.toString(), userId.toString());
        return n != null && n > 0;
    }

    /** The students a published paper was given to, or null when the test is not an exam paper. */
    public Set<UUID> snapshotStudents(UUID testId) {
        if (!isPaperTest(testId)) return null;
        Set<UUID> out = new HashSet<>();
        jdbc.query("select ps.student_id from campus_exam_paper_students ps join campus_exam_papers p on p.id = ps.paper_id where p.test_id = ?", rs -> {
            out.add(UUID.fromString(rs.getString(1)));
        }, testId.toString());
        return out;
    }

    /** The placement team's tools must not touch the tests of the Examination portal. */
    public void rejectIfPaper(Collection<UUID> testIds) {
        for (UUID id : testIds) {
            if (id != null && isPaperTest(id)) {
                throw new DomainException("This test belongs to the Examination portal. The examination department manages it there.", HttpStatus.CONFLICT, "EXAM_PORTAL_TEST");
            }
        }
    }
}
