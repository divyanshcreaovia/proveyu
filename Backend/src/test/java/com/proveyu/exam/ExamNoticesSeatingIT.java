package com.proveyu.exam;

import com.fasterxml.jackson.databind.JsonNode;
import com.proveyu.auth.domain.Role;
import com.proveyu.auth.domain.User;
import com.proveyu.auth.infrastructure.UserRepository;
import com.proveyu.exam.application.ExamReminderService;
import com.proveyu.support.IntegrationTestBase;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockMultipartHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** Notices with files, labs and seats, and the reminders before an exam. */
class ExamNoticesSeatingIT extends IntegrationTestBase {
    @Autowired private UserRepository users;
    @Autowired private PasswordEncoder encoder;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private ExamReminderService reminders;

    private static final String PAPER = """
            {"title": "%s", "durationMinutes": 30, "sections": [{"name": "A", "questions": [{"type": "MCQ", "text": "2 + 2 = ?", "options": ["3", "4", "5", "6"], "answer": 1}]}]}""";
    private static final byte[] PDF = "%PDF-1.4\n1 0 obj\n<< /Type /Catalog >>\nendobj\ntrailer\n<< /Root 1 0 R >>\n%%EOF\n".getBytes(StandardCharsets.UTF_8);

    private String head(String tpo) throws Exception {
        String admin = "admin" + uid() + "@proveyu.test";
        users.save(User.builder().email(admin).fullName("Admin").passwordHash(encoder.encode("Admin@1234")).role(Role.ADMIN).active(true).emailVerifiedAt(Instant.now()).build());
        String email = "head" + uid() + "@college.test";
        String cid = get("/api/v1/college/settings/profile", tpo).data().get("collegeId").asText();
        assertThat(post("/api/v1/admin/exam-users", login(admin, "Admin@1234"), Map.of("collegeId", cid, "fullName", "Head", "email", email, "password", "Exam1234")).status()).isEqualTo(201);
        return login(email, "Exam1234");
    }

    private String staff(String head, String name, String role) throws Exception {
        String email = name.toLowerCase() + uid() + "@college.test";
        Resp r = post("/api/v1/exam/staff", head, Map.of("fullName", name, "email", email, "role", role, "departmentIds", List.of()));
        return login(email, r.data().get("temporaryPassword").asText());
    }

    private String activate(String email) throws Exception {
        String otp = post("/api/v1/auth/forgot-password", null, Map.of("email", email)).data().get("devOtp").asText();
        post("/api/v1/auth/reset-password", null, Map.of("email", email, "resetToken", otp, "newPassword", "Student123"));
        return login(email, "Student123");
    }

    private Resp del(String url, String token) throws Exception { return call(MockMvcRequestBuilders.delete(url), token, null); }

    private Resp getText(String url, String token) throws Exception { return call(MockMvcRequestBuilders.get(url), token, null); }

    private Resp notice(String token, String title, String scope, Map<String, String> extra, MockMultipartFile... files) throws Exception {
        MockMultipartHttpServletRequestBuilder b = MockMvcRequestBuilders.multipart("/api/v1/exam/notices");
        for (MockMultipartFile f : files) b.file(f);
        b.param("title", title).param("body", "Please read this carefully.").param("scope", scope);
        extra.forEach(b::param);
        return call(b, token, null);
    }

    private MockMultipartFile file(String name, byte[] bytes) { return new MockMultipartFile("files", name, "application/octet-stream", bytes); }

    private Resp upload(String token, String paperId) throws Exception {
        return call(MockMvcRequestBuilders.multipart("/api/v1/exam/papers/" + paperId + "/upload").file(new MockMultipartFile("file", "p.json", "application/json", PAPER.formatted("T").getBytes())), token, null);
    }

    private List<String> notes(String email, String type) {
        return jdbc.queryForList("select n.message from notifications n join users u on u.id = n.user_id where u.email = ? and n.type = ? order by n.created_at, n.message", String.class, email, type);
    }

