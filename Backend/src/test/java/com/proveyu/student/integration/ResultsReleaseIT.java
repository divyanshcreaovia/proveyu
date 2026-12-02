package com.proveyu.student.integration;

import com.fasterxml.jackson.databind.JsonNode;
import com.proveyu.support.IntegrationTestBase;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;

/** The placement team releases (or hides) the results of one or several company tests at once; students are told once. */
class ResultsReleaseIT extends IntegrationTestBase {

    @Autowired private JdbcTemplate jdbc;

    private static final String MCQ = """
            {"title": "%s", "durationMinutes": 30, "sections": [{"name": "Aptitude", "questions": [
              {"type": "MCQ", "text": "2 + 2 = ?", "options": ["3", "4", "5", "6"], "answer": 1}]}]}""";
    private static final String WRITTEN = """
            {"title": "%s", "durationMinutes": 30, "sections": [{"name": "Written", "questions": [
              {"type": "TEXT", "text": "Explain polymorphism.", "marks": 5}]}]}""";

    @Test
    void releaseSeveralTestsAtOnceWithOneNotificationPerStudent() throws Exception {
        String tpo = registerCollege("rel");
        String branch = addBranch(tpo, "CSE");
        String emailBoth = addStudent(tpo, branch, "B" + uid(), 8.0, 0).get("email").asText();
        String emailOne = addStudent(tpo, branch, "O" + uid(), 8.0, 0).get("email").asText();
        String emailNone = addStudent(tpo, branch, "N" + uid(), 8.0, 0).get("email").asText();
        String both = activate(emailBoth), one = activate(emailOne), none = activate(emailNone);
        String otherTpo = registerCollege("rel2");

        String t1 = companyTest(tpo, "Infosys screening", MCQ);
        String t2 = companyTest(tpo, "TCS aptitude", MCQ);
        String practice = upload(tpo, "Practice drill");
        patch("/api/v1/college/prep/tests/" + practice + "/publish", tpo, Map.of("published", true));

        take(both, t1, Map.of("q1", Map.of("option", 1)));
        take(both, t2, Map.of("q1", Map.of("option", 1)));
        take(one, t1, Map.of("q1", Map.of("option", 0)));

        // before the release a student only sees that the test was submitted
        assertThat(resultOf(both, t1).path("released").asBoolean(true)).isFalse();
        assertThat(notifications(emailBoth)).isEmpty();

        // a practice test cannot be released (its results are always visible); another college cannot touch these tests
        assertThat(release(tpo, List.of(practice), true, false).body().path("errorCode").asText()).isEqualTo("NOT_A_COMPANY_TEST");
        assertThat(release(otherTpo, List.of(t1), true, false).status()).isEqualTo(404);
        assertThat(release(tpo, List.of(), true, false).body().path("errorCode").asText()).isEqualTo("NO_TESTS");
        assertThat(release(both, List.of(t1), true, false).status()).isEqualTo(403); // a student is not placement staff

        // release both tests in one call
        Resp done = release(tpo, List.of(t1, t2), true, false);
        assertThat(done.status()).as(done.body().toString()).isEqualTo(200);
        assertThat(done.data()).hasSize(2);
        assertThat(done.data().get(0).get("changed").asBoolean()).isTrue();
        assertThat(done.data().get(0).get("students").asInt()).isEqualTo(2);   // both + one took Infosys
        assertThat(done.data().get(1).get("students").asInt()).isEqualTo(1);   // only "both" took TCS
        assertThat(card(both, t1).get("resultsReleased").asBoolean()).isTrue();
        JsonNode result = resultOf(both, t1);
        assertThat(result.get("released").asBoolean()).isTrue();
        assertThat(result.get("score").asInt()).isEqualTo(1);

        // one notification each: a summary for the student who took both, the test's name for the one who took one, nothing for the absentee
        assertThat(notifications(emailBoth)).hasSize(1);
        assertThat(notifications(emailBoth).get(0)).contains("Results of 2 tests are out").contains("Infosys screening").contains("TCS aptitude").contains("Placement tests");
        assertThat(notifications(emailOne)).hasSize(1);
        assertThat(notifications(emailOne).get(0)).isEqualTo("Results of \"Infosys screening\" are out. Open Placement tests to see your score.");
        assertThat(notifications(emailNone)).isEmpty();
        assertThat(card(none, t1).get("resultsReleased").asBoolean()).as("the absentee can see the test is released").isTrue();

        // releasing again changes nothing and tells nobody again
        Resp again = release(tpo, List.of(t1, t2), true, false);
        assertThat(again.data().get(0).get("changed").asBoolean()).isFalse();
        assertThat(notifications(emailBoth)).hasSize(1);

        // hiding one test again: no notification, the student sees "submitted" only
        Resp hide = release(tpo, List.of(t2), false, false);
        assertThat(hide.data().get(0).get("changed").asBoolean()).isTrue();
        assertThat(resultOf(both, t2).path("released").asBoolean(true)).isFalse();
        assertThat(resultOf(both, t1).get("released").asBoolean()).isTrue();
        assertThat(notifications(emailBoth)).hasSize(1);
        assertThat(jdbc.queryForObject("select count(*) from college_audit_logs where action = 'EXAM_RESULTS_RELEASED'", Integer.class)).isGreaterThanOrEqualTo(2);
    }

