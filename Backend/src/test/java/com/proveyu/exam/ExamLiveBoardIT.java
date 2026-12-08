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

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;

/**
 * The control-room board (GET /api/v1/exam/live/board): counts per paper and department, one cell per student, the proctoring feed, and who may see
 * what. Head and dean see every department; an HOD sees only the papers and students of their own department; teachers, students and the placement
 * cell are refused.
 */
class ExamLiveBoardIT extends IntegrationTestBase {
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

    /** An approved paper of one department, open now (published with the round); returns its id. */
    private String paper(String head, String cycle, String branch, String code, String teacherToken, String teacherId) throws Exception {
        return paper(head, cycle, branch, code, teacherToken, teacherId, -5, 60);
    }

    /** The same, starting fromMin minutes from now (negative = already started) and ending toMin minutes from now. */
    private String paper(String head, String cycle, String branch, String code, String teacherToken, String teacherId, int fromMin, int toMin) throws Exception {
        post("/api/v1/exam/subjects", head, Map.of("code", code, "name", code + " subject", "branchId", branch));
        String subject = null;
        for (JsonNode s : get("/api/v1/exam/subjects", head).data()) if (s.get("code").asText().equals(code)) subject = s.get("id").asText();
        put("/api/v1/exam/subjects/" + subject + "/teachers", head, Map.of("memberIds", List.of(teacherId)));
        Instant now = Instant.now();
        String paperId = post("/api/v1/exam/cycles/" + cycle + "/papers", head, Map.of("subjectId", subject, "startsAt", now.plus(fromMin, ChronoUnit.MINUTES).toString(),
                "endsAt", now.plus(toMin, ChronoUnit.MINUTES).toString(), "audience", List.of(Map.of("branchId", branch, "batchYear", 2027)),
                "proctoring", Map.of("camera", false, "voice", false, "tabSwitch", true, "screen", false, "fullscreen", false, "maxTabWarnings", 2))).data().get("id").asText();
        Resp up = call(multipart("/api/v1/exam/papers/" + paperId + "/upload").file(new MockMultipartFile("file", "p.json", "application/json", PAPER.formatted(code).getBytes())), teacherToken, null);
        assertThat(up.status()).as(up.body().toString()).isEqualTo(200);
        post("/api/v1/exam/papers/" + paperId + "/approve", head, null);
        return paperId;
    }

