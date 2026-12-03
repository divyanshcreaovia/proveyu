package com.proveyu.exam.application;

import com.proveyu.student.prep.application.PrepService;
import com.proveyu.student.prep.domain.PrepModel.TestCard;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

/**
 * What a student sees under "Examinations": the papers of published exam rounds that were given to them. Starting, proctoring, answering and
 * submitting are the engine's own (the same card as a placement test), so only the exam round and the subject are added here.
 */
@Service
@RequiredArgsConstructor
public class StudentExamService {
    private final JdbcTemplate jdbc;
    private final PrepService prep;

    public record StudentExam(UUID paperId, UUID cycleId, String cycleName, String kindLabel, String subjectCode, String subjectName, TestCard card, String seatLab, Integer seatNo) {}

    @Transactional
    public List<StudentExam> list(UUID userId) {
        record Row(UUID paperId, UUID cycleId, String cycle, String kind, String code, String subject, UUID testId, String lab, Integer seat) {}
        List<Row> rows = jdbc.query("""
                select p.id, c.id, c.name, c.kind, s.code, s.name, p.test_id, l.name, e.seat_no
                  from campus_exam_paper_students ps
                  join college_students st on st.id = ps.student_id and st.user_id = ? and st.deleted_at is null
                  join campus_exam_papers p on p.id = ps.paper_id and p.test_id is not null
                  join campus_exam_cycles c on c.id = p.cycle_id and c.status = 'PUBLISHED'
                  join campus_exam_subjects s on s.id = p.subject_id
                  left join campus_exam_seats e on e.paper_id = p.id and e.student_id = ps.student_id and p.seats_sent_at is not null left join campus_exam_labs l on l.id = e.lab_id
                 order by p.starts_at, s.code""",
                (rs, i) -> new Row(UUID.fromString(rs.getString(1)), UUID.fromString(rs.getString(2)), rs.getString(3), rs.getString(4), rs.getString(5), rs.getString(6), UUID.fromString(rs.getString(7)), rs.getString(8), (Integer) rs.getObject(9)),
                userId.toString());
        if (rows.isEmpty()) return List.of();
        Map<UUID, TestCard> cards = new HashMap<>();
        prep.examCards(userId, rows.stream().map(Row::testId).toList()).forEach(c -> cards.put(c.id(), c));
        List<StudentExam> out = new ArrayList<>();
        for (Row r : rows) {
            TestCard card = cards.get(r.testId());
            if (card == null) continue;
            String label = ExamKindLabels.of(r.kind());
            out.add(new StudentExam(r.paperId(), r.cycleId(), r.cycle(), label, r.code(), r.subject(), card, r.lab(), r.seat()));
        }
        return out;
    }
}