    @Test
    void writtenAnswersNotMarkedStopTheReleaseUnlessForced() throws Exception {
        String tpo = registerCollege("mrk");
        String branch = addBranch(tpo, "IT");
        String email = addStudent(tpo, branch, "W" + uid(), 8.0, 0).get("email").asText();
        String student = activate(email);
        String written = companyTest(tpo, "Written round", WRITTEN);
        String mcq = companyTest(tpo, "Quick aptitude", MCQ);
        take(student, written, Map.of("q1", Map.of("text", "Many forms of one interface.")));
        take(student, mcq, Map.of("q1", Map.of("option", 1)));

        // one test with unmarked answers blocks the whole call: nothing is released, not even the fine one
        Resp blocked = release(tpo, List.of(mcq, written), true, false);
        assertThat(blocked.status()).isEqualTo(409);
        assertThat(blocked.body().path("errorCode").asText()).isEqualTo("RESULTS_NOT_MARKED");
        assertThat(blocked.body().path("message").asText()).contains("Written round");
        assertThat(card(student, mcq).get("resultsReleased").asBoolean()).isFalse();
        assertThat(notifications(email)).isEmpty();

        // forced: released, and the student is told
        Resp forced = release(tpo, List.of(mcq, written), true, true);
        assertThat(forced.status()).isEqualTo(200);
        assertThat(forced.data().get(1).get("pendingReview").asInt()).isEqualTo(1);
        assertThat(notifications(email)).hasSize(1);
        assertThat(notifications(email).get(0)).contains("Results of 2 tests are out");
    }

    // ---------------------------------------------------------------- helpers

    private String upload(String tpo, String title) throws Exception {
        return uploadJson(tpo, MCQ, title);
    }

    private String uploadJson(String tpo, String template, String title) throws Exception {
        Resp up = call(multipart("/api/v1/college/prep/tests")
                .file(new MockMultipartFile("file", "t.json", "application/json", template.formatted(title).getBytes(StandardCharsets.UTF_8))), tpo, null);
        assertThat(up.status()).as(up.body().toString()).isEqualTo(200);
        return up.data().get("id").asText();
    }

    /** A published company test (exam mode) that is open right now for every student. */
    private String companyTest(String tpo, String title, String template) throws Exception {
        String id = uploadJson(tpo, template, title);
        Map<String, Object> s = new HashMap<>();
        s.put("mode", "EXAM");
        s.put("startsAt", Instant.now().minusSeconds(60).toString());
        s.put("endsAt", Instant.now().plusSeconds(1800).toString());
        s.put("branchIds", List.of());
        s.put("batchYears", List.of());
        s.put("shuffleQuestions", false);
        s.put("shuffleOptions", false);
        s.put("showAnswers", true);
        s.put("resultsReleased", false);
        assertThat(put("/api/v1/college/prep/tests/" + id + "/settings", tpo, s).status()).isEqualTo(200);
        patch("/api/v1/college/prep/tests/" + id + "/publish", tpo, Map.of("published", true));
        return id;
    }

    private void take(String student, String testId, Map<String, Object> answers) throws Exception {
        String attempt = post("/api/v1/college/student/prep/tests/" + testId + "/start", student, null).data().get("attemptId").asText();
        assertThat(post("/api/v1/college/student/prep/attempts/" + attempt + "/submit", student, answers).status()).isEqualTo(200);
    }

    private JsonNode resultOf(String student, String testId) throws Exception {
        JsonNode history = get("/api/v1/college/student/prep/attempts", student).data();
        for (JsonNode h : history) {
            if (testId.equals(h.get("testId").asText())) return get("/api/v1/college/student/prep/attempts/" + h.get("attemptId").asText() + "/result", student).data();
        }
        throw new AssertionError("no attempt for " + testId);
    }

    private JsonNode card(String student, String testId) throws Exception {
        for (JsonNode t : get("/api/v1/college/student/prep/tests", student).data()) if (testId.equals(t.get("id").asText())) return t;
        throw new AssertionError("test not in the student's list: " + testId);
    }

    private Resp release(String token, List<String> ids, boolean release, boolean force) throws Exception {
        Map<String, Object> body = new HashMap<>();
        body.put("testIds", ids.stream().map(UUID::fromString).toList());
        body.put("release", release);
        body.put("force", force);
        return post("/api/v1/college/prep/tests/results", token, body);
    }

    /** The "results are out" notices of a student (publishing a test sends its own "new test" notice, which is not counted here). */
    private List<String> notifications(String email) {
        return jdbc.queryForList("select n.message from notifications n join users u on u.id = n.user_id where u.email = ? and n.type = 'COLLEGE_RESULT' "
                + "and n.message like 'Results of %' order by n.created_at", String.class, email);
    }

    private String activate(String email) throws Exception {
        String otp = post("/api/v1/auth/forgot-password", null, Map.of("email", email)).data().get("devOtp").asText();
        post("/api/v1/auth/reset-password", null, Map.of("email", email, "resetToken", otp, "newPassword", "Student123"));
        return login(email, "Student123");
    }
}