    @Test
    void theBoardCountsEveryStudentAndShowsEachRoleItsOwnPart() throws Exception {
        String tpo = registerCollege("lb");
        String cse = addBranch(tpo, "CSE"), it = addBranch(tpo, "IT");
        String c1 = "C1" + uid(), c2 = "C2" + uid(), i1 = "I1" + uid();
        String sC1 = activate(addStudent(tpo, cse, c1, 8, 0).get("email").asText());
        addStudent(tpo, cse, c2, 8, 0); // never comes
        String sI1 = activate(addStudent(tpo, it, i1, 8, 0).get("email").asText());
        String head = head(tpo);
        String[] teacherCse = staff(head, "Tc", "TEACHER", List.of(cse)), teacherIt = staff(head, "Ti", "TEACHER", List.of(it));
        String[] dean = staff(head, "Dean", "DEAN", List.of()), hodCse = staff(head, "Hodc", "HOD", List.of(cse));
        String cycle = post("/api/v1/exam/cycles", head, Map.of("name", "Sessional 1", "kind", "SESSIONAL_1", "academicYear", "2026-27")).data().get("id").asText();
        String csePaper = paper(head, cycle, cse, "CS1", teacherCse[0], teacherCse[1]);
        String itPaper = paper(head, cycle, it, "IT1", teacherIt[0], teacherIt[1]);
        assertThat(post("/api/v1/exam/cycles/" + cycle + "/publish", head, null).status()).isEqualTo(200);
        String cseTest = jdbc.queryForObject("select test_id from campus_exam_papers where id = ?", String.class, csePaper);
        String itTest = jdbc.queryForObject("select test_id from campus_exam_papers where id = ?", String.class, itPaper);

        // C1 writes and leaves the test once (a flag); I1 submits; C2 never starts
        String aC1 = post("/api/v1/college/student/prep/tests/" + cseTest + "/start", sC1, null).data().get("attemptId").asText();
        assertThat(call(multipart("/api/v1/college/student/prep/attempts/" + aC1 + "/proctor").param("kind", "TAB_HIDDEN"), sC1, null).status()).isEqualTo(200);
        String aI1 = post("/api/v1/college/student/prep/tests/" + itTest + "/start", sI1, null).data().get("attemptId").asText();
        assertThat(post("/api/v1/college/student/prep/attempts/" + aI1 + "/submit", sI1, Map.of("q1", Map.of("option", 1))).status()).isEqualTo(200);

        // head: both papers, every student, the flag and the event
        JsonNode b = get("/api/v1/exam/live/board", head).data();
        assertThat(b.get("allDepartments").asBoolean()).isTrue();
        assertThat(b.get("papers")).hasSize(2);
        assertThat(b.get("total").asInt()).isEqualTo(3);
        assertThat(b.get("writing").asInt()).isEqualTo(1);
        assertThat(b.get("submitted").asInt()).isEqualTo(1);
        assertThat(b.get("notStarted").asInt()).isEqualTo(1);
        assertThat(b.get("flagged").asInt()).as("C1 left the test").isEqualTo(1);
        assertThat(b.get("watch").asInt() + b.get("high").asInt()).isEqualTo(1);
        assertThat(b.get("cells")).hasSize(3);
        List<String> statuses = new ArrayList<>();
        b.get("cells").forEach(c -> statuses.add(c.get("r").asText() + ":" + c.get("s").asText()));
        assertThat(statuses).containsExactlyInAnyOrder(c1 + ":W", c2 + ":N", i1 + ":S");
        JsonNode cellC1 = null;
        for (JsonNode c : b.get("cells")) if (c.get("r").asText().equals(c1)) cellC1 = c;
        assertThat(cellC1.get("t").asInt()).as("left the test once").isEqualTo(1);
        assertThat(cellC1.get("a").asText()).isEqualTo(aC1);
        assertThat(b.get("attention").get(0).get("r").asText()).as("the flagged student comes first").isEqualTo(c1);
        assertThat(b.get("feed")).hasSize(1);
        assertThat(b.get("feed").get(0).get("kind").asText()).isEqualTo("TAB_HIDDEN");
        assertThat(b.get("feed").get(0).get("attemptId").asText()).isEqualTo(aC1);
        int sumLeft = 0;
        for (JsonNode n : b.get("leftPerMinute")) sumLeft += n.asInt();
        assertThat(sumLeft).as("the event is in the per-minute chart").isEqualTo(1);
        assertThat(b.get("depts")).hasSize(2);
        // every cell carries the batch, the year of study and the programme, so the page can filter by year; these students have no degree written
        int year = com.proveyu.exam.application.AcademicYear.yearOfStudy(2027, 4, java.time.LocalDate.now(), 6);
        assertThat(b.get("programmes")).hasSize(1);
        assertThat(b.get("programmes").get(0).asText()).isEqualTo("Not set");
        for (JsonNode c : b.get("cells")) {
            assertThat(c.get("b").asInt()).isEqualTo(2027);
            assertThat(c.get("y").asInt()).isEqualTo(year);
            assertThat(c.get("f").asBoolean()).isEqualTo(year == 4);
            assertThat(c.get("g").asInt()).isZero();
        }

        // the summary leaves the cells out
        assertThat(get("/api/v1/exam/live/board?cells=false", head).data().get("cells").isNull()).isTrue();

        // dean: everything; HOD of CSE: only the CSE paper and the two CSE students
        assertThat(get("/api/v1/exam/live/board", dean[0]).data().get("total").asInt()).isEqualTo(3);
        JsonNode hb = get("/api/v1/exam/live/board", hodCse[0]).data();
        assertThat(hb.get("allDepartments").asBoolean()).isFalse();
        assertThat(hb.get("total").asInt()).isEqualTo(2);
        assertThat(hb.get("papers")).hasSize(1);
        assertThat(hb.get("papers").get(0).get("code").asText()).isEqualTo("CS1");
        assertThat(hb.get("depts")).hasSize(1);
        assertThat(hb.get("depts").get(0).get("code").asText()).isEqualTo("CSE");
        assertThat(hb.get("cells")).hasSize(2);

        // refused: a teacher, a student, the placement cell, nobody signed in
        assertThat(get("/api/v1/exam/live/board", teacherCse[0]).status()).isEqualTo(403);
        assertThat(get("/api/v1/exam/live/board", sC1).status()).isIn(401, 403);
        assertThat(get("/api/v1/exam/live/board", tpo).status()).isIn(401, 403);
        assertThat(get("/api/v1/exam/live/board", null).status()).isIn(401, 403);
    }

