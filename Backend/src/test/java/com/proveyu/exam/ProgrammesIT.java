package com.proveyu.exam;

import com.fasterxml.jackson.databind.JsonNode;
import com.proveyu.auth.domain.Role;
import com.proveyu.auth.domain.User;
import com.proveyu.auth.infrastructure.UserRepository;
import com.proveyu.exam.application.AcademicYear;
import com.proveyu.support.IntegrationTestBase;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

import java.time.Instant;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** The college's programme list: who keeps it, the rules on names and use, tenant isolation, and that it decides the year of study in the exam portal. */
class ProgrammesIT extends IntegrationTestBase {
    @Autowired private UserRepository users;
    @Autowired private PasswordEncoder encoder;

    private Resp del(String url, String token) throws Exception { return call(MockMvcRequestBuilders.delete(url), token, null); }

    private String head(String tpo) throws Exception {
        String admin = "admin" + uid() + "@proveyu.test";
        users.save(User.builder().email(admin).fullName("Admin").passwordHash(encoder.encode("Admin@1234")).role(Role.ADMIN).active(true).emailVerifiedAt(Instant.now()).build());
        String email = "head" + uid() + "@college.test";
        String cid = get("/api/v1/college/settings/profile", tpo).data().get("collegeId").asText();
        assertThat(post("/api/v1/admin/exam-users", login(admin, "Admin@1234"), Map.of("collegeId", cid, "fullName", "Head", "email", email, "password", "Exam1234")).status()).isEqualTo(201);
        return login(email, "Exam1234");
    }

    private void student(String tpo, String branch, String roll, int batch, String degree) throws Exception {
        Map<String, Object> b = new HashMap<>(Map.of("rollNumber", roll, "firstName", "Stu" + roll, "email", roll.toLowerCase() + "@stu.in", "branchId", branch, "batchYear", batch, "cgpa", 8.0, "activeBacklogs", 0));
        if (degree != null) b.put("degree", degree);
        assertThat(post("/api/v1/college/students", tpo, b).status()).isEqualTo(201);
    }

    private String join(String tpo, String role) throws Exception {
        Resp invite = post("/api/v1/college/team/invites", tpo, Map.of("email", role.toLowerCase() + uid() + "@staff.edu.in", "fullName", role, "role", role));
        String email = invite.data().get("email").asText();
        post("/api/v1/college/auth/accept-invite", null, Map.of("token", invite.data().get("devInviteToken").asText(), "password", "Staff1234"));
        return login(email, "Staff1234");
    }

    @Test
    void listRulesPermissionsAndIsolation() throws Exception {
        String tpo = registerCollege("pg"), other = registerCollege("pg2");
        String viewer = join(tpo, "COLLEGE_VIEWER"), coordinator = join(tpo, "COLLEGE_COORDINATOR");
        String base = "/api/v1/college/settings/programmes";

        Resp add = post(base, tpo, Map.of("name", "  B.Tech ", "courseYears", 4));
        assertThat(add.status()).isEqualTo(200);
        assertThat(add.data().get("name").asText()).isEqualTo("B.Tech");
        String id = add.data().get("id").asText();
        assertThat(post(base, tpo, Map.of("name", "b tech", "courseYears", 4)).status()).as("same programme written another way").isEqualTo(409);
        assertThat(post(base, tpo, Map.of("name", "", "courseYears", 4)).status()).isEqualTo(400);
        assertThat(post(base, tpo, Map.of("name", "X", "courseYears", 0)).status()).isEqualTo(400);
        assertThat(post(base, tpo, Map.of("name", "X", "courseYears", 9)).status()).isEqualTo(400);

        // anyone on the team reads, only the TPO changes
        assertThat(get(base, viewer).status()).isEqualTo(200);
        assertThat(get(base, coordinator).data()).hasSize(1);
        assertThat(post(base, viewer, Map.of("name", "MBA", "courseYears", 2)).status()).isEqualTo(403);
        assertThat(post(base, coordinator, Map.of("name", "MBA", "courseYears", 2)).status()).isEqualTo(403);
        assertThat(put(base + "/" + id, coordinator, Map.of("name", "B.Tech", "courseYears", 3)).status()).isEqualTo(403);
        assertThat(del(base + "/" + id, viewer).status()).isEqualTo(403);

        // another college sees none of it and cannot touch it
        assertThat(get(base, other).data()).isEmpty();
        assertThat(put(base + "/" + id, other, Map.of("name", "B.Tech", "courseYears", 3)).status()).isEqualTo(404);
        assertThat(del(base + "/" + id, other).status()).isEqualTo(404);
        assertThat(post(base, other, Map.of("name", "B.Tech", "courseYears", 3)).status()).as("the other college may use the same name").isEqualTo(200);

        // a programme with students can change length, not name or disappear
        String cse = addBranch(tpo, "CSE");
        student(tpo, cse, "P" + uid(), 2030, "B.Tech");
        assertThat(get(base, tpo).data().get(0).get("students").asInt()).isEqualTo(1);
        assertThat(put(base + "/" + id, tpo, Map.of("name", "Bachelor", "courseYears", 4)).status()).isEqualTo(409);
        assertThat(put(base + "/" + id, tpo, Map.of("name", "B.Tech", "courseYears", 3)).status()).isEqualTo(200);
        assertThat(del(base + "/" + id, tpo).status()).isEqualTo(409);
        Resp mba = post(base, tpo, Map.of("name", "MBA", "courseYears", 2));
        assertThat(del(base + "/" + mba.data().get("id").asText(), tpo).status()).isEqualTo(200);
    }

