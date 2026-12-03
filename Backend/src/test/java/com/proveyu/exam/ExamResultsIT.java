package com.proveyu.exam;

import com.fasterxml.jackson.databind.JsonNode;
import com.proveyu.auth.domain.Role;
import com.proveyu.auth.domain.User;
import com.proveyu.auth.infrastructure.UserRepository;
import com.proveyu.support.IntegrationTestBase;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MvcResult;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;

/** Exam day and after: watching a paper, extra time, marking, locking the marks, releasing results (absent students included). */
class ExamResultsIT extends IntegrationTestBase {
    @Autowired private UserRepository users;
    @Autowired private PasswordEncoder encoder;
    @Autowired private JdbcTemplate jdbc;

    private static final String PAPER = """
            {"title": "%s", "durationMinutes": 30, "sections": [{"name": "Part A", "questions": [
              {"type": "MCQ", "text": "2 + 2 = ?", "options": ["3", "4", "5", "6"], "answer": 1},
              {"type": "TEXT", "text": "Explain polymorphism.", "marks": 5}]}]}""";

    private String head(String tpo) throws Exception {
        String admin = "admin" + uid() + "@proveyu.test";
        users.save(User.builder().email(admin).fullName("Admin").passwordHash(encoder.encode("Admin@1234")).role(Role.ADMIN).active(true).emailVerifiedAt(Instant.now()).build());
        String email = "head" + uid() + "@college.test";
        String cid = get("/api/v1/college/settings/profile", tpo).data().get("collegeId").asText();
        assertThat(post("/api/v1/admin/exam-users", login(admin, "Admin@1234"), Map.of("collegeId", cid, "fullName", "Head", "email", email, "password", "Exam1234")).status()).isEqualTo(201);
        return login(email, "Exam1234");
    }

    private String[] staff(String head, String name, String role, List<String> depts) throws Exception {
        String email = name.toLowerCase() + uid() + "@college.test";
        Resp r = post("/api/v1/exam/staff", head, Map.of("fullName", name, "email", email, "role", role, "departmentIds", depts));
        return new String[]{login(email, r.data().get("temporaryPassword").asText()), r.data().get("staff").get("memberId").asText()};
    }

    private String activate(String email) throws Exception {
        String otp = post("/api/v1/auth/forgot-password", null, Map.of("email", email)).data().get("devOtp").asText();
        post("/api/v1/auth/reset-password", null, Map.of("email", email, "resetToken", otp, "newPassword", "Student123"));
        return login(email, "Student123");
    }

    private Resp upload(String token, String paperId) throws Exception {
        return call(multipart("/api/v1/exam/papers/" + paperId + "/upload").file(new MockMultipartFile("file", "paper.json", "application/json", PAPER.formatted("Maths").getBytes())), token, null);
    }

    private Resp text(String url, String token) throws Exception { return call(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get(url), token, null); }

