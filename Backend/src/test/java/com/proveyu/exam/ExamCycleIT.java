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
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;

/** Exam rounds: papers, who they are for, the teacher's upload and the head's approval, and publishing a whole round in one step. */
class ExamCycleIT extends IntegrationTestBase {
    @Autowired private UserRepository users;
    @Autowired private PasswordEncoder encoder;
    @Autowired private JdbcTemplate jdbc;

    private static final String PAPER = """
            {"title": "%s", "durationMinutes": 30, "sections": [{"name": "Aptitude", "questions": [
              {"type": "MCQ", "text": "2 + 2 = ?", "options": ["3", "4", "5", "6"], "answer": 1}]}]}""";

    private String adminToken() throws Exception {
        String email = "admin" + uid() + "@proveyu.test";
        users.save(User.builder().email(email).fullName("Platform admin").passwordHash(encoder.encode("Admin@1234")).role(Role.ADMIN).active(true).emailVerifiedAt(Instant.now()).build());
        return login(email, "Admin@1234");
    }

    private String collegeId(String tpo) throws Exception { return get("/api/v1/college/settings/profile", tpo).data().get("collegeId").asText(); }

    private String head(String tpo) throws Exception {
        String email = "head" + uid() + "@college.test";
        assertThat(post("/api/v1/admin/exam-users", adminToken(), Map.of("collegeId", collegeId(tpo), "fullName", "Head", "email", email, "password", "Exam1234")).status()).isEqualTo(201);
        return login(email, "Exam1234");
    }

    private String[] staff(String head, String name, String role, List<String> depts) throws Exception {
        String email = name.toLowerCase() + uid() + "@college.test";
        Resp r = post("/api/v1/exam/staff", head, Map.of("fullName", name, "email", email, "role", role, "departmentIds", depts));
        assertThat(r.status()).isEqualTo(201);
        return new String[]{login(email, r.data().get("temporaryPassword").asText()), r.data().get("staff").get("memberId").asText()};
    }

    private String activate(String email) throws Exception {
        String otp = post("/api/v1/auth/forgot-password", null, Map.of("email", email)).data().get("devOtp").asText();
        post("/api/v1/auth/reset-password", null, Map.of("email", email, "resetToken", otp, "newPassword", "Student123"));
        return login(email, "Student123");
    }

    private Resp upload(String token, String paperId, String title) throws Exception {
        return call(multipart("/api/v1/exam/papers/" + paperId + "/upload").file(new MockMultipartFile("file", "paper.json", "application/json", PAPER.formatted(title).getBytes())), token, null);
    }

    private Map<String, Object> paper(String subject, Instant from, Instant to, List<Map<String, Object>> audience) {
        return Map.of("subjectId", subject, "startsAt", from.toString(), "endsAt", to.toString(), "audience", audience,
                "proctoring", Map.of("camera", false, "voice", false, "tabSwitch", true, "screen", false, "fullscreen", false, "maxTabWarnings", 2));
    }

