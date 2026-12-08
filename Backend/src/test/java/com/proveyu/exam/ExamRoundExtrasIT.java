package com.proveyu.exam;

import com.fasterxml.jackson.databind.JsonNode;
import com.proveyu.auth.domain.Role;
import com.proveyu.auth.domain.User;
import com.proveyu.auth.infrastructure.UserRepository;
import com.proveyu.support.IntegrationTestBase;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;

/** Late students after publishing, hall tickets, lock-all and the Home to-do list. */
class ExamRoundExtrasIT extends IntegrationTestBase {
    @Autowired private UserRepository users;
    @Autowired private PasswordEncoder encoder;

    private static final String PAPER = """
            {"title": "P", "durationMinutes": 30, "sections": [{"name": "A", "questions": [
              {"type": "MCQ", "text": "2 + 2 = ?", "options": ["3", "4", "5", "6"], "answer": 1}]}]}""";

    private String head(String tpo) throws Exception {
        String admin = "admin" + uid() + "@proveyu.test";
        users.save(User.builder().email(admin).fullName("Platform admin").passwordHash(encoder.encode("Admin@1234")).role(Role.ADMIN).active(true).emailVerifiedAt(Instant.now()).build());
        String at = login(admin, "Admin@1234");
        String email = "head" + uid() + "@college.test";
        assertThat(post("/api/v1/admin/exam-users", at, Map.of("collegeId", get("/api/v1/college/settings/profile", tpo).data().get("collegeId").asText(), "fullName", "Head", "email", email, "password", "Exam1234")).status()).isEqualTo(201);
        return login(email, "Exam1234");
    }

    private String activate(String email) throws Exception {
        String otp = post("/api/v1/auth/forgot-password", null, Map.of("email", email)).data().get("devOtp").asText();
        post("/api/v1/auth/reset-password", null, Map.of("email", email, "resetToken", otp, "newPassword", "Student123"));
        return login(email, "Student123");
    }

    private byte[] bytes(String url, String token) throws Exception {
        MvcResult r = mvc.perform(MockMvcRequestBuilders.get(url).header("Authorization", "Bearer " + token)).andReturn();
        assertThat(r.getResponse().getStatus()).as(url).isEqualTo(200);
        return r.getResponse().getContentAsByteArray();
    }