    @Test
    void unlistedDegreesAreSuggestedAndAdopted() throws Exception {
        String tpo = registerCollege("pu");
        String cse = addBranch(tpo, "CSE");
        student(tpo, cse, "A" + uid(), 2030, "MBA");
        student(tpo, cse, "B" + uid(), 2030, "mba");
        student(tpo, cse, "C" + uid(), 2030, "B.Arch");
        student(tpo, cse, "D" + uid(), 2030, null);
        String base = "/api/v1/college/settings/programmes";
        JsonNode un = get(base + "/unlisted", tpo).data();
        assertThat(un).hasSize(2);
        assertThat(un.get(0).get("students").asInt()).isEqualTo(2);
        assertThat(un.get(0).get("suggestedYears").asInt()).isEqualTo(2);
        assertThat(un.get(1).get("suggestedYears").asInt()).isEqualTo(5);
        assertThat(post(base + "/adopt", tpo, Map.of("degrees", java.util.List.of("B.Arch"))).data()).hasSize(1);
        assertThat(get(base + "/unlisted", tpo).data()).hasSize(1);
        assertThat(post(base + "/adopt", tpo, Map.of("degrees", java.util.List.of("MBA", "Not a written degree"))).data()).hasSize(1);
        assertThat(get(base + "/unlisted", tpo).data()).isEmpty();
        assertThat(get(base, tpo).data()).hasSize(2);
    }

    @Test
    void listDecidesYearAndStudentOverrideBeatsList() throws Exception {
        String tpo = registerCollege("py");
        String cse = addBranch(tpo, "CSE");
        int now = AcademicYear.startYear(LocalDate.now());
        // "Certificate course" has no rule in the text: it would be 4 years
        String roll = "Z" + uid(), roll2 = "Y" + uid();
        student(tpo, cse, roll, now + 1, "Certificate course");
        student(tpo, cse, roll2, now + 1, "Certificate course");
        String head = head(tpo);
        JsonNode before = get("/api/v1/exam/students?size=50", head).data().get("content");
        assertThat(before.get(0).get("courseYears").asInt()).isEqualTo(4);
        assertThat(before.get(0).get("yearOfStudy").asInt()).isEqualTo(4);

        assertThat(post("/api/v1/college/settings/programmes", tpo, Map.of("name", "certificate  COURSE", "courseYears", 1)).status()).isEqualTo(200);
        JsonNode after = get("/api/v1/exam/students?size=50", head).data().get("content");
        for (JsonNode s : after) {
            assertThat(s.get("courseYears").asInt()).isEqualTo(1);
            assertThat(s.get("yearOfStudy").asInt()).isEqualTo(1);
        }
        // the filter and the chip counts follow the list
        assertThat(get("/api/v1/exam/students?year=1", head).data().get("total").asInt()).isEqualTo(2);
        assertThat(get("/api/v1/exam/students?year=4", head).data().get("total").asInt()).isEqualTo(0);
        assertThat(get("/api/v1/exam/students?year=final", head).data().get("total").asInt()).isEqualTo(2);
        assertThat(get("/api/v1/exam/students?programme=Certificate-course", head).data().get("total").asInt()).isEqualTo(2);
        assertThat(get("/api/v1/exam/students?programme=MBA", head).data().get("total").asInt()).isEqualTo(0);
        JsonNode sum = get("/api/v1/exam/students/summary", head).data();
        assertThat(sum.get("total").asInt()).isEqualTo(2);
        assertThat(sum.get("years").get(1).asInt()).isEqualTo(2);
        assertThat(sum.get("finalYear").asInt()).isEqualTo(2);
        assertThat(sum.get("programmes").get(0).get("students").asInt()).isEqualTo(2);

        // the office's own length for one student beats the list
        String id = after.get(0).get("id").asText();
        assertThat(post("/api/v1/exam/students/assign", head, Map.of("studentIds", java.util.List.of(id), "courseYears", 3)).status()).isEqualTo(200);
        assertThat(get("/api/v1/exam/students?year=1&size=5", head).data().get("total").asInt()).isEqualTo(1);
        assertThat(get("/api/v1/exam/students?year=3", head).data().get("total").asInt()).isEqualTo(1);
        // page a filtered list
        JsonNode p = get("/api/v1/exam/students?programme=certificatecourse&page=1&size=1", head).data();
        assertThat(p.get("total").asInt()).isEqualTo(2);
        assertThat(p.get("content")).hasSize(1);
    }

