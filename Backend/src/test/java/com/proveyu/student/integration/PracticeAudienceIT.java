package com.proveyu.student.integration;

import com.fasterxml.jackson.databind.JsonNode;
import com.proveyu.support.IntegrationTestBase;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;

import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;

/** A practice test can be aimed at chosen batches and branches, like a company test; with nothing chosen it is for every student. */
class PracticeAudienceIT extends IntegrationTestBase {

    @Autowired private JdbcTemplate jdbc;

    private static final String MCQ = """
            {"title": "%s", "durationMinutes": 30, "sections": [{"name": "Aptitude", "questions": [
              {"type": "MCQ", "text": "2 + 2 = ?", "options": ["3", "4", "5", "6"], "answer": 1}]}]}""";

    @Test
    void practiceTestFollowsItsBatchAndBranch() throws Exception {
        String tpo = registerCollege("pra");
        String cse = addBranch(tpo, "CSE"), it = addBranch(tpo, "IT");
        String eIt26 = student(tpo, it, 2026), eCse26 = student(tpo, cse, 2026), eIt27 = student(tpo, it, 2027);
        String it26 = activate(eIt26), cse26 = activate(eCse26), it27 = activate(eIt27);

        // a practice test for IT, batch 2026
        String aimed = upload(tpo, "Aimed practice");
        Resp saved = put("/api/v1/college/prep/tests/" + aimed + "/settings", tpo, practice(List.of(it), List.of(2026)));
        assertThat(saved.status()).as(saved.body().toString()).isEqualTo(200);
        assertThat(saved.data().get("exam").get("mode").asText()).isEqualTo("PRACTICE");
        assertThat(saved.data().get("exam").get("startsAt").isNull()).as("a practice test has no window").isTrue();
        assertThat(saved.data().get("exam").get("branchIds")).hasSize(1);
        assertThat(saved.data().get("exam").get("batchYears").get(0).asInt()).isEqualTo(2026);
        patch("/api/v1/college/prep/tests/" + aimed + "/publish", tpo, Map.of("published", true));
        // and one with nothing chosen: for everybody, as before
        String open = upload(tpo, "Open practice");
        patch("/api/v1/college/prep/tests/" + open + "/publish", tpo, Map.of("published", true));

        assertThat(visible(it26)).containsExactlyInAnyOrder(aimed, open);
        assertThat(visible(cse26)).containsExactlyInAnyOrder(open);   // wrong branch
        assertThat(visible(it27)).containsExactlyInAnyOrder(open);    // wrong batch
        assertThat(post("/api/v1/college/student/prep/tests/" + aimed + "/start", cse26, null).status()).isEqualTo(404);
        assertThat(post("/api/v1/college/student/prep/tests/" + aimed + "/start", it27, null).status()).isEqualTo(404);
        assertThat(post("/api/v1/college/student/prep/tests/" + aimed + "/start", it26, null).status()).isEqualTo(200);
        assertThat(get("/api/v1/college/prep/tests/" + aimed + "/monitor", tpo).data().get("eligible").asInt()).isEqualTo(1);
        assertThat(get("/api/v1/college/prep/tests/" + open + "/monitor", tpo).data().get("eligible").asInt()).isEqualTo(3);

        // the "new practice test" notice went to the audience only
        assertThat(newPracticeNotices(eIt26)).containsExactlyInAnyOrder("Aimed practice", "Open practice");
        assertThat(newPracticeNotices(eCse26)).containsExactly("Open practice");
        assertThat(newPracticeNotices(eIt27)).containsExactly("Open practice");

        // moving the audience later: batch 2027 now sees it and is told; batch 2026 does not see it any more
        assertThat(put("/api/v1/college/prep/tests/" + aimed + "/settings", tpo, practice(List.of(it), List.of(2027))).status()).isEqualTo(200);
        assertThat(visible(it27)).contains(aimed);
        assertThat(visible(cse26)).doesNotContain(aimed);
        assertThat(newPracticeNotices(eIt27)).contains("Aimed practice");

        // bad choices are refused for a practice test too
        Map<String, Object> badBranch = practice(List.of(java.util.UUID.randomUUID().toString()), List.of());
        assertThat(put("/api/v1/college/prep/tests/" + aimed + "/settings", tpo, badBranch).body().path("errorCode").asText()).isEqualTo("INVALID_BRANCH");
        assertThat(put("/api/v1/college/prep/tests/" + aimed + "/settings", tpo, practice(List.of(), List.of(1999))).body().path("errorCode").asText()).isEqualTo("INVALID_BATCH");
        // an empty choice goes back to everybody
        assertThat(put("/api/v1/college/prep/tests/" + aimed + "/settings", tpo, practice(List.of(), List.of())).status()).isEqualTo(200);
        assertThat(visible(cse26)).contains(aimed);
        // the proctoring choices are saved for a practice test as well
        Map<String, Object> light = practice(List.of(), List.of());
        light.put("proctorCamera", false);
        light.put("proctorVoice", false);
        light.put("proctorScreen", false);
        light.put("proctorFullscreen", false);
        assertThat(put("/api/v1/college/prep/tests/" + aimed + "/settings", tpo, light).status()).isEqualTo(200);
        JsonNode card = null;
        for (JsonNode t : get("/api/v1/college/student/prep/tests", cse26).data()) if (aimed.equals(t.get("id").asText())) card = t;
        assertThat(card).isNotNull();
        assertThat(card.get("proctoring").get("camera").asBoolean()).isFalse();
        assertThat(card.get("proctoring").get("screen").asBoolean()).isFalse();
        assertThat(card.get("proctoring").get("tabSwitch").asBoolean()).isTrue();
        assertThat(card.get("aiProctoring").asBoolean()).isFalse();
    }

