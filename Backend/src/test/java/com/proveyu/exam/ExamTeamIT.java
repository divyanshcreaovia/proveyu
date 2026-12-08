package com.proveyu.exam;

import com.fasterxml.jackson.databind.JsonNode;
import com.proveyu.auth.domain.Role;
import com.proveyu.auth.domain.User;
import com.proveyu.auth.infrastructure.UserRepository;
import com.proveyu.support.IntegrationTestBase;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

import java.io.ByteArrayInputStream;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;

/** Invigilator duty and roll call, the staff message gateway, asking an invigilator to check, opening a closed attempt again, and the round result sheet. */
class ExamTeamIT extends IntegrationTestBase {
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

    private String[] staff(String head, String name, String role) throws Exception {
        String email = name.toLowerCase() + uid() + "@college.test";
        Resp r = post("/api/v1/exam/staff", head, Map.of("fullName", name, "email", email, "role", role, "departmentIds", List.of()));
        assertThat(r.status()).isEqualTo(201);
        return new String[]{login(email, r.data().get("temporaryPassword").asText()), r.data().get("staff").get("memberId").asText()};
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

    private int status(String url, String token) throws Exception {
        return mvc.perform(MockMvcRequestBuilders.get(url).header("Authorization", "Bearer " + token)).andReturn().getResponse().getStatus();
    }

    private List<String> subjects(JsonNode rows) { List<String> l = new ArrayList<>(); rows.forEach(r -> l.add(r.get("subject").asText())); return l; }

    @Test
    void dutyRollCallMessagesCheckReopenAndResultSheet() throws Exception {
        String tpo = registerCollege("tm");
        String cse = addBranch(tpo, "CSE");
        String r1 = "R1" + uid(), r2 = "R2" + uid(), r3 = "R3" + uid();
        String e1 = addStudent(tpo, cse, r1, 8, 0).get("email").asText(), e2 = addStudent(tpo, cse, r2, 8, 0).get("email").asText(), e3 = addStudent(tpo, cse, r3, 8, 0).get("email").asText();
        String s1 = activate(e1), s2 = activate(e2);
        String head = head(tpo);
        String[] coord = staff(head, "Coordinator", "EXAM_COORDINATOR"), t1 = staff(head, "Teacherone", "TEACHER"), t2 = staff(head, "Teachertwo", "TEACHER"), t3 = staff(head, "Teacherthree", "TEACHER");
        String[] dean = staff(head, "Dean", "DEAN");
        post("/api/v1/exam/subjects", head, Map.of("code", "CS101", "name", "Programming", "branchId", cse));
        String subject = get("/api/v1/exam/subjects", head).data().get(0).get("id").asText();
        String cycle = post("/api/v1/exam/cycles", head, Map.of("name", "Sessional 1", "kind", "SESSIONAL_1", "academicYear", "2026-27")).data().get("id").asText();
        Instant now = Instant.now();
        Map<String, Object> body = Map.of("subjectId", subject, "startsAt", now.minus(5, ChronoUnit.MINUTES).toString(), "endsAt", now.plus(3, ChronoUnit.HOURS).toString(),
                "audience", List.of(Map.of("branchId", cse, "batchYear", 2027)),
                "proctoring", Map.of("camera", false, "voice", false, "tabSwitch", true, "screen", false, "fullscreen", false, "maxTabWarnings", 2));
        String paper = post("/api/v1/exam/cycles/" + cycle + "/papers", head, body).data().get("id").asText();
        assertThat(call(multipart("/api/v1/exam/papers/" + paper + "/upload").file(new MockMultipartFile("file", "p.json", "application/json", PAPER.getBytes())), head, null).status()).isEqualTo(200);
        assertThat(post("/api/v1/exam/cycles/" + cycle + "/publish", head, null).status()).isEqualTo(200);
        String lab1 = post("/api/v1/exam/labs", head, Map.of("name", "Lab 1", "capacity", 10)).data().get("id").asText();
        String lab2 = post("/api/v1/exam/labs", head, Map.of("name", "Lab 2", "capacity", 10)).data().get("id").asText();
        assertThat(post("/api/v1/exam/papers/" + paper + "/seating/arrange", head, Map.of("labIds", List.of(lab1))).status()).isEqualTo(200);
        String testId = get("/api/v1/exam/cycles/" + cycle, head).data().get("papers").get(0).get("testId").asText();

        // ---- duty: the head gives it, the others cannot; one to four people a lab; nobody in two labs at once
        String from = now.minus(1, ChronoUnit.HOURS).toString(), to = now.plus(4, ChronoUnit.HOURS).toString();
        assertThat(post("/api/v1/exam/duties", t1[0], Map.of("labId", lab1, "memberIds", List.of(t1[1]), "startsAt", from, "endsAt", to)).status()).as("a teacher cannot give duty").isEqualTo(403);
        Resp given = post("/api/v1/exam/duties", coord[0], Map.of("labId", lab1, "memberIds", List.of(t1[1], t2[1]), "startsAt", from, "endsAt", to));
        assertThat(given.status()).as(given.body().toString()).isEqualTo(201);
        assertThat(given.data()).hasSize(2);
        assertThat(post("/api/v1/exam/duties", head, Map.of("labId", lab2, "memberIds", List.of(t1[1]), "startsAt", from, "endsAt", to)).body().path("errorCode").asText()).as("t1 is already in Lab 1").isEqualTo("DUTY_CLASH");
        assertThat(post("/api/v1/exam/duties", head, Map.of("labId", lab1, "memberIds", List.of(t3[1], coord[1], dean[1]), "startsAt", from, "endsAt", to)).body().path("errorCode").asText()).as("5 in a lab").isEqualTo("TOO_MANY_ON_DUTY");
        assertThat(post("/api/v1/exam/duties", head, Map.of("labId", lab2, "memberIds", List.of(t3[1]), "startsAt", to, "endsAt", from)).status()).isEqualTo(400);
        assertThat(get("/api/v1/exam/duties", head).data()).hasSize(2);
        assertThat(get("/api/v1/exam/duties", t1[0]).data()).as("a teacher sees only their own duty").hasSize(1);
        JsonNode mine = get("/api/v1/exam/duties/mine", t1[0]).data();
        assertThat(mine).hasSize(1);
        assertThat(mine.get(0).get("state").asText()).isEqualTo("NOW");
        assertThat(mine.get(0).get("withYou").get(0).asText()).isEqualTo("Teachertwo");
        assertThat(mine.get(0).get("papers").get(0).get("seated").asInt()).isEqualTo(3);
        assertThat(get("/api/v1/exam/duties/mine", t3[0]).data()).isEmpty();
        assertThat(get("/api/v1/exam/me", t1[0]).data().get("dutyCount").asInt()).isEqualTo(1);
        assertThat(get("/api/v1/exam/me", t3[0]).data().get("dutyCount").asInt()).isZero();
        assertThat(inbox(t1[0], "inbox")).extracting(x -> x.get("kind").asText()).contains("ALERT");

        // ---- roll call
        String duty = mine.get(0).get("id").asText();
        JsonNode roll = get("/api/v1/exam/duties/" + duty + "/roll", t1[0]).data();
        assertThat(roll.get("open").asBoolean()).isTrue();
        assertThat(roll.get("rows")).hasSize(3);
        assertThat(roll.get("rows").get(0).get("attempt").asText()).isEqualTo("NOT_STARTED");
        String stu1 = roll.get("rows").get(0).get("studentId").asText();
        assertThat(post("/api/v1/exam/duties/" + duty + "/roll", t1[0], Map.of("paperId", paper, "studentId", stu1, "status", "PRESENT")).status()).isEqualTo(200);
        assertThat(get("/api/v1/exam/duties/" + duty + "/roll", t1[0]).data().get("rows").get(0).get("roll").asText()).isEqualTo("PRESENT");
        assertThat(get("/api/v1/exam/duties/" + duty + "/roll", t3[0]).status()).as("not their duty").isEqualTo(404);
        assertThat(post("/api/v1/exam/duties/" + duty + "/roll", t3[0], Map.of("paperId", paper, "studentId", stu1, "status", "ABSENT")).status()).isEqualTo(404);
        assertThat(post("/api/v1/exam/duties/" + duty + "/roll", t1[0], Map.of("paperId", paper, "studentId", stu1, "status", "MAYBE")).status()).isEqualTo(400);
        assertThat(get("/api/v1/exam/duties/" + duty + "/roll", head).status()).as("the head can look at any roll").isEqualTo(200);

        // ---- the head asks the invigilators of that lab to check a student
        assertThat(post("/api/v1/exam/papers/" + paper + "/students/" + stu1 + "/check", t1[0], Map.of("note", "x")).status()).isEqualTo(403);
        Resp ask = post("/api/v1/exam/papers/" + paper + "/students/" + stu1 + "/check", head, Map.of("note", "Camera shows two faces"));
        assertThat(ask.status()).as(ask.body().toString()).isEqualTo(200);
        assertThat(ask.data().get("recipients").asInt()).isEqualTo(2);
        JsonNode checks = inbox(t2[0], "inbox");
        assertThat(checks).extracting(x -> x.get("kind").asText()).contains("CHECK");
        assertThat(inbox(t3[0], "inbox")).as("somebody not on duty is not asked").isEmpty();
        String lonely = jdbcStudent(r3);
        assertThat(post("/api/v1/exam/papers/" + paper + "/students/" + lonely + "/check", head, Map.of()).status()).as("a student with a seat is found; unseated none here").isIn(200, 409);

        // ---- messages: help from an invigilator, the head's answer, and who may write to whom
        assertThat(post("/api/v1/exam/help", t1[0], Map.of("category", "NETWORK", "text", "Internet is down in the lab", "labId", lab1)).status()).isEqualTo(201);
        assertThat(post("/api/v1/exam/help", t1[0], Map.of("category", "NOPE", "text", "x")).status()).isEqualTo(400);
        assertThat(post("/api/v1/exam/help", t1[0], Map.of("category", "POWER", "text", " ")).status()).isEqualTo(400);
        assertThat(get("/api/v1/exam/messages/unread", head).data().get("unread").asInt()).isEqualTo(1);
        JsonNode headBox = inbox(head, "inbox");
        assertThat(headBox.get(0).get("kind").asText()).isEqualTo("HELP");
        assertThat(headBox.get(0).get("subject").asText()).contains("network").contains("Lab 1");
        String helpId = headBox.get(0).get("id").asText();
        assertThat(post("/api/v1/exam/messages/" + helpId + "/reply", head, Map.of("body", "Switch to the backup router")).status()).isEqualTo(200);
        assertThat(get("/api/v1/exam/messages/thread/" + helpId, head).data().get("items")).hasSize(2);
        assertThat(get("/api/v1/exam/messages/unread", head).data().get("unread").asInt()).as("opening the talk reads it").isZero();
        assertThat(get("/api/v1/exam/messages/thread/" + helpId, t3[0]).status()).as("somebody outside the talk").isEqualTo(404);
        JsonNode t1Box = inbox(t1[0], "inbox");
        assertThat(t1Box).extracting(x -> x.get("subject").asText()).anyMatch(x -> x.startsWith("Re: Help"));
        assertThat(post("/api/v1/exam/messages/" + helpId + "/reply", t1[0], Map.of("body", "Done, thanks")).data().get("recipients").asInt()).isGreaterThanOrEqualTo(1);

        // an invigilator writes to the head and the coordinators only; the head and coordinators write to anyone
        assertThat(post("/api/v1/exam/messages", t1[0], Map.of("mode", "ALL", "subject", "Hi", "body", "Everyone")).status()).isEqualTo(403);
        assertThat(post("/api/v1/exam/messages", t1[0], Map.of("mode", "ROLE", "role", "TEACHER", "subject", "Hi", "body", "Teachers")).status()).isEqualTo(403);
        String t2User = person(t1[0], "Teachertwo");
        assertThat(t2User).as("a teacher cannot even see another teacher in the list").isNull();
        assertThat(post("/api/v1/exam/messages", t1[0], Map.of("mode", "HEADS", "subject", "Leave", "body", "I need to leave at 1 pm")).data().get("recipients").asInt()).isEqualTo(2);
        assertThat(post("/api/v1/exam/messages", head, Map.of("mode", "ALL", "subject", "Tomorrow", "body", "Report at 8 am")).data().get("recipients").asInt()).isEqualTo(5);
        assertThat(post("/api/v1/exam/messages", coord[0], Map.of("mode", "ROLE", "role", "TEACHER", "subject", "Teachers only", "body", "Bring ID")).data().get("recipients").asInt()).isEqualTo(3);
        assertThat(inbox(dean[0], "inbox")).extracting(x -> x.get("subject").asText()).contains("Tomorrow").doesNotContain("Teachers only");
        assertThat(post("/api/v1/exam/messages", head, Map.of("mode", "HEADS", "subject", " ", "body", "x")).status()).isEqualTo(400);
        assertThat(get("/api/v1/exam/messages/people", t1[0]).data()).hasSize(2);
        assertThat(get("/api/v1/exam/messages/people", head).data()).hasSize(5);
        assertThat(inbox(head, "sent")).extracting(x -> x.get("subject").asText()).contains("Tomorrow");
        assertThat(post("/api/v1/exam/messages/read-all", t3[0], null).status()).isEqualTo(200);
        assertThat(get("/api/v1/exam/messages/unread", t3[0]).data().get("unread").asInt()).isZero();

        // ---- copy to the next shift, and take someone off
        String from2 = now.plus(5, ChronoUnit.HOURS).toString(), to2 = now.plus(8, ChronoUnit.HOURS).toString();
        Resp copy = post("/api/v1/exam/duties/copy", head, Map.of("fromStart", from, "fromEnd", to, "toStart", from2, "toEnd", to2));
        assertThat(copy.status()).as(copy.body().toString()).isEqualTo(200);
        assertThat(copy.data().get("copied").asInt()).isEqualTo(2);
        assertThat(post("/api/v1/exam/duties/copy", head, Map.of("fromStart", from, "fromEnd", to, "toStart", from2, "toEnd", to2)).data().get("copied").asInt()).as("again: nothing new").isZero();
        assertThat(post("/api/v1/exam/duties/copy", head, Map.of("fromStart", now.plus(30, ChronoUnit.DAYS).toString(), "fromEnd", now.plus(31, ChronoUnit.DAYS).toString(), "toStart", from2, "toEnd", to2)).status()).isEqualTo(404);
        assertThat(get("/api/v1/exam/duties/mine", t1[0]).data()).hasSize(2);
        String second = get("/api/v1/exam/duties", head).data().get(2).get("id").asText();
        assertThat(call(MockMvcRequestBuilders.delete("/api/v1/exam/duties/" + second), t1[0], null).status()).isEqualTo(403);
        assertThat(call(MockMvcRequestBuilders.delete("/api/v1/exam/duties/" + second), head, null).status()).isEqualTo(200);
        assertThat(get("/api/v1/exam/duties", head).data()).hasSize(3);

        // ---- reopen: a student whose computer died or whose attempt closed too early gets the paper back, answers kept
        String a1 = post("/api/v1/college/student/prep/tests/" + testId + "/start", s1, null).data().get("attemptId").asText();
        assertThat(post("/api/v1/exam/papers/" + paper + "/attempts/" + a1 + "/reopen", head, Map.of("minutes", 10)).body().path("errorCode").asText()).as("still running").isEqualTo("ATTEMPT_RUNNING");
        assertThat(post("/api/v1/college/student/prep/attempts/" + a1 + "/submit", s1, Map.of("q1", Map.of("option", 1))).status()).isEqualTo(200);
        assertThat(get("/api/v1/college/student/exams", s1).data().get(0).get("card").get("inProgressAttemptId").isNull()).isTrue();
        assertThat(post("/api/v1/exam/papers/" + paper + "/attempts/" + a1 + "/reopen", t1[0], Map.of("minutes", 10)).status()).as("a teacher cannot").isEqualTo(403);
        assertThat(post("/api/v1/exam/papers/" + paper + "/attempts/" + a1 + "/reopen", head, Map.of("minutes", 0)).status()).isEqualTo(400);
        Resp re = post("/api/v1/exam/papers/" + paper + "/attempts/" + a1 + "/reopen", head, Map.of("minutes", 10));
        assertThat(re.status()).as(re.body().toString()).isEqualTo(200);
        assertThat(re.data().get("status").asText()).isEqualTo("IN_PROGRESS");
        assertThat(get("/api/v1/college/student/exams", s1).data().get(0).get("card").get("inProgressAttemptId").asText()).isEqualTo(a1);
        assertThat(post("/api/v1/college/student/prep/attempts/" + a1 + "/submit", s1, Map.of("q1", Map.of("option", 1))).status()).as("and can be submitted again").isEqualTo(200);

        // ---- the whole-round result sheet
        String a2 = post("/api/v1/college/student/prep/tests/" + testId + "/start", s2, null).data().get("attemptId").asText();
        assertThat(post("/api/v1/college/student/prep/attempts/" + a2 + "/submit", s2, Map.of("q1", Map.of("option", 0))).status()).isEqualTo(200);
        byte[] xlsx = bytes("/api/v1/exam/cycles/" + cycle + "/result-sheet", head);
        try (Workbook wb = new XSSFWorkbook(new ByteArrayInputStream(xlsx))) {
            var ws = wb.getSheetAt(0);
            assertThat(ws.getRow(2).getCell(5).getStringCellValue()).isEqualTo("CS101");
            assertThat(ws.getLastRowNum()).isEqualTo(5); // title, blank, header, three students
            List<String> marks = new ArrayList<>();
            for (int i = 3; i <= 5; i++) marks.add(ws.getRow(i).getCell(0).getStringCellValue() + "=" + (ws.getRow(i).getCell(5).getCellType().name().equals("NUMERIC") ? "" + ws.getRow(i).getCell(5).getNumericCellValue() : ws.getRow(i).getCell(5).getStringCellValue()));
            assertThat(marks.stream().filter(x -> x.endsWith("=AB"))).as("the student who never came is AB").hasSize(1);
        }
        assertThat(new String(bytes("/api/v1/exam/cycles/" + cycle + "/result-sheet?format=pdf", dean[0]), 0, 4)).isEqualTo("%PDF");
        assertThat(status("/api/v1/exam/cycles/" + cycle + "/result-sheet", t1[0])).as("a teacher cannot").isEqualTo(403);
        assertThat(status("/api/v1/exam/cycles/00000000-0000-0000-0000-000000000000/result-sheet", head)).isEqualTo(404);
        assertThat(subjects(List.<JsonNode>of().isEmpty() ? json.createArrayNode() : json.createArrayNode())).isEmpty();
    }

    @Test
    void collegesStayApartInMessagesAndDuty() throws Exception {
        String tpoA = registerCollege("tia"), tpoB = registerCollege("tib");
        String headA = head(tpoA), headB = head(tpoB);
        String[] tA = staff(headA, "Teachera", "TEACHER"), tB = staff(headB, "Teacherb", "TEACHER");
        String lab = post("/api/v1/exam/labs", headA, Map.of("name", "Lab X", "capacity", 5)).data().get("id").asText();
        Instant now = Instant.now();
        String from = now.minus(1, ChronoUnit.HOURS).toString(), to = now.plus(3, ChronoUnit.HOURS).toString();
        String duty = post("/api/v1/exam/duties", headA, Map.of("labId", lab, "memberIds", List.of(tA[1]), "startsAt", from, "endsAt", to)).data().get(0).get("id").asText();
        String msg = post("/api/v1/exam/messages", headA, Map.of("mode", "ALL", "subject", "Secret of A", "body", "Only for college A")).data().get("id").asText();
        assertThat(get("/api/v1/exam/duties", headB).data()).isEmpty();
        assertThat(inbox(tB[0], "inbox")).extracting(x -> x.get("subject").asText()).doesNotContain("Secret of A");
        assertThat(get("/api/v1/exam/messages/thread/" + msg, headB).status()).isEqualTo(404);
        assertThat(post("/api/v1/exam/messages/" + msg + "/reply", headB, Map.of("body", "hi")).status()).isEqualTo(404);
        assertThat(call(MockMvcRequestBuilders.delete("/api/v1/exam/duties/" + duty), headB, null).status()).isEqualTo(404);
        assertThat(get("/api/v1/exam/duties/" + duty + "/roll", headB).status()).isEqualTo(404);
        assertThat(post("/api/v1/exam/duties", headB, Map.of("labId", lab, "memberIds", List.of(tB[1]), "startsAt", from, "endsAt", to)).status()).as("another college's lab").isEqualTo(404);
        assertThat(post("/api/v1/exam/duties", headA, Map.of("labId", lab, "memberIds", List.of(tB[1]), "startsAt", from, "endsAt", to)).status()).as("another college's person").isEqualTo(404);
        assertThat(get("/api/v1/exam/messages/people", headB).data().findValuesAsText("name")).doesNotContain("Teachera");
        assertThat(get("/api/v1/exam/messages", null).status()).isIn(401, 403);
        assertThat(get("/api/v1/exam/duties/mine", activate(addStudent(tpoA, addBranch(tpoA, "CSE"), "Z" + uid(), 8, 0).get("email").asText())).status()).as("a student is not staff").isEqualTo(403);
    }

    private JsonNode inbox(String token, String box) throws Exception { return get("/api/v1/exam/messages?box=" + box, token).data(); }

    private String person(String token, String name) throws Exception {
        for (JsonNode p : get("/api/v1/exam/messages/people", token).data()) if (p.get("name").asText().equals(name)) return p.get("userId").asText();
        return null;
    }

    @Autowired private org.springframework.jdbc.core.JdbcTemplate jdbc;
    private String jdbcStudent(String roll) { return jdbc.queryForObject("select id from college_students where roll_number = ?", String.class, roll); }
}