    @Test
    void importNamesDegreesTheListDoesNotHave() throws Exception {
        String tpo = registerCollege("pi");
        addBranch(tpo, "CSE");
        String csv = "roll_number,first_name,last_name,email,branch_code,batch_year,degree,cgpa\n"
                + "I1" + uid() + ",A,B,a" + uid() + "@x.in,CSE,2030,B.Tech,8\n"
                + "I2" + uid() + ",C,D,c" + uid() + "@x.in,CSE,2030,Diploma in Design,8\n";
        MockMultipartFile f = new MockMultipartFile("file", "s.csv", "text/csv", csv.getBytes());
        // no list yet: nothing is flagged
        JsonNode r0 = importDry(tpo, f);
        assertThat(r0.get("unknownDegrees")).isEmpty();
        assertThat(post("/api/v1/college/settings/programmes", tpo, Map.of("name", "B.Tech", "courseYears", 4)).status()).isEqualTo(200);
        JsonNode r1 = importDry(tpo, f);
        assertThat(r1.get("unknownDegrees")).hasSize(1);
        assertThat(r1.get("unknownDegrees").get(0).asText()).isEqualTo("Diploma in Design");
    }

    private JsonNode importDry(String tpo, MockMultipartFile f) throws Exception {
        var res = mvc.perform(MockMvcRequestBuilders.multipart("/api/v1/college/students/import").file(f).param("dryRun", "true").header("Authorization", "Bearer " + tpo)).andReturn().getResponse();
        assertThat(res.getStatus()).as(res.getContentAsString()).isEqualTo(200);
        return json.readTree(res.getContentAsString()).get("data");
    }