    @Test
    void lateStudentsHallTicketsLockAllAndTodo() throws Exception {
        String tpo = registerCollege("rx");
        String cse = addBranch(tpo, "CSE");
        String r1 = "R1" + uid(), r2 = "R2" + uid();
        String e1 = addStudent(tpo, cse, r1, 8, 0).get("email").asText();
        addStudent(tpo, cse, r2, 8, 0);
        String s1 = activate(e1);
        String head = head(tpo);
        post("/api/v1/exam/subjects", head, Map.of("code", "CS101", "name", "Programming", "branchId", cse));
        String subject = get("/api/v1/exam/subjects", head).data().get(0).get("id").asText();
        String cycle = post("/api/v1/exam/cycles", head, Map.of("name", "Sessional 1", "kind", "SESSIONAL_1", "academicYear", "2026-27")).data().get("id").asText();
        Instant now = Instant.now();
        Map<String, Object> body = Map.of("subjectId", subject, "startsAt", now.plus(10, ChronoUnit.DAYS).toString(), "endsAt", now.plus(10, ChronoUnit.DAYS).plus(2, ChronoUnit.HOURS).toString(),
                "audience", List.of(Map.of("branchId", cse, "batchYear", 2027)),
                "proctoring", Map.of("camera", false, "voice", false, "tabSwitch", true, "screen", false, "fullscreen", false, "maxTabWarnings", 2));
        String paper = post("/api/v1/exam/cycles/" + cycle + "/papers", head, body).data().get("id").asText();
        assertThat(call(multipart("/api/v1/exam/papers/" + paper + "/upload").file(new MockMultipartFile("file", "p.json", "application/json", PAPER.getBytes())), head, null).status()).isEqualTo(200);

        // hall tickets and lock-all need a published round
        assertThat(mvc.perform(MockMvcRequestBuilders.get("/api/v1/exam/cycles/" + cycle + "/hall-tickets").header("Authorization", "Bearer " + head)).andReturn().getResponse().getStatus()).isGreaterThanOrEqualTo(400);
        assertThat(post("/api/v1/exam/cycles/" + cycle + "/publish", head, null).status()).isEqualTo(200);

        // nobody is late yet
        assertThat(get("/api/v1/exam/cycles/" + cycle + "/late", head).data().get("students").asInt()).isZero();
        assertThat(get("/api/v1/exam/cycles/late", head).data()).isEmpty();

        // a student joins after publishing: the round notices, and one step adds them
        String r3 = "R3" + uid();
        String e3 = addStudent(tpo, cse, r3, 8, 0).get("email").asText();
        String s3 = activate(e3);
        assertThat(get("/api/v1/college/student/exams", s3).data()).isEmpty();
        JsonNode late = get("/api/v1/exam/cycles/" + cycle + "/late", head).data();
        assertThat(late.get("students").asInt()).isEqualTo(1);
        assertThat(late.get("papers").get(0).get("subjectCode").asText()).isEqualTo("CS101");
        assertThat(get("/api/v1/exam/cycles/late", head).data()).hasSize(1);
        assertThat(post("/api/v1/exam/cycles/" + cycle + "/late/add", s1, null).status()).isGreaterThanOrEqualTo(400);
        assertThat(post("/api/v1/exam/cycles/" + cycle + "/late/add", head, null).data().get("students").asInt()).isEqualTo(1);
        assertThat(get("/api/v1/college/student/exams", s3).data()).hasSize(1);
        assertThat(get("/api/v1/college/student/exams", s1).data()).hasSize(1);
        assertThat(post("/api/v1/exam/cycles/" + cycle + "/late/add", head, null).data().get("students").asInt()).as("second time adds nobody").isZero();
        assertThat(get("/api/v1/exam/cycles/late", head).data()).isEmpty();

        // hall tickets: staff get one PDF, a student only their own
        byte[] all = bytes("/api/v1/exam/cycles/" + cycle + "/hall-tickets?tz=Asia/Kolkata", head);
        assertThat(new String(all, 0, 4)).isEqualTo("%PDF");
        byte[] mine = bytes("/api/v1/college/student/exams/hall-ticket?cycleId=" + cycle + "&tz=Asia/Kolkata", s1);
        assertThat(new String(mine, 0, 4)).isEqualTo("%PDF");
        assertThat(mvc.perform(MockMvcRequestBuilders.get("/api/v1/exam/cycles/" + cycle + "/hall-tickets").header("Authorization", "Bearer " + s1)).andReturn().getResponse().getStatus()).isGreaterThanOrEqualTo(400);

        // lock-all: the paper has not ended, so nothing locks and the reason is given
        Resp lock = post("/api/v1/exam/cycles/" + cycle + "/lock-all", head, null);
        assertThat(lock.status()).isEqualTo(200);
        assertThat(lock.data()).hasSize(1);
        assertThat(lock.data().get(0).get("locked").asBoolean()).isFalse();
        assertThat(lock.data().get(0).get("reason").asText()).isNotBlank();
        assertThat(post("/api/v1/exam/cycles/" + cycle + "/lock-all", s1, null).status()).isGreaterThanOrEqualTo(400);

        // Home to-do: nothing today (paper is in 2 hours -> still today or not), staff only
        assertThat(get("/api/v1/exam/home/todo?tz=Asia/Kolkata", head).status()).isEqualTo(200);
        assertThat(get("/api/v1/exam/home/todo", s1).status()).isGreaterThanOrEqualTo(400);
    }
}