    @Test
    void fromTheExamDayToReleasedResults() throws Exception {
        String tpo = registerCollege("rs");
        String cse = addBranch(tpo, "CSE"), it = addBranch(tpo, "IT");
        String r1 = "R1" + uid(), r2 = "R2" + uid(), r3 = "R3" + uid();
        String e1 = addStudent(tpo, cse, r1, 8, 0).get("email").asText(), e2 = addStudent(tpo, cse, r2, 8, 0).get("email").asText(), e3 = addStudent(tpo, cse, r3, 8, 0).get("email").asText();
        String s1 = activate(e1), s2 = activate(e2), s3 = activate(e3);
        String head = head(tpo);
        String[] teacher = staff(head, "Teacher", "TEACHER", List.of(cse)), other = staff(head, "Other", "TEACHER", List.of(cse));
        String[] dean = staff(head, "Dean", "DEAN", List.of()), hodIt = staff(head, "Hod", "HOD", List.of(it)), hodCse = staff(head, "Hodc", "HOD", List.of(cse));
        post("/api/v1/exam/subjects", head, Map.of("code", "MA1", "name", "Maths", "branchId", cse));
        String subject = get("/api/v1/exam/subjects", head).data().get(0).get("id").asText();
        put("/api/v1/exam/subjects/" + subject + "/teachers", head, Map.of("memberIds", List.of(teacher[1])));
        String cycle = post("/api/v1/exam/cycles", head, Map.of("name", "Sessional 1", "kind", "SESSIONAL_1", "academicYear", "2026-27")).data().get("id").asText();
        Instant now = Instant.now();
        String paperId = post("/api/v1/exam/cycles/" + cycle + "/papers", head, Map.of("subjectId", subject, "startsAt", now.minus(5, ChronoUnit.MINUTES).toString(), "endsAt", now.plus(1, ChronoUnit.HOURS).toString(),
                "audience", List.of(Map.of("branchId", cse, "batchYear", 2027)), "proctoring", Map.of("camera", false, "voice", false, "tabSwitch", true, "screen", false, "fullscreen", false, "maxTabWarnings", 2)))
                .data().get("id").asText();
        assertThat(upload(teacher[0], paperId).data().get("status").asText()).isEqualTo("SUBMITTED");
        post("/api/v1/exam/papers/" + paperId + "/approve", head, null);
        assertThat(post("/api/v1/exam/cycles/" + cycle + "/publish", head, null).status()).isEqualTo(200);
        String testId = jdbc.queryForObject("select test_id from campus_exam_papers where id = ?", String.class, paperId);

        // s1 submits (a written answer to mark); s2 starts and is still writing; s3 never comes
        String a1 = post("/api/v1/college/student/prep/tests/" + testId + "/start", s1, null).data().get("attemptId").asText();
        assertThat(post("/api/v1/college/student/prep/attempts/" + a1 + "/submit", s1, Map.of("q1", Map.of("option", 1), "q2", Map.of("text", "One interface, many forms."))).status()).isEqualTo(200);
        String a2 = post("/api/v1/college/student/prep/tests/" + testId + "/start", s2, null).data().get("attemptId").asText();

        // who may watch: head, dean, the HOD of the department and the teacher of the subject; not another department, another teacher, or the placement cell
        JsonNode mon = text("/api/v1/exam/papers/" + paperId + "/monitor", head).data();
        assertThat(mon.get("eligible").asInt()).isEqualTo(3);
        assertThat(mon.get("submitted").asInt()).isEqualTo(1);
        assertThat(mon.get("inProgress").asInt()).isEqualTo(1);
        assertThat(mon.get("notStarted").asInt()).as("the absent student").isEqualTo(1);
        assertThat(mon.get("pendingReview").asInt()).isEqualTo(1);
        assertThat(text("/api/v1/exam/papers/" + paperId + "/monitor", dean[0]).status()).isEqualTo(200);
        assertThat(text("/api/v1/exam/papers/" + paperId + "/monitor", hodCse[0]).status()).isEqualTo(200);
        assertThat(text("/api/v1/exam/papers/" + paperId + "/monitor", teacher[0]).status()).isEqualTo(200);
        assertThat(text("/api/v1/exam/papers/" + paperId + "/monitor", hodIt[0]).status()).isEqualTo(403);
        assertThat(text("/api/v1/exam/papers/" + paperId + "/monitor", other[0]).status()).isEqualTo(403);
        assertThat(text("/api/v1/college/prep/tests/" + testId + "/monitor", tpo).body().path("errorCode").asText()).isEqualTo("EXAM_PORTAL_TEST");

        // extra time: head only, on a running attempt
        assertThat(post("/api/v1/exam/papers/" + paperId + "/attempts/" + a2 + "/extend", teacher[0], Map.of("minutes", 10)).status()).isEqualTo(403);
        assertThat(post("/api/v1/exam/papers/" + paperId + "/attempts/" + a2 + "/extend", head, Map.of("minutes", 0)).status()).isEqualTo(400);
        Resp ext = post("/api/v1/exam/papers/" + paperId + "/attempts/" + a2 + "/extend", head, Map.of("minutes", 10));
        assertThat(ext.status()).as(ext.body().toString()).isEqualTo(200);
        assertThat(ext.data().get("extraMinutes").asInt()).isEqualTo(10);
        assertThat(post("/api/v1/exam/papers/" + paperId + "/attempts/" + a1 + "/extend", head, Map.of("minutes", 10)).body().path("errorCode").asText()).isEqualTo("ATTEMPT_SUBMITTED");

        // results cannot be released before the marks are locked; locking waits for the window, the writers and the marking
        assertThat(post("/api/v1/exam/cycles/" + cycle + "/results", head, Map.of("paperIds", List.of(paperId), "release", true)).body().path("errorCode").asText()).isEqualTo("MARKS_NOT_LOCKED");
        assertThat(post("/api/v1/exam/papers/" + paperId + "/lock", teacher[0], null).status()).as("a teacher cannot lock").isEqualTo(403);
        assertThat(post("/api/v1/exam/papers/" + paperId + "/lock", head, null).body().path("errorCode").asText()).isEqualTo("STILL_WRITING");
        assertThat(post("/api/v1/college/student/prep/attempts/" + a2 + "/submit", s2, Map.of("q1", Map.of("option", 0))).status()).isEqualTo(200);
        assertThat(post("/api/v1/exam/papers/" + paperId + "/lock", head, null).body().path("errorCode").asText()).as("the written answers are unmarked").isEqualTo("NOT_MARKED");

        // the teacher marks the written answers; a mark above the question's marks, or for a choice question, is refused
        JsonNode review = text("/api/v1/exam/papers/" + paperId + "/attempts/" + a1 + "/review", teacher[0]).data();
        assertThat(review.get("studentName").asText()).contains(r1);
        assertThat(put("/api/v1/exam/papers/" + paperId + "/attempts/" + a1 + "/marks", other[0], Map.of("marks", Map.of("q2", 4))).status()).isEqualTo(403);
        assertThat(put("/api/v1/exam/papers/" + paperId + "/attempts/" + a1 + "/marks", teacher[0], Map.of("marks", Map.of("q2", 9))).status()).isEqualTo(400);
        assertThat(put("/api/v1/exam/papers/" + paperId + "/attempts/" + a1 + "/marks", teacher[0], Map.of("marks", Map.of("q1", 1))).status()).isEqualTo(400);
        assertThat(put("/api/v1/exam/papers/" + paperId + "/attempts/" + a1 + "/marks", teacher[0], Map.of("marks", Map.of("q2", 4))).status()).isEqualTo(200);
        assertThat(text("/api/v1/exam/papers/" + paperId + "/monitor", head).data().get("pendingReview").asInt()).isZero();

        // the exam window must have ended
        assertThat(post("/api/v1/exam/papers/" + paperId + "/lock", head, null).body().path("errorCode").asText()).isEqualTo("WINDOW_OPEN");
        jdbc.update("update campus_exam_papers set ends_at = ? where id = ?", java.sql.Timestamp.from(now.minus(1, ChronoUnit.MINUTES)), paperId);
        jdbc.update("update prep_tests set ends_at = ? where id = ?", java.sql.Timestamp.from(now.minus(1, ChronoUnit.MINUTES)), testId); // the engine's own window
        Resp lock = post("/api/v1/exam/papers/" + paperId + "/lock", head, null);
        assertThat(lock.status()).as(lock.body().toString()).isEqualTo(200);
        assertThat(lock.data().get("locked").asBoolean()).isTrue();
        assertThat(lock.data().get("submitted").asInt()).isEqualTo(2);
        assertThat(lock.data().get("notStarted").asInt()).isEqualTo(1);
        assertThat(put("/api/v1/exam/papers/" + paperId + "/attempts/" + a1 + "/marks", teacher[0], Map.of("marks", Map.of("q2", 5))).body().path("errorCode").asText()).isEqualTo("MARKS_LOCKED");

        // release: the students who took it are told once, in the words of the Examinations tab; the absent one is not
        assertThat(post("/api/v1/exam/cycles/" + cycle + "/results", teacher[0], Map.of("release", true)).status()).isEqualTo(403);
        assertThat(post("/api/v1/college/prep/tests/results", tpo, Map.of("testIds", List.of(testId), "release", true, "force", true)).body().path("errorCode").asText()).isEqualTo("EXAM_PORTAL_TEST");
        assertThat(jdbc.queryForObject("select count(*) from notifications where type = 'EXAM_RESULT'", Long.class)).isZero();
        Resp rel = post("/api/v1/exam/cycles/" + cycle + "/results", head, Map.of("release", true));
        assertThat(rel.status()).as(rel.body().toString()).isEqualTo(200);
        assertThat(rel.data().get(0).get("changed").asBoolean()).isTrue();
        assertThat(rel.data().get(0).get("students").asInt()).isEqualTo(2);
        assertThat(resultNotes(e1)).hasSize(1);
        assertThat(resultNotes(e1).get(0)).contains("Results of").contains("are out").contains("Open Examinations").doesNotContain("Placement tests");
        assertThat(resultNotes(e2)).hasSize(1);
        assertThat(resultNotes(e3)).as("absent: nothing to see").isEmpty();
        assertThat(jdbc.queryForObject("select count(*) from notifications where type = 'COLLEGE_RESULT' and message like '%Maths%'", Long.class)).as("not announced as a placement result").isZero();

        // what the students see: a score for the ones who wrote, "missed" for the absent one
        JsonNode c1 = get("/api/v1/college/student/exams", s1).data().get(0).get("card");
        assertThat(c1.get("resultsReleased").asBoolean()).isTrue();
        assertThat(c1.get("bestScore").decimalValue().intValue()).as("1 for the choice question and 4 for the written one").isEqualTo(5);
        JsonNode c3 = get("/api/v1/college/student/exams", s3).data().get(0).get("card");
        assertThat(c3.get("lastAttemptId").isNull() || c3.get("lastAttemptId").asText().isEmpty()).isTrue();
        assertThat(c3.get("examStatus").asText()).isEqualTo("CLOSED");

        // the results page and the marks register
        JsonNode rows = text("/api/v1/exam/cycles/" + cycle + "/results", head).data();
        assertThat(rows).hasSize(1);
        assertThat(rows.get(0).get("released").asBoolean()).isTrue();
        assertThat(rows.get(0).get("assigned").asInt()).isEqualTo(3);
        assertThat(rows.get(0).get("averagePercent").asInt()).as("(5/6 + 0/6) / 2").isEqualTo(42);
        MvcResult csv = mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/api/v1/exam/papers/" + paperId + "/export").header("Authorization", "Bearer " + head)).andReturn();
        String sheet = csv.getResponse().getContentAsString();
        assertThat(sheet).contains(r1).contains(r2).contains(r3).contains("ABSENT");

        // hidden again, then the marks reopened (which also hides them)
        assertThat(post("/api/v1/exam/cycles/" + cycle + "/results", head, Map.of("paperIds", List.of(paperId), "release", false)).data().get(0).get("changed").asBoolean()).isTrue();
        assertThat(get("/api/v1/college/student/exams", s1).data().get(0).get("card").get("resultsReleased").asBoolean()).isFalse();
        post("/api/v1/exam/cycles/" + cycle + "/results", head, Map.of("release", true));
        Resp reopen = post("/api/v1/exam/papers/" + paperId + "/unlock", head, null);
        assertThat(reopen.data().get("locked").asBoolean()).isFalse();
        assertThat(reopen.data().get("released").asBoolean()).as("reopening hides the results").isFalse();
    }