    @Test
    void closedBatchTakesNoNewStudentsButKeepsTheOnesInIt() throws Exception {
        String tpo = registerCollege("bc");
        String cse = addBranch(tpo, "CSE");
        String roll = "K" + uid();
        student(tpo, cse, roll, 2029, "B.Tech");
        Resp batch = post("/api/v1/college/settings/batches", tpo, Map.of("gradYear", 2029, "label", "Batch 2029", "active", true));
        assertThat(batch.status()).isEqualTo(200);
        String id = batch.data().get("id").asText();
        student(tpo, cse, "K2" + uid(), 2029, "B.Tech");                    // open: still takes students
        assertThat(put("/api/v1/college/settings/batches/" + id, tpo, Map.of("gradYear", 2029, "label", "Batch 2029", "active", false)).status()).isEqualTo(200);

        Map<String, Object> b = new HashMap<>(Map.of("rollNumber", "K3" + uid(), "firstName", "New", "email", "k3" + uid() + "@stu.in", "branchId", cse, "batchYear", 2029, "cgpa", 8.0, "activeBacklogs", 0));
        Resp r = post("/api/v1/college/students", tpo, b);
        assertThat(r.status()).isEqualTo(409);
        assertThat(r.body().toString()).contains("BATCH_CLOSED");
        // a student already in the closed batch can still be edited, and other batches are open
        JsonNode s0 = get("/api/v1/college/students?size=50&batchYear=2029", tpo).data().get("content").get(0);
        String sid = s0.get("id").asText();
        Map<String, Object> edit = new HashMap<>(Map.of("rollNumber", s0.get("rollNumber").asText(), "firstName", "Edited", "email", s0.get("email").asText(), "branchId", cse,
                "batchYear", s0.get("batchYear").asInt(), "cgpa", 8.0, "activeBacklogs", 0));
        assertThat(put("/api/v1/college/students/" + sid, tpo, edit).status()).isEqualTo(200);
        b.put("batchYear", 2030);
        b.put("rollNumber", "K4" + uid());
        b.put("email", "k4" + uid() + "@stu.in");
        assertThat(post("/api/v1/college/students", tpo, b).status()).isEqualTo(201);
        // import: a new student in the closed batch is a row error, the open batch is fine
        String csv = "roll_number,first_name,last_name,email,branch_code,batch_year,degree,cgpa\n"
                + "I1" + uid() + ",A,B,a" + uid() + "@x.in,CSE,2029,B.Tech,8\n"
                + "I2" + uid() + ",C,D,c" + uid() + "@x.in,CSE,2030,B.Tech,8\n";
        JsonNode imp = importDry(tpo, new MockMultipartFile("file", "s.csv", "text/csv", csv.getBytes()));
        assertThat(imp.get("errorRows").asInt()).isEqualTo(1);
        assertThat(imp.get("validRows").asInt()).isEqualTo(1);
        assertThat(imp.get("errors").get(0).get("field").asText()).isEqualTo("batch_year");
        // open it again: students can join
        assertThat(put("/api/v1/college/settings/batches/" + id, tpo, Map.of("gradYear", 2029, "label", "Batch 2029", "active", true)).status()).isEqualTo(200);
        b.put("batchYear", 2029);
        b.put("rollNumber", "K5" + uid());
        b.put("email", "k5" + uid() + "@stu.in");
        assertThat(post("/api/v1/college/students", tpo, b).status()).isEqualTo(201);
    }

    @Test
    void breakdownCountsEveryStudentByBranchBatchAndDegree() throws Exception {
        String tpo = registerCollege("bk"), other = registerCollege("bk2");
        String cse = addBranch(tpo, "CSE"), it = addBranch(tpo, "IT");
        student(tpo, cse, "A" + uid(), 2028, "B.Tech");
        student(tpo, cse, "B" + uid(), 2028, "btech");
        student(tpo, cse, "C" + uid(), 2029, "MBA");
        student(tpo, it, "D" + uid(), 2029, null);
        student(tpo, it, "E" + uid(), 2028, "B.Tech");
        JsonNode rows = get("/api/v1/college/settings/students-breakdown", tpo).data();
        long total = 0, cseTotal = 0, y2028 = 0, btech = 0;
        for (JsonNode r : rows) {
            long n = r.get("students").asLong();
            total += n;
            if (r.get("branchId").asText().equals(cse)) cseTotal += n;
            if (r.get("batchYear").asInt() == 2028) y2028 += n;
            if (r.get("programme").asText().equalsIgnoreCase("B.Tech") || r.get("programme").asText().equalsIgnoreCase("btech")) btech += n;
        }
        assertThat(total).isEqualTo(5);
        assertThat(cseTotal).isEqualTo(3);
        assertThat(y2028).isEqualTo(3);
        assertThat(btech).as("B.Tech and btech are one programme").isEqualTo(3);
        long notSet = 0;
        for (JsonNode r : rows) if (r.get("programme").asText().equals("Not set")) notSet += r.get("students").asLong();
        assertThat(notSet).isEqualTo(1);
        assertThat(get("/api/v1/college/settings/students-breakdown", other).data()).as("another college sees none of it").isEmpty();
        long distinctB = rows.findValues("programme").stream().map(x -> x.asText().toLowerCase()).filter(x -> x.equals("b.tech") || x.equals("btech")).distinct().count();
        assertThat(distinctB).isEqualTo(1);
    }
}