    @Test
    void noticesWithFilesLabsSeatsAndReminders() throws Exception {
        String tpo = registerCollege("ns");
        String cse = addBranch(tpo, "CSE"), it = addBranch(tpo, "IT");
        String r1 = "C1" + uid(), r2 = "C2" + uid(), r3 = "C3" + uid(), ri = "I1" + uid();
        String e1 = addStudent(tpo, cse, r1, 8, 0).get("email").asText(), e2 = addStudent(tpo, cse, r2, 8, 0).get("email").asText(), e3 = addStudent(tpo, cse, r3, 8, 0).get("email").asText();
        String eIt = addStudent(tpo, it, ri, 8, 0).get("email").asText();
        String s1 = activate(e1), s3 = activate(e3);
        activate(e2);
        activate(eIt);
        String head = head(tpo), teacher = staff(head, "Teacher", "TEACHER"), dean = staff(head, "Dean", "DEAN");
        List<JsonNode> secs = new ArrayList<>();
        post("/api/v1/exam/sections", head, Map.of("branchId", cse, "batchYear", 2027, "names", List.of("A", "B"))).data().forEach(secs::add);
        String secA = secs.stream().filter(s -> s.get("name").asText().equals("A")).findFirst().orElseThrow().get("id").asText();
        String secB = secs.stream().filter(s -> s.get("name").asText().equals("B")).findFirst().orElseThrow().get("id").asText();
        post("/api/v1/exam/students/assign", head, Map.of("rolls", List.of(r1, r2), "sectionId", secA));
        post("/api/v1/exam/students/assign", head, Map.of("rolls", List.of(r3), "sectionId", secB));
        post("/api/v1/exam/subjects", head, Map.of("code", "S1", "name", "One"));
        post("/api/v1/exam/subjects", head, Map.of("code", "S2", "name", "Two"));
        List<JsonNode> subs = new ArrayList<>();
        get("/api/v1/exam/subjects", head).data().forEach(subs::add);
        String sub1 = subs.stream().filter(s -> s.get("code").asText().equals("S1")).findFirst().orElseThrow().get("id").asText();
        String sub2 = subs.stream().filter(s -> s.get("code").asText().equals("S2")).findFirst().orElseThrow().get("id").asText();
        String cycle = post("/api/v1/exam/cycles", head, Map.of("name", "Sessional 1", "kind", "SESSIONAL_1", "academicYear", "2026-27")).data().get("id").asText();
        Instant now = Instant.now();
        Map<String, Object> proct = Map.of("camera", false, "voice", false, "tabSwitch", false, "screen", false, "fullscreen", false);
        String paper1 = post("/api/v1/exam/cycles/" + cycle + "/papers", head, Map.of("subjectId", sub1, "startsAt", now.plus(3, ChronoUnit.HOURS).toString(), "endsAt", now.plus(6, ChronoUnit.HOURS).toString(),
                "audience", List.of(Map.of("branchId", cse, "batchYear", 2027)), "proctoring", proct)).data().get("id").asText();
        String paper2 = post("/api/v1/exam/cycles/" + cycle + "/papers", head, Map.of("subjectId", sub2, "startsAt", now.plus(4, ChronoUnit.HOURS).toString(), "endsAt", now.plus(5, ChronoUnit.HOURS).toString(),
                "audience", List.of(Map.of("branchId", it, "batchYear", 2027)), "proctoring", proct)).data().get("id").asText();
        assertThat(upload(head, paper1).status()).isEqualTo(200);
        assertThat(upload(head, paper2).status()).isEqualTo(200);

        // seating needs a published round
        String lab1 = post("/api/v1/exam/labs", head, Map.of("name", "Lab 1", "capacity", 2)).data().get("id").asText();
        String lab2 = post("/api/v1/exam/labs", head, Map.of("name", "Lab 2", "capacity", 5)).data().get("id").asText();
        assertThat(post("/api/v1/exam/papers/" + paper1 + "/seating/arrange", head, Map.of("labIds", List.of(lab1, lab2))).body().path("errorCode").asText()).isEqualTo("NOT_PUBLISHED");
        assertThat(post("/api/v1/exam/cycles/" + cycle + "/publish", head, null).status()).isEqualTo(200);

        // ---- notices
        assertThat(notice(teacher, "No", "ALL", Map.of()).status()).as("a teacher cannot send notices").isEqualTo(403);
        assertThat(notice(dean, "No", "ALL", Map.of()).status()).isEqualTo(403);
        assertThat(getText("/api/v1/exam/notices", dean).status()).as("the dean can read them").isEqualTo(200);
        assertThat(notice(head, "Bad file", "ALL", Map.of(), file("virus.exe", "MZ".getBytes())).status()).as("only documents").isEqualTo(400);
        assertThat(notice(head, "Too many", "ALL", Map.of(), file("a.pdf", PDF), file("b.pdf", PDF), file("c.pdf", PDF), file("d.pdf", PDF), file("e.pdf", PDF)).body().path("errorCode").asText()).isEqualTo("TOO_MANY_FILES");
        assertThat(notice(head, "Nobody", "RULES", Map.of("rules", "[{\"branchId\":\"" + it + "\",\"batchYear\":2031}]")).body().path("errorCode").asText()).isEqualTo("NO_RECIPIENTS");
        assertThat(notice(head, "Rules", "RULES", Map.of()).body().path("errorCode").asText()).isEqualTo("AUDIENCE_REQUIRED");

        Resp n1 = notice(head, "Lab arrangement", "RULES", Map.of("rules", "[{\"branchId\":\"" + cse + "\",\"batchYear\":2027,\"sectionIds\":[\"" + secA + "\"]}]"), file("seating.pdf", PDF));
        assertThat(n1.status()).as(n1.body().toString()).isEqualTo(201);
        assertThat(n1.data().get("recipients").asInt()).as("section A only").isEqualTo(2);
        assertThat(n1.data().get("scopeLabel").asText()).contains("CSE").contains("A");
        assertThat(n1.data().get("files")).hasSize(1);
        String noticeId = n1.data().get("id").asText(), fileId = n1.data().get("files").get(0).get("id").asText();
        assertThat(notes(e1, "EXAM_NOTICE")).hasSize(1);
        assertThat(notes(e1, "EXAM_NOTICE").get(0)).contains("Lab arrangement").contains("1 file");
        assertThat(notes(e3, "EXAM_NOTICE")).as("section B is not told").isEmpty();
        assertThat(notes(eIt, "EXAM_NOTICE")).isEmpty();

        JsonNode mine = getText("/api/v1/college/student/exam-notices", s1).data();
        assertThat(mine).hasSize(1);
        assertThat(mine.get(0).get("read").asBoolean()).isFalse();
        assertThat(mine.get(0).get("from").asText()).isEqualTo("Head");
        assertThat(getText("/api/v1/college/student/exam-notices", s3).data()).isEmpty();
        MvcResult dl = mvc.perform(MockMvcRequestBuilders.get("/api/v1/college/student/exam-notices/" + noticeId + "/files/" + fileId).header("Authorization", "Bearer " + s1)).andReturn();
        assertThat(dl.getResponse().getStatus()).isEqualTo(200);
        assertThat(dl.getResponse().getContentType()).isEqualTo("application/pdf");
        assertThat(dl.getResponse().getContentAsByteArray()).isEqualTo(PDF);
        assertThat(mvc.perform(MockMvcRequestBuilders.get("/api/v1/college/student/exam-notices/" + noticeId + "/files/" + fileId).header("Authorization", "Bearer " + s3)).andReturn().getResponse().getStatus()).as("a student it did not reach").isEqualTo(404);
        assertThat(post("/api/v1/college/student/exam-notices/" + noticeId + "/read", s1, null).status()).isEqualTo(200);
        assertThat(getText("/api/v1/college/student/exam-notices", s1).data().get(0).get("read").asBoolean()).isTrue();
        JsonNode staffList = getText("/api/v1/exam/notices", head).data();
        assertThat(staffList.get(0).get("recipients").asInt()).isEqualTo(2);
        assertThat(staffList.get(0).get("read").asInt()).isEqualTo(1);
        assertThat(mvc.perform(MockMvcRequestBuilders.get("/api/v1/exam/notices/" + noticeId + "/files/" + fileId).header("Authorization", "Bearer " + dean)).andReturn().getResponse().getStatus()).isEqualTo(200);

        assertThat(notice(head, "Everyone", "ALL", Map.of()).data().get("recipients").asInt()).isEqualTo(4);
        assertThat(notice(head, "The round", "CYCLE", Map.of("cycleId", cycle)).data().get("recipients").asInt()).as("every student of its papers").isEqualTo(4);
        assertThat(notice(head, "One paper", "PAPER", Map.of("paperId", paper1)).data().get("recipients").asInt()).isEqualTo(3);

        // ---- seating: labs
        assertThat(post("/api/v1/exam/labs", head, Map.of("name", "Lab 1", "capacity", 3)).status()).isEqualTo(409);
        assertThat(post("/api/v1/exam/labs", teacher, Map.of("name", "Lab 9", "capacity", 3)).status()).isEqualTo(403);
        assertThat(post("/api/v1/exam/papers/" + paper1 + "/seating/arrange", head, Map.of("labIds", List.of(lab1))).body().path("errorCode").asText()).as("3 students, 2 seats").isEqualTo("NOT_ENOUGH_SEATS");
        Resp arranged = post("/api/v1/exam/papers/" + paper1 + "/seating/arrange", head, Map.of("labIds", List.of(lab1, lab2)));
        assertThat(arranged.status()).as(arranged.body().toString()).isEqualTo(200);
        JsonNode rows = arranged.data().get("students");
        assertThat(rows).hasSize(3);
        assertThat(rows.get(0).get("labName").asText()).isEqualTo("Lab 1");
        assertThat(rows.get(0).get("seatNo").asInt()).isEqualTo(1);
        assertThat(rows.get(1).get("seatNo").asInt()).isEqualTo(2);
        assertThat(rows.get(2).get("labName").asText()).isEqualTo("Lab 2");
        assertThat(rows.get(2).get("seatNo").asInt()).isEqualTo(1);
        assertThat(arranged.data().get("unseated").asInt()).isZero();
        assertThat(notes(e1, "EXAM_SEAT")).as("not told yet").isEmpty();

        // another paper at an overlapping time never takes a seat that is in use
        Resp second = post("/api/v1/exam/papers/" + paper2 + "/seating/arrange", head, Map.of("labIds", List.of(lab1, lab2)));
        assertThat(second.status()).isEqualTo(200);
        assertThat(second.data().get("students").get(0).get("labName").asText()).isEqualTo("Lab 2");
        assertThat(second.data().get("students").get(0).get("seatNo").asInt()).as("seat 1 of Lab 2 is in use").isEqualTo(2);
        assertThat(del("/api/v1/exam/labs/" + lab1, head).body().path("errorCode").asText()).isEqualTo("LAB_IN_USE");
        assertThat(post("/api/v1/exam/papers/" + paper1 + "/seating/arrange", dean, Map.of("labIds", List.of(lab1))).status()).isEqualTo(403);
        assertThat(getText("/api/v1/exam/papers/" + paper1 + "/seating", dean).status()).isEqualTo(200);

        // before the seats are sent the student sees none; after, the seat is on the exam card and in the bell
        assertThat(get("/api/v1/college/student/exams", s1).data().get(0).get("seatLab").isNull()).isTrue();
        Resp sent = post("/api/v1/exam/papers/" + paper1 + "/seating/send", head, null);
        assertThat(sent.status()).isEqualTo(200);
        assertThat(notes(e1, "EXAM_SEAT")).hasSize(1);
        assertThat(notes(e1, "EXAM_SEAT").get(0)).contains("S1").contains("Lab 1").contains("seat 1");
        assertThat(notes(e3, "EXAM_SEAT").get(0)).contains("Lab 2");
        JsonNode card = get("/api/v1/college/student/exams", s1).data().get(0);
        assertThat(card.get("seatLab").asText()).isEqualTo("Lab 1");
        assertThat(card.get("seatNo").asInt()).isEqualTo(1);
        assertThat(del("/api/v1/exam/papers/" + paper1 + "/seating", head).body().path("errorCode").asText()).isEqualTo("SEATS_SENT");
        MvcResult csv = mvc.perform(MockMvcRequestBuilders.get("/api/v1/exam/papers/" + paper1 + "/seating/export").header("Authorization", "Bearer " + head)).andReturn();
        assertThat(csv.getResponse().getContentAsString()).contains(r1).contains("Lab 1").contains("Lab 2");

        // a student who joined late gets the next free seat, keeps everyone else's, and is told at once
        String late = "C4" + uid();
        String eLate = addStudent(tpo, cse, late, 8, 0).get("email").asText();
        activate(eLate);
        post("/api/v1/exam/students/assign", head, Map.of("rolls", List.of(late), "sectionId", secB));
        String lateId = jdbc.queryForObject("select id from college_students where roll_number = ?", String.class, late);
        assertThat(post("/api/v1/exam/papers/" + paper1 + "/students", head, Map.of("studentId", lateId)).status()).isEqualTo(200);
        JsonNode after = post("/api/v1/exam/papers/" + paper1 + "/seating/arrange", head, Map.of("labIds", List.of(lab1, lab2))).data();
        assertThat(after.get("unseated").asInt()).isZero();
        assertThat(after.get("students").get(0).get("seatNo").asInt()).as("the first student keeps their seat").isEqualTo(1);
        assertThat(notes(eLate, "EXAM_SEAT")).hasSize(1);
        assertThat(notes(e1, "EXAM_SEAT")).as("nobody else is told again").hasSize(1);

        // ---- reminders: a day before, and shortly before; each only once; the seat is in the message
        int first = reminders.runOnce(now);
        assertThat(first).isEqualTo(5); // 4 students of S1 + 1 of S2
        assertThat(notes(e1, "EXAM_REMINDER")).hasSize(1);
        assertThat(notes(e1, "EXAM_REMINDER").get(0)).contains("Reminder: S1").contains("Lab 1, seat 1");
        assertThat(notes(eIt, "EXAM_REMINDER").get(0)).as("the seats of S2 were not sent").doesNotContain("seat");
        assertThat(reminders.runOnce(now.plusSeconds(60))).as("once").isZero();
        assertThat(reminders.runOnce(now.plus(3, ChronoUnit.HOURS).minus(10, ChronoUnit.MINUTES))).as("S1 starts in 10 minutes").isEqualTo(4);
        assertThat(notes(e1, "EXAM_REMINDER")).hasSize(2);
        assertThat(notes(e1, "EXAM_REMINDER").stream().anyMatch(m -> m.contains("starts in 10 minutes"))).isTrue();
        assertThat(reminders.runOnce(now.plus(3, ChronoUnit.HOURS).minus(9, ChronoUnit.MINUTES))).isZero();

        // ---- another college sees none of it
        String tpoB = registerCollege("nsb");
        String headB = head(tpoB);
        assertThat(getText("/api/v1/exam/notices", headB).data()).isEmpty();
        assertThat(mvc.perform(MockMvcRequestBuilders.get("/api/v1/exam/notices/" + noticeId + "/files/" + fileId).header("Authorization", "Bearer " + headB)).andReturn().getResponse().getStatus()).isEqualTo(404);
        assertThat(getText("/api/v1/exam/papers/" + paper1 + "/seating", headB).status()).isEqualTo(404);
        assertThat(post("/api/v1/exam/papers/" + paper1 + "/seating/send", headB, null).status()).isEqualTo(404);
        assertThat(notice(headB, "Hijack", "PAPER", Map.of("paperId", paper1)).status()).isEqualTo(404);
        assertThat(get("/api/v1/exam/labs", headB).data()).isEmpty();
    }
}