    @Test
    void anotherCollegeCannotReachThePaper() throws Exception {
        String tpoA = registerCollege("rsa"), tpoB = registerCollege("rsb");
        String cseA = addBranch(tpoA, "CSE");
        addStudent(tpoA, cseA, "Z" + uid(), 8, 0);
        String headA = head(tpoA), headB = head(tpoB);
        post("/api/v1/exam/subjects", headA, Map.of("code", "X1", "name", "X"));
        String subject = get("/api/v1/exam/subjects", headA).data().get(0).get("id").asText();
        String cycle = post("/api/v1/exam/cycles", headA, Map.of("name", "R", "kind", "OTHER", "academicYear", "2026-27")).data().get("id").asText();
        Instant now = Instant.now();
        String paper = post("/api/v1/exam/cycles/" + cycle + "/papers", headA, Map.of("subjectId", subject, "startsAt", now.toString(), "endsAt", now.plus(2, ChronoUnit.HOURS).toString(),
                "audience", List.of(Map.of("branchId", cseA, "batchYear", 2027)), "proctoring", Map.of("camera", false, "voice", false, "tabSwitch", false, "screen", false, "fullscreen", false))).data().get("id").asText();
        assertThat(upload(headA, paper).status()).isEqualTo(200);
        post("/api/v1/exam/cycles/" + cycle + "/publish", headA, null);
        assertThat(text("/api/v1/exam/papers/" + paper + "/monitor", headB).status()).isEqualTo(404);
        assertThat(text("/api/v1/exam/cycles/" + cycle + "/results", headB).status()).isEqualTo(404);
        assertThat(post("/api/v1/exam/cycles/" + cycle + "/results", headB, Map.of("release", true)).status()).isEqualTo(404);
        assertThat(post("/api/v1/exam/papers/" + paper + "/lock", headB, null).status()).isEqualTo(404);
        assertThat(text("/api/v1/exam/papers/" + paper + "/export", headB).status()).isEqualTo(404);
    }

    private List<String> resultNotes(String email) {
        return jdbc.queryForList("select n.message from notifications n join users u on u.id = n.user_id where u.email = ? and n.type = 'EXAM_RESULT'", String.class, email);
    }
}