    // ---------------------------------------------------------------- helpers

    private Map<String, Object> practice(List<String> branches, List<Integer> batches) {
        Map<String, Object> m = new HashMap<>();
        m.put("mode", "PRACTICE");
        m.put("startsAt", null);
        m.put("endsAt", null);
        m.put("branchIds", branches);
        m.put("batchYears", batches);
        m.put("shuffleQuestions", false);
        m.put("shuffleOptions", false);
        m.put("showAnswers", true);
        m.put("resultsReleased", true);
        return m;
    }

    private String upload(String tpo, String title) throws Exception {
        Resp up = call(multipart("/api/v1/college/prep/tests")
                .file(new MockMultipartFile("file", "t.json", "application/json", MCQ.formatted(title).getBytes(StandardCharsets.UTF_8))), tpo, null);
        assertThat(up.status()).as(up.body().toString()).isEqualTo(200);
        return up.data().get("id").asText();
    }

    private String student(String tpo, String branch, int batch) throws Exception {
        String roll = "R" + uid();
        Resp r = post("/api/v1/college/students", tpo, Map.of("rollNumber", roll, "firstName", "Stu" + roll, "email", roll.toLowerCase() + "@stu.in",
                "branchId", branch, "batchYear", batch, "cgpa", 8.0, "activeBacklogs", 0));
        assertThat(r.status()).as(r.body().toString()).isEqualTo(201);
        return r.data().get("email").asText();
    }

    private Set<String> visible(String student) throws Exception {
        Set<String> ids = new HashSet<>();
        for (JsonNode t : get("/api/v1/college/student/prep/tests", student).data()) ids.add(t.get("id").asText());
        return ids;
    }

    /** Titles of the "new practice test" notices a student got. */
    private List<String> newPracticeNotices(String email) {
        return jdbc.queryForList("select n.message from notifications n join users u on u.id = n.user_id where u.email = ? and n.message like 'New practice test%'", String.class, email)
                .stream().map(m -> m.replaceAll("^New practice test from your college: \"([^\"]+)\".*$", "$1")).toList();
    }

    private String activate(String email) throws Exception {
        String otp = post("/api/v1/auth/forgot-password", null, Map.of("email", email)).data().get("devOtp").asText();
        post("/api/v1/auth/reset-password", null, Map.of("email", email, "resetToken", otp, "newPassword", "Student123"));
        return login(email, "Student123");
    }
}