    @Test
    void aWholeRoundGoesFromPapersToStudentsInOneStep() throws Exception {
        String tpo = registerCollege("cy");
        String cse = addBranch(tpo, "CSE"), it = addBranch(tpo, "IT");
        String c1 = "C1" + uid(), c2 = "C2" + uid(), c3 = "C3" + uid(), i1 = "I1" + uid();
        String e1 = addStudent(tpo, cse, c1, 8, 0).get("email").asText(), e2 = addStudent(tpo, cse, c2, 8, 0).get("email").asText();
        String e3 = addStudent(tpo, cse, c3, 8, 0).get("email").asText(), eIt = addStudent(tpo, it, i1, 8, 0).get("email").asText();
        String s1 = activate(e1), s3 = activate(e3), sIt = activate(eIt);
        String head = head(tpo);
        String[] coord = staff(head, "Coordinator", "EXAM_COORDINATOR", List.of());
        String[] teacher = staff(head, "Teacher", "TEACHER", List.of(cse));
        String[] otherTeacher = staff(head, "Other", "TEACHER", List.of(cse));
        String[] dean = staff(head, "Dean", "DEAN", List.of());

        // sections: A holds c1 and c2, B holds c3
        List<JsonNode> secs = new java.util.ArrayList<>();
        post("/api/v1/exam/sections", head, Map.of("branchId", cse, "batchYear", 2027, "names", List.of("A", "B"))).data().forEach(secs::add);
        String secA = secs.stream().filter(s -> s.get("name").asText().equals("A")).findFirst().orElseThrow().get("id").asText();
        String secB = secs.stream().filter(s -> s.get("name").asText().equals("B")).findFirst().orElseThrow().get("id").asText();
        post("/api/v1/exam/students/assign", head, Map.of("rolls", List.of(c1, c2), "sectionId", secA));
        post("/api/v1/exam/students/assign", head, Map.of("rolls", List.of(c3), "sectionId", secB));
        post("/api/v1/exam/subjects", head, Map.of("code", "CS101", "name", "Programming", "branchId", cse));
        post("/api/v1/exam/subjects", head, Map.of("code", "CS102", "name", "Mathematics", "branchId", cse));
        List<JsonNode> subjects = new java.util.ArrayList<>();
        get("/api/v1/exam/subjects", head).data().forEach(subjects::add);
        String prog = subjects.stream().filter(s -> s.get("code").asText().equals("CS101")).findFirst().orElseThrow().get("id").asText();
        String math = subjects.stream().filter(s -> s.get("code").asText().equals("CS102")).findFirst().orElseThrow().get("id").asText();
        assertThat(put("/api/v1/exam/subjects/" + prog + "/teachers", head, Map.of("memberIds", List.of(teacher[1]))).status()).isEqualTo(200);

        // a round, and its first paper for section A of CSE 2027 only
        Resp cyc = post("/api/v1/exam/cycles", coord[0], Map.of("name", "Sessional 1", "kind", "SESSIONAL_1", "academicYear", "2026-27"));
        assertThat(cyc.status()).as(cyc.body().toString()).isEqualTo(201);
        String cycle = cyc.data().get("id").asText();
        assertThat(post("/api/v1/exam/cycles", coord[0], Map.of("name", "Sessional 1", "kind", "SESSIONAL_1", "academicYear", "2026-27")).status()).isEqualTo(409);
        assertThat(post("/api/v1/exam/cycles", teacher[0], Map.of("name", "X", "kind", "OTHER", "academicYear", "2026-27")).status()).as("a teacher does not plan rounds").isEqualTo(403);
        assertThat(post("/api/v1/exam/cycles", coord[0], Map.of("name", "Bad", "kind", "OTHER", "academicYear", "2026")).status()).isEqualTo(400);

        Instant now = Instant.now();
        List<Map<String, Object>> secOnlyA = List.of(Map.of("branchId", cse, "batchYear", 2027, "sectionIds", List.of(secA)));
        assertThat(post("/api/v1/exam/cycles/" + cycle + "/papers", coord[0], paper(prog, now.plus(1, ChronoUnit.HOURS), now.plus(1, ChronoUnit.HOURS).plusSeconds(60), secOnlyA)).status())
                .as("a window shorter than 5 minutes").isEqualTo(400);
        assertThat(post("/api/v1/exam/cycles/" + cycle + "/papers", coord[0], paper(prog, now.minus(5, ChronoUnit.MINUTES), now.plus(3, ChronoUnit.HOURS),
                List.of(Map.of("branchId", cse, "batchYear", 2027, "sectionIds", List.of(secA, "00000000-0000-0000-0000-000000000000"))))).status()).as("a section that does not exist").isEqualTo(400);
        Resp added = post("/api/v1/exam/cycles/" + cycle + "/papers", coord[0], paper(prog, now.minus(5, ChronoUnit.MINUTES), now.plus(3, ChronoUnit.HOURS), secOnlyA));
        assertThat(added.status()).as(added.body().toString()).isEqualTo(201);
        String paperId = added.data().get("id").asText();
        assertThat(added.data().get("students").asInt()).as("section A has two students").isEqualTo(2);
        assertThat(added.data().get("status").asText()).isEqualTo("AWAITING_PAPER");

        // not ready: the paper is missing
        JsonNode check = get("/api/v1/exam/cycles/" + cycle + "/check", coord[0]).data();
        assertThat(check.get("ready").asBoolean()).isFalse();
        assertThat(check.get("blockers").toString()).contains("CS101").contains("not been uploaded");
        assertThat(post("/api/v1/exam/cycles/" + cycle + "/publish", coord[0], null).body().path("errorCode").asText()).isEqualTo("NOT_READY");

        // only the teacher of the subject can upload; their paper waits for approval
        assertThat(upload(otherTeacher[0], paperId, "Nope").status()).isEqualTo(403);
        assertThat(upload(dean[0], paperId, "Nope").status()).isEqualTo(403);
        Resp up = upload(teacher[0], paperId, "Programming paper");
        assertThat(up.status()).as(up.body().toString()).isEqualTo(200);
        assertThat(up.data().get("status").asText()).isEqualTo("SUBMITTED");
        assertThat(up.data().get("questions").asInt()).isEqualTo(1);
        assertThat(get("/api/v1/exam/cycles/" + cycle + "/check", coord[0]).data().get("blockers").toString()).contains("waiting for your approval");
        assertThat(post("/api/v1/exam/papers/" + paperId + "/approve", teacher[0], null).status()).as("a teacher cannot approve").isEqualTo(403);

        // sent back with a note, uploaded again, approved
        Resp rej = post("/api/v1/exam/papers/" + paperId + "/reject", coord[0], Map.of("note", "Question 1 is unclear"));
        assertThat(rej.data().get("status").asText()).isEqualTo("AWAITING_PAPER");
        assertThat(rej.data().get("reviewNote").asText()).contains("unclear");
        assertThat(upload(teacher[0], paperId, "Programming paper v2").status()).isEqualTo(200);
        Resp appr = post("/api/v1/exam/papers/" + paperId + "/approve", coord[0], null);
        assertThat(appr.data().get("status").asText()).isEqualTo("APPROVED");
        String testId = appr.data().get("testId").asText();

        // the paper's test is not a placement test: not in the TPO's list, not in the students' placement list, and the TPO cannot use its tools
        assertThat(get("/api/v1/college/prep/tests", tpo).data().findValuesAsText("id")).doesNotContain(testId);
        assertThat(get("/api/v1/college/student/prep/tests", s1).data().findValuesAsText("id")).doesNotContain(testId);
        assertThat(post("/api/v1/college/prep/tests/results", tpo, Map.of("testIds", List.of(testId), "release", true, "force", true)).body().path("errorCode").asText()).isEqualTo("EXAM_PORTAL_TEST");
        assertThat(patch("/api/v1/college/prep/tests/" + testId + "/publish", tpo, Map.of("published", true)).body().path("errorCode").asText()).isEqualTo("EXAM_PORTAL_TEST");
        assertThat(get("/api/v1/college/prep/tests/" + testId + "/monitor", tpo).body().path("errorCode").asText()).isEqualTo("EXAM_PORTAL_TEST");

        // before publishing nobody can start it
        assertThat(post("/api/v1/college/student/prep/tests/" + testId + "/start", s1, null).status()).isEqualTo(404);

        // a second paper at the same time for the same students is a clash
        Resp second = post("/api/v1/exam/cycles/" + cycle + "/papers", coord[0], paper(math, now.minus(5, ChronoUnit.MINUTES), now.plus(3, ChronoUnit.HOURS),
                List.of(Map.of("branchId", cse, "batchYear", 2027))));
        assertThat(second.status()).isEqualTo(201);
        assertThat(second.data().get("students").asInt()).as("all sections of CSE 2027").isEqualTo(3);
        String secondId = second.data().get("id").asText();
        assertThat(upload(coord[0], secondId, "Maths paper").data().get("status").asText()).as("the coordinator's own upload is approved at once").isEqualTo("APPROVED");
        JsonNode clash = get("/api/v1/exam/cycles/" + cycle + "/check", coord[0]).data();
        assertThat(clash.get("ready").asBoolean()).isFalse();
        assertThat(clash.get("blockers").toString()).contains("at the same time for 2 students");

        // move the second paper after the first: now the round is ready
        Instant later = now.plus(5, ChronoUnit.HOURS);
        assertThat(put("/api/v1/exam/papers/" + secondId, coord[0], paper(math, later, later.plus(3, ChronoUnit.HOURS), List.of(Map.of("branchId", cse, "batchYear", 2027)))).status()).isEqualTo(200);
        JsonNode ready = get("/api/v1/exam/cycles/" + cycle + "/check", coord[0]).data();
        assertThat(ready.get("ready").asBoolean()).as(ready.toString()).isTrue();
        assertThat(ready.get("totalStudents").asInt()).isEqualTo(3);

        // publish: one step, every student told once, the papers open to exactly their students
        assertThat(post("/api/v1/exam/cycles/" + cycle + "/publish", teacher[0], null).status()).isEqualTo(403);
        Resp pub = post("/api/v1/exam/cycles/" + cycle + "/publish", coord[0], null);
        assertThat(pub.status()).as(pub.body().toString()).isEqualTo(200);
        assertThat(pub.data().get("cycle").get("status").asText()).isEqualTo("PUBLISHED");
        assertThat(jdbc.queryForObject("select count(*) from campus_exam_paper_students where paper_id = ?", Long.class, paperId)).isEqualTo(2L);
        assertThat(jdbc.queryForObject("select count(*) from campus_exam_paper_students where paper_id = ?", Long.class, secondId)).isEqualTo(3L);
        assertThat(notes(e1)).hasSize(1);
        assertThat(notes(e1).get(0)).contains("Sessional 1").contains("2 exams are scheduled").contains("Examinations");
        assertThat(notes(e3)).hasSize(1);
        assertThat(notes(e3).get(0)).contains("1 exam is scheduled");
        assertThat(notes(eIt)).as("a student of another department is not told").isEmpty();
        assertThat(jdbc.queryForObject("select published from prep_tests where id = ?", Integer.class, testId)).isEqualTo(1);
        assertThat(post("/api/v1/exam/cycles/" + cycle + "/papers", coord[0], paper(prog, later, later.plusSeconds(7200), secOnlyA)).status()).as("a published round is locked").isEqualTo(409);

        // the student's Examinations tab: only the papers given to them, in time order, as the engine's own cards
        JsonNode mineA = get("/api/v1/college/student/exams", s1).data();
        assertThat(mineA).hasSize(2);
        assertThat(mineA.get(0).get("subjectCode").asText()).isEqualTo("CS101");
        assertThat(mineA.get(0).get("cycleName").asText()).isEqualTo("Sessional 1");
        assertThat(mineA.get(0).get("card").get("id").asText()).isEqualTo(testId);
        assertThat(mineA.get(0).get("card").get("examStatus").asText()).isEqualTo("LIVE");
        assertThat(mineA.get(0).get("card").get("proctoring").get("tabSwitch").asBoolean()).isTrue();
        assertThat(mineA.get(0).get("card").get("proctoring").get("camera").asBoolean()).isFalse();
        assertThat(mineA.get(1).get("card").get("examStatus").asText()).isEqualTo("UPCOMING");
        assertThat(get("/api/v1/college/student/exams", s3).data()).as("section B was given the second paper only").hasSize(1);
        assertThat(get("/api/v1/college/student/exams", sIt).data()).as("another department sees none").isEmpty();
        assertThat(get("/api/v1/college/student/exams", head).status()).as("staff are not students").isEqualTo(403);

        // the engine lets in only the students of the section; the others get nothing
        assertThat(post("/api/v1/college/student/prep/tests/" + testId + "/start", s3, null).status()).as("section B was not given the first paper").isEqualTo(404);
        Resp start = post("/api/v1/college/student/prep/tests/" + testId + "/start", s1, null);
        assertThat(start.status()).as(start.body().toString()).isEqualTo(200);
        assertThat(get("/api/v1/college/student/prep/tests", s1).data().findValuesAsText("id")).as("still not in the placement list").doesNotContain(testId);
        assertThat(get("/api/v1/college/student/exams", s1).data().get(0).get("card").get("inProgressAttemptId").asText()).isEqualTo(start.data().get("attemptId").asText());

        // once a student has started, the round cannot be withdrawn
        assertThat(post("/api/v1/exam/cycles/" + cycle + "/unpublish", coord[0], null).body().path("errorCode").asText()).isEqualTo("CYCLE_HAS_ATTEMPTS");
        // the setup that a paper depends on cannot be pulled away
        assertThat(call(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete("/api/v1/exam/sections/" + secA), head, null).body().path("errorCode").asText()).isEqualTo("SECTION_IN_USE");
        assertThat(call(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete("/api/v1/exam/subjects/" + prog), head, null).body().path("errorCode").asText()).isEqualTo("SUBJECT_IN_USE");
    }