    @Test
    void theBoardShowsOnlyThePaperThatIsLiveAndTheRecordOfAnyOtherPaperOnRequest() throws Exception {
        String tpo = registerCollege("lv");
        String cse = addBranch(tpo, "CSE"), it = addBranch(tpo, "IT");
        addStudent(tpo, cse, "C1" + uid(), 8, 0); addStudent(tpo, cse, "C2" + uid(), 8, 0); addStudent(tpo, it, "I1" + uid(), 8, 0);
        String head = head(tpo);
        String[] teacherCse = staff(head, "Tc", "TEACHER", List.of(cse)), teacherIt = staff(head, "Ti", "TEACHER", List.of(it));
        String[] hodCse = staff(head, "Hodc", "HOD", List.of(cse));
        String cycle = post("/api/v1/exam/cycles", head, Map.of("name", "Two shifts", "kind", "SESSIONAL_1", "academicYear", "2026-27")).data().get("id").asText();
        String live = paper(head, cycle, cse, "CS1", teacherCse[0], teacherCse[1], -5, 40);       // writing now
        String later = paper(head, cycle, it, "IT1", teacherIt[0], teacherIt[1], 25, 60);        // the next shift
        assertThat(post("/api/v1/exam/cycles/" + cycle + "/publish", head, null).status()).isEqualTo(200);

        // default: only the paper that is live; the next shift is listed beside the board, not counted in it
        JsonNode b = get("/api/v1/exam/live/board", head).data();
        assertThat(b.get("papers")).hasSize(1);
        assertThat(b.get("papers").get(0).get("code").asText()).isEqualTo("CS1");
        assertThat(b.get("total").asInt()).isEqualTo(2);
        assertThat(b.get("cells")).hasSize(2);
        assertThat(b.get("scope").asText()).isEqualTo("live");
        assertThat(b.get("slots")).hasSize(1);
        assertThat(b.get("slots").get(0).get("code").asText()).isEqualTo("IT1");
        assertThat(b.get("slots").get(0).get("phase").asText()).isEqualTo("UPCOMING");
        // all: both papers, as the board used to show them
        JsonNode all = get("/api/v1/exam/live/board?scope=all", head).data();
        assertThat(all.get("papers")).hasSize(2);
        assertThat(all.get("total").asInt()).isEqualTo(3);
        // one paper, whatever its phase
        JsonNode one = get("/api/v1/exam/live/board?scope=" + later, head).data();
        assertThat(one.get("papers")).hasSize(1);
        assertThat(one.get("papers").get(0).get("code").asText()).isEqualTo("IT1");
        assertThat(one.get("total").asInt()).isEqualTo(1);
        // the list to pick a paper from: both, newest start first; an HOD sees only the paper of the own department
        JsonNode list = get("/api/v1/exam/live/papers", head).data();
        assertThat(list).hasSize(1);          // IT1 has not started yet: only started papers are listed
        assertThat(list.get(0).get("code").asText()).isEqualTo("CS1");
        assertThat(get("/api/v1/exam/live/papers", hodCse[0]).data()).hasSize(1);
        // an HOD cannot open the paper of another department; a bad scope is refused; a teacher is refused
        assertThat(get("/api/v1/exam/live/board?scope=" + later, hodCse[0]).data().get("papers")).isEmpty();
        assertThat(get("/api/v1/exam/live/board?scope=nonsense", head).status()).isEqualTo(400);
        assertThat(get("/api/v1/exam/live/papers", teacherCse[0]).status()).isEqualTo(403);
        assertThat(live).isNotBlank();
        // the exam reminders look at every college's papers: move these two far away so a test that counts reminders is not disturbed by them
        jdbc.update("update campus_exam_papers set starts_at = starts_at + interval 30 day, ends_at = ends_at + interval 30 day where cycle_id = ?", cycle);
    }
}
