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
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;

/** Electives: the class teacher registers the students of the class, the subject teacher keeps the subject's list, and a paper goes only to the registered students. */
class ExamElectiveIT extends IntegrationTestBase {
    @Autowired private UserRepository users;
    @Autowired private PasswordEncoder encoder;
    @Autowired private JdbcTemplate jdbc;

    private static final String PAPER = """
            {"title": "%s", "durationMinutes": 30, "sections": [{"name": "A", "questions": [{"type": "MCQ", "text": "2 + 2 = ?", "options": ["3", "4", "5", "6"], "answer": 1}]}]}""";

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

    private Resp del(String url, String token) throws Exception {
        return call(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete(url), token, null);
    }

    private Resp upload(String token, String paperId) throws Exception {
        return call(multipart("/api/v1/exam/papers/" + paperId + "/upload").file(new MockMultipartFile("file", "p.json", "application/json", PAPER.formatted("ML").getBytes())), token, null);
    }

    private List<String> rolls(JsonNode list) {
        List<String> out = new ArrayList<>();
        list.forEach(n -> out.add(n.get("rollNumber").asText()));
        return out;
    }

    @Test
    void classTeacherSubjectTeacherAndAPaperThatGoesOnlyToTheRegisteredStudents() throws Exception {
        String tpo = registerCollege("el");
        String cse = addBranch(tpo, "CSE"), it = addBranch(tpo, "IT");
        String c1 = "C1" + uid(), c2 = "C2" + uid(), c3 = "C3" + uid(), i1 = "I1" + uid();
        String e1 = addStudent(tpo, cse, c1, 8, 0).get("email").asText(), e2 = addStudent(tpo, cse, c2, 8, 0).get("email").asText();
        addStudent(tpo, cse, c3, 8, 0);
        String s1 = activate(e1), s2 = activate(e2);
        addStudent(tpo, it, i1, 8, 0);
        String head = head(tpo);
        String[] classTeacher = staff(head, "Classteacher", "TEACHER", List.of(cse)), subjectTeacher = staff(head, "Subjectteacher", "TEACHER", List.of(cse)), other = staff(head, "Other", "TEACHER", List.of(cse));
        String[] coordinator = staff(head, "Coord", "EXAM_COORDINATOR", List.of());

        // sections: A has c1 and c2, B has c3
        List<JsonNode> secs = new ArrayList<>();
        post("/api/v1/exam/sections", head, Map.of("branchId", cse, "batchYear", 2027, "names", List.of("A", "B"))).data().forEach(secs::add);
        String secA = secs.stream().filter(s -> s.get("name").asText().equals("A")).findFirst().orElseThrow().get("id").asText();
        String secB = secs.stream().filter(s -> s.get("name").asText().equals("B")).findFirst().orElseThrow().get("id").asText();
        post("/api/v1/exam/students/assign", head, Map.of("rolls", List.of(c1, c2), "sectionId", secA));
        post("/api/v1/exam/students/assign", head, Map.of("rolls", List.of(c3), "sectionId", secB));

        // an elective and a common subject
        assertThat(post("/api/v1/exam/subjects", head, Map.of("code", "ML1", "name", "Machine Learning", "elective", true)).status()).isEqualTo(201);
        assertThat(post("/api/v1/exam/subjects", head, Map.of("code", "MA1", "name", "Maths")).status()).isEqualTo(201);
        List<JsonNode> subs = new ArrayList<>();
        get("/api/v1/exam/subjects", head).data().forEach(subs::add);
        JsonNode ml = subs.stream().filter(s -> s.get("code").asText().equals("ML1")).findFirst().orElseThrow();
        String mlId = ml.get("id").asText(), maId = subs.stream().filter(s -> s.get("code").asText().equals("MA1")).findFirst().orElseThrow().get("id").asText();
        assertThat(ml.get("elective").asBoolean()).isTrue();
        assertThat(ml.get("registered").asInt()).isZero();
        put("/api/v1/exam/subjects/" + mlId + "/teachers", head, Map.of("memberIds", List.of(subjectTeacher[1])));

        // the class teacher of section A: only the head or coordinator choose one, and only a teacher can be one
        assertThat(put("/api/v1/exam/classes/" + secA + "/class-teacher", head, Map.of("memberId", coordinator[1])).body().path("errorCode").asText()).isEqualTo("BAD_TEACHER");
        assertThat(put("/api/v1/exam/classes/" + secA + "/class-teacher", classTeacher[0], Map.of("memberId", classTeacher[1])).status()).isEqualTo(403);
        assertThat(put("/api/v1/exam/classes/" + secA + "/class-teacher", coordinator[0], Map.of("memberId", classTeacher[1])).status()).isEqualTo(200);
        assertThat(get("/api/v1/exam/me", classTeacher[0]).data().get("permissions").get("classTeacher").asBoolean()).isTrue();
        assertThat(get("/api/v1/exam/me", other[0]).data().get("permissions").get("classTeacher").asBoolean()).isFalse();
        JsonNode myClasses = get("/api/v1/exam/classes", classTeacher[0]).data();
        assertThat(myClasses).hasSize(1);
        assertThat(myClasses.get(0).get("students").asInt()).isEqualTo(2);
        assertThat(myClasses.get(0).get("mine").asBoolean()).isTrue();
        assertThat(get("/api/v1/exam/classes", other[0]).data()).as("a teacher who is not a class teacher has no class").isEmpty();
        assertThat(get("/api/v1/exam/classes", head).data()).hasSize(2);

        // the class teacher registers the class for the elective: only their own class, and only an elective
        JsonNode reg = get("/api/v1/exam/subjects/" + mlId + "/classes/" + secA, classTeacher[0]).data();
        assertThat(reg.get("students")).hasSize(2);
        assertThat(reg.get("registered").asInt()).isZero();
        String id1 = reg.get("students").get(0).get("rollNumber").asText().equals(c1) ? reg.get("students").get(0).get("studentId").asText() : reg.get("students").get(1).get("studentId").asText();
        String id2 = reg.get("students").get(0).get("rollNumber").asText().equals(c2) ? reg.get("students").get(0).get("studentId").asText() : reg.get("students").get(1).get("studentId").asText();
        String id3 = jdbc.queryForObject("select id from college_students where roll_number = ?", String.class, c3);
        assertThat(get("/api/v1/exam/subjects/" + mlId + "/classes/" + secB, classTeacher[0]).status()).as("not their class").isEqualTo(403);
        assertThat(get("/api/v1/exam/subjects/" + maId + "/classes/" + secA, classTeacher[0]).body().path("errorCode").asText()).isEqualTo("NOT_ELECTIVE");
        Resp set = put("/api/v1/exam/subjects/" + mlId + "/classes/" + secA, classTeacher[0], Map.of("studentIds", List.of(id1, id3)));
        assertThat(set.status()).as(set.body().toString()).isEqualTo(200);
        assertThat(set.data().get("registered").asInt()).as("c3 is in another class: ignored").isEqualTo(1);
        assertThat(jdbc.queryForObject("select count(*) from campus_exam_subject_students where subject_id = ?", Long.class, mlId)).isEqualTo(1L);

        // the subject teacher adds a student of another section; a student of another department is refused; a stranger cannot touch the list
        Resp add = post("/api/v1/exam/subjects/" + mlId + "/students", subjectTeacher[0], Map.of("rolls", List.of(c3, i1, "NOSUCH")));
        assertThat(add.status()).isEqualTo(200);
        assertThat(add.data().get("updated").asInt()).isEqualTo(1);
        assertThat(add.data().get("skipped").toString()).contains(i1).contains("NOSUCH");
        assertThat(post("/api/v1/exam/subjects/" + mlId + "/students", other[0], Map.of("rolls", List.of(c2))).status()).isEqualTo(403);
        assertThat(get("/api/v1/exam/subjects/" + mlId + "/students", other[0]).status()).isEqualTo(403);
        assertThat(post("/api/v1/exam/subjects/" + maId + "/students", head, Map.of("rolls", List.of(c2))).body().path("errorCode").asText()).isEqualTo("NOT_ELECTIVE");

        // who sees which list
        assertThat(rolls(get("/api/v1/exam/subjects/" + mlId + "/students", head).data())).containsExactlyInAnyOrder(c1, c3);
        assertThat(rolls(get("/api/v1/exam/subjects/" + mlId + "/students", subjectTeacher[0]).data())).containsExactlyInAnyOrder(c1, c3);
        assertThat(rolls(get("/api/v1/exam/subjects/" + mlId + "/students", classTeacher[0]).data())).as("a class teacher sees their own class only").containsExactly(c1);

        // a paper of the elective: no audience needed; a rule only narrows it; a common subject still needs an audience
        Instant now = Instant.now();
        Map<String, Object> proct = Map.of("camera", false, "voice", false, "tabSwitch", false, "screen", false, "fullscreen", false);
        assertThat(post("/api/v1/exam/cycles", head, Map.of("name", "Sessional 1", "kind", "SESSIONAL_1", "academicYear", "2026-27")).status()).isEqualTo(201);
        String cycle = get("/api/v1/exam/cycles", head).data().get(0).get("id").asText();
        assertThat(post("/api/v1/exam/cycles/" + cycle + "/papers", head, Map.of("subjectId", maId, "startsAt", now.toString(), "endsAt", now.plus(2, ChronoUnit.HOURS).toString(), "proctoring", proct)).body().path("errorCode").asText()).isEqualTo("AUDIENCE_REQUIRED");
        Resp paper = post("/api/v1/exam/cycles/" + cycle + "/papers", head, Map.of("subjectId", mlId, "startsAt", now.minus(5, ChronoUnit.MINUTES).toString(), "endsAt", now.plus(2, ChronoUnit.HOURS).toString(), "proctoring", proct));
        assertThat(paper.status()).as(paper.body().toString()).isEqualTo(201);
        assertThat(paper.data().get("students").asInt()).as("the two registered students, from two sections").isEqualTo(2);
        assertThat(paper.data().get("elective").asBoolean()).isTrue();
        String paperId = paper.data().get("id").asText();
        Resp narrowed = put("/api/v1/exam/papers/" + paperId, head, Map.of("subjectId", mlId, "startsAt", now.minus(5, ChronoUnit.MINUTES).toString(), "endsAt", now.plus(2, ChronoUnit.HOURS).toString(),
                "audience", List.of(Map.of("branchId", cse, "batchYear", 2027, "sectionIds", List.of(secA))), "proctoring", proct));
        assertThat(narrowed.data().get("students").asInt()).as("registered and in section A").isEqualTo(1);
        put("/api/v1/exam/papers/" + paperId, head, Map.of("subjectId", mlId, "startsAt", now.minus(5, ChronoUnit.MINUTES).toString(), "endsAt", now.plus(2, ChronoUnit.HOURS).toString(), "proctoring", proct));

        // the round cannot be published while an elective has nobody registered; here two are, so it can
        assertThat(upload(subjectTeacher[0], paperId).status()).isEqualTo(200);
        post("/api/v1/exam/papers/" + paperId + "/approve", head, null);
        assertThat(post("/api/v1/exam/cycles/" + cycle + "/publish", head, null).status()).isEqualTo(200);
        assertThat(jdbc.queryForObject("select count(*) from campus_exam_paper_students where paper_id = ?", Long.class, paperId)).isEqualTo(2L);
        assertThat(get("/api/v1/college/student/exams", s1).data()).as("c1 registered").hasSize(1);
        assertThat(get("/api/v1/college/student/exams", s2).data()).as("c2 is in section A but did not take the elective").isEmpty();

        // someone who joined late: added to the published paper by the head, told, and removed again while they have not started
        String testId = jdbc.queryForObject("select test_id from campus_exam_papers where id = ?", String.class, paperId);
        assertThat(post("/api/v1/exam/papers/" + paperId + "/students", subjectTeacher[0], Map.of("studentId", id2)).status()).isEqualTo(403);
        assertThat(post("/api/v1/exam/papers/" + paperId + "/students", head, Map.of("studentId", id2)).data().asInt()).isEqualTo(3);
        assertThat(get("/api/v1/college/student/exams", s2).data()).hasSize(1);
        assertThat(jdbc.queryForObject("select count(*) from notifications n join users u on u.id = n.user_id where u.email = ? and n.message like '%was added to your exams%'", Long.class, e2)).isEqualTo(1L);
        assertThat(del("/api/v1/exam/papers/" + paperId + "/students/" + id2, head).data().asInt()).isEqualTo(2);
        post("/api/v1/exam/papers/" + paperId + "/students", head, Map.of("studentId", id2));
        assertThat(post("/api/v1/college/student/prep/tests/" + testId + "/start", s2, null).status()).isEqualTo(200);
        assertThat(del("/api/v1/exam/papers/" + paperId + "/students/" + id2, head).body().path("errorCode").asText()).isEqualTo("STUDENT_HAS_ATTEMPT");

        // taking a student off the elective: the subject teacher can; everything is in the log
        assertThat(del("/api/v1/exam/subjects/" + mlId + "/students/" + id3, other[0]).status()).isEqualTo(403);
        assertThat(del("/api/v1/exam/subjects/" + mlId + "/students/" + id3, subjectTeacher[0]).status()).isEqualTo(200);
        assertThat(rolls(get("/api/v1/exam/subjects/" + mlId + "/students", head).data())).containsExactly(c1);
        assertThat(jdbc.queryForObject("select count(*) from campus_exam_registration_log where subject_id = ? and action = 'ADDED'", Long.class, mlId)).isEqualTo(2L);
        assertThat(jdbc.queryForObject("select count(*) from campus_exam_registration_log where subject_id = ? and action = 'REMOVED'", Long.class, mlId)).isEqualTo(1L);
        assertThat(jdbc.queryForObject("select by_name from campus_exam_registration_log where subject_id = ? and action = 'REMOVED'", String.class, mlId)).contains("Subjectteacher");
    }

    @Test
    void anotherCollegeCannotReachTheElectiveLists() throws Exception {
        String tpoA = registerCollege("ela"), tpoB = registerCollege("elb");
        String cse = addBranch(tpoA, "CSE");
        String roll = "R" + uid();
        addStudent(tpoA, cse, roll, 8, 0);
        String headA = head(tpoA), headB = head(tpoB);
        post("/api/v1/exam/subjects", headA, Map.of("code", "EL1", "name", "Elective", "elective", true));
        String subject = get("/api/v1/exam/subjects", headA).data().get(0).get("id").asText();
        assertThat(post("/api/v1/exam/subjects/" + subject + "/students", headA, Map.of("rolls", List.of(roll))).data().get("updated").asInt()).isEqualTo(1);
        assertThat(get("/api/v1/exam/subjects/" + subject + "/students", headB).status()).isEqualTo(404);
        assertThat(post("/api/v1/exam/subjects/" + subject + "/students", headB, Map.of("rolls", List.of(roll))).status()).isEqualTo(404);
        assertThat(get("/api/v1/exam/classes", headB).data()).isEmpty();
    }
}