    @Test
    void aRoundCanBeWithdrawnBeforeAnyoneStartsAndCollegesStayApart() throws Exception {
        String tpoA = registerCollege("cya"), tpoB = registerCollege("cyb");
        String cseA = addBranch(tpoA, "CSE"), cseB = addBranch(tpoB, "CSE");
        String rollA = "A" + uid();
        String emailA = addStudent(tpoA, cseA, rollA, 8, 0).get("email").asText();
        String headA = head(tpoA), headB = head(tpoB);
        post("/api/v1/exam/subjects", headA, Map.of("code", "CS1", "name", "Programming"));
        String subject = get("/api/v1/exam/subjects", headA).data().get(0).get("id").asText();
        String cycle = post("/api/v1/exam/cycles", headA, Map.of("name", "Mid sem", "kind", "MID_SEMESTER", "academicYear", "2026-27")).data().get("id").asText();
        Instant now = Instant.now();
        String paperId = post("/api/v1/exam/cycles/" + cycle + "/papers", headA, paper(subject, now.plus(1, ChronoUnit.HOURS), now.plus(4, ChronoUnit.HOURS), List.of(Map.of("branchId", cseA, "batchYear", 2027))))
                .data().get("id").asText();
        Resp firstUpload = upload(headA, paperId, "Paper");
        assertThat(firstUpload.status()).as(firstUpload.body().toString()).isEqualTo(200);

        // college B sees nothing of college A's rounds and cannot reach them
        assertThat(get("/api/v1/exam/cycles", headB).data()).isEmpty();
        assertThat(get("/api/v1/exam/cycles/" + cycle, headB).status()).isEqualTo(404);
        assertThat(post("/api/v1/exam/cycles/" + cycle + "/publish", headB, null).status()).isEqualTo(404);
        assertThat(post("/api/v1/exam/papers/" + paperId + "/approve", headB, null).status()).isEqualTo(404);
        assertThat(upload(headB, paperId, "Hijack").status()).isEqualTo(404);
        assertThat(post("/api/v1/exam/cycles/" + cycle + "/papers", headB, paper(subject, now.plus(1, ChronoUnit.HOURS), now.plus(4, ChronoUnit.HOURS), List.of(Map.of("branchId", cseB, "batchYear", 2027)))).status())
                .as("another college's subject").isEqualTo(404);
        assertThat(post("/api/v1/exam/cycles", headB, Map.of("name", "Mid sem", "kind", "MID_SEMESTER", "academicYear", "2026-27")).status()).as("the same name is fine in another college").isEqualTo(201);

        // publish, then withdraw: the students are told both times, the test closes again
        assertThat(post("/api/v1/exam/cycles/" + cycle + "/publish", headA, null).status()).isEqualTo(200);
        assertThat(notes(emailA)).hasSize(1);
        Resp back = post("/api/v1/exam/cycles/" + cycle + "/unpublish", headA, null);
        assertThat(back.status()).as(back.body().toString()).isEqualTo(200);
        assertThat(back.data().get("cycle").get("status").asText()).isEqualTo("DRAFT");
        assertThat(notes(emailA)).hasSize(2);
        assertThat(notes(emailA)).anyMatch(m -> m.contains("withdrawn")).anyMatch(m -> m.contains("is scheduled for you"));
        assertThat(jdbc.queryForObject("select count(*) from campus_exam_paper_students where paper_id = ?", Long.class, paperId)).isZero();

        // a draft round can be deleted with its papers and their tests
        String testId = get("/api/v1/exam/cycles/" + cycle, headA).data().get("papers").get(0).get("testId").asText();
        assertThat(call(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete("/api/v1/exam/cycles/" + cycle), headA, null).status()).isEqualTo(200);
        assertThat(jdbc.queryForObject("select count(*) from prep_tests where id = ?", Long.class, testId)).isZero();
    }

    private List<String> notes(String email) {
        return jdbc.queryForList("select n.message from notifications n join users u on u.id = n.user_id where u.email = ? and n.type = 'EXAM_SCHEDULE' order by n.created_at, n.message", String.class, email);
    }
}
