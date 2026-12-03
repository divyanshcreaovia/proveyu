package com.proveyu.exam;

import com.fasterxml.jackson.databind.JsonNode;
import com.proveyu.auth.domain.Role;
import com.proveyu.auth.domain.User;
import com.proveyu.auth.infrastructure.UserRepository;
import com.proveyu.support.IntegrationTestBase;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** Campus Examination portal, part 1: who can sign in, what each role may do, the setup (sections, subjects, students) and that colleges stay apart. */
class ExamPortalIT extends IntegrationTestBase {

    @Autowired private UserRepository users;
    @Autowired private PasswordEncoder encoder;
    @Autowired private JdbcTemplate jdbc;

    private String adminToken() throws Exception {
        String email = "admin" + uid() + "@proveyu.test";
        users.save(User.builder().email(email).fullName("Platform admin").passwordHash(encoder.encode("Admin@1234")).role(Role.ADMIN).active(true).emailVerifiedAt(Instant.now()).build());
        return login(email, "Admin@1234");
    }

    private String collegeId(String tpo) throws Exception { return get("/api/v1/college/settings/profile", tpo).data().get("collegeId").asText(); }

    private String createHead(String admin, String collegeId, String email) throws Exception {
        Resp r = post("/api/v1/admin/exam-users", admin, Map.of("collegeId", collegeId, "fullName", "Head " + email, "email", email, "designation", "Controller of Examinations", "password", "Exam1234"));
        assertThat(r.status()).as(r.body().toString()).isEqualTo(201);
        return login(email, "Exam1234");
    }

    private JsonNode addStaff(String headToken, String name, String role, List<String> departments) throws Exception {
        String email = name.toLowerCase().replace(' ', '.') + uid() + "@college.test";
        Resp r = post("/api/v1/exam/staff", headToken, Map.of("fullName", name, "email", email, "role", role, "designation", role, "departmentIds", departments));
        assertThat(r.status()).as(r.body().toString()).isEqualTo(201);
        return json.createObjectNode().put("email", email).put("password", r.data().get("temporaryPassword").asText()).put("memberId", r.data().get("staff").get("memberId").asText());
    }

    @Test
    void platformAdminTurnsTheExamPortalOnAndTheHeadBuildsTheTeam() throws Exception {
        String tpo = registerCollege("ex");
        String cse = addBranch(tpo, "CSE"), it = addBranch(tpo, "IT");
        String admin = adminToken();
        String headEmail = "head" + uid() + "@college.test";
        String head = createHead(admin, collegeId(tpo), headEmail);

        // the head sees who they are and what they may do
        JsonNode me = get("/api/v1/exam/me", head).data();
        assertThat(me.get("role").asText()).isEqualTo("EXAM_HEAD");
        assertThat(me.get("permissions").get("manageStaff").asBoolean()).isTrue();
        assertThat(me.get("departments")).hasSize(2);

        // the sign-in role is its own portal: the placement cell and the exam portal do not open each other's doors
        assertThat(get("/api/v1/exam/me", tpo).status()).isEqualTo(403);
        assertThat(get("/api/v1/college/students", head).status()).isEqualTo(403);
        assertThat(get("/api/v1/admin/exam-users", head).status()).isEqualTo(403);
        assertThat(post("/api/v1/admin/exam-users", tpo, Map.of("collegeId", collegeId(tpo), "fullName", "X", "email", "x" + uid() + "@c.test", "password", "Exam1234")).status()).isEqualTo(403);

        // the head adds the team; the temporary password works; a HOD needs a department
        JsonNode coordinator = addStaff(head, "Asha Coordinator", "EXAM_COORDINATOR", List.of());
        JsonNode teacher = addStaff(head, "Tara Teacher", "TEACHER", List.of(cse));
        JsonNode dean = addStaff(head, "Dean Dev", "DEAN", List.of());
        Resp noDept = post("/api/v1/exam/staff", head, Map.of("fullName", "No Dept", "email", "nd" + uid() + "@c.test", "role", "HOD"));
        assertThat(noDept.status()).isEqualTo(400);
        assertThat(noDept.body().path("errorCode").asText()).isEqualTo("DEPARTMENT_REQUIRED");
        JsonNode hod = addStaff(head, "Harsh HOD", "HOD", List.of(it));
        String coordTok = login(coordinator.get("email").asText(), coordinator.get("password").asText());
        String teacherTok = login(teacher.get("email").asText(), teacher.get("password").asText());
        String hodTok = login(hod.get("email").asText(), hod.get("password").asText());
        String deanTok = login(dean.get("email").asText(), dean.get("password").asText());
        assertThat(post("/api/v1/exam/staff", head, Map.of("fullName", "Dup", "email", headEmail, "role", "TEACHER")).status()).isEqualTo(409);

        // roles: only the head manages staff; coordinator and head do setup; teacher/HOD/dean do not
        assertThat(get("/api/v1/exam/staff", head).data()).hasSize(5);
        assertThat(get("/api/v1/exam/staff", deanTok).status()).isEqualTo(200);
        assertThat(get("/api/v1/exam/staff", teacherTok).status()).isEqualTo(403);
        assertThat(post("/api/v1/exam/staff", coordTok, Map.of("fullName", "Nope", "email", "n" + uid() + "@c.test", "role", "TEACHER")).status()).isEqualTo(403);
        Map<String, Object> sec = Map.of("branchId", cse, "batchYear", 2027, "names", List.of("A", "B"));
        assertThat(post("/api/v1/exam/sections", teacherTok, sec).status()).isEqualTo(403);
        assertThat(post("/api/v1/exam/sections", deanTok, sec).status()).isEqualTo(403);
        assertThat(post("/api/v1/exam/sections", hodTok, Map.of("branchId", it, "batchYear", 2027, "names", List.of("A"))).status()).isEqualTo(403);

        // a HOD and a teacher only see their own department
        assertThat(get("/api/v1/exam/me", hodTok).data().get("departments")).hasSize(1);
        assertThat(get("/api/v1/exam/departments", teacherTok).data()).hasSize(1);
        assertThat(get("/api/v1/exam/me", deanTok).data().get("departments")).hasSize(2);
    }

    @Test
    void sectionsSubjectsAndStudentMapping() throws Exception {
        String tpo = registerCollege("exs");
        String cse = addBranch(tpo, "CSE"), it = addBranch(tpo, "IT");
        String r1 = "S1" + uid(), r2 = "S2" + uid(), rIt = "S3" + uid();
        addStudent(tpo, cse, r1, 8.0, 0);
        addStudent(tpo, cse, r2, 8.0, 0);
        addStudent(tpo, it, rIt, 8.0, 0);
        String head = createHead(adminToken(), collegeId(tpo), "head" + uid() + "@college.test");
        String coordinator;
        JsonNode c = addStaff(head, "Cora Coordinator", "EXAM_COORDINATOR", List.of());
        coordinator = login(c.get("email").asText(), c.get("password").asText());

        // "A, B, C" in one go; running it again is harmless
        Resp made = post("/api/v1/exam/sections", coordinator, Map.of("branchId", cse, "batchYear", 2027, "names", List.of("A", " B ", "C", "A")));
        assertThat(made.status()).isEqualTo(201);
        assertThat(made.data()).hasSize(3);
        assertThat(post("/api/v1/exam/sections", coordinator, Map.of("branchId", cse, "batchYear", 2027, "names", List.of("A", "D"))).data()).hasSize(4);
        String sectionA = made.data().get(0).get("id").asText();

        // map students by roll number; the IT student cannot go into a CSE section; unknown rolls are reported
        Resp assigned = post("/api/v1/exam/students/assign", coordinator, Map.of("rolls", List.of(r1, r2, rIt, "NOSUCH"), "sectionId", sectionA, "semester", 7));
        assertThat(assigned.status()).isEqualTo(200);
        assertThat(assigned.data().get("updated").asInt()).isEqualTo(2);
        assertThat(assigned.data().get("skipped").toString()).contains(rIt).contains("NOSUCH");
        JsonNode list = get("/api/v1/exam/students?sectionId=" + sectionA, coordinator).data();
        assertThat(list.get("total").asInt()).isEqualTo(2);
        assertThat(list.get("content").get(0).get("semester").asInt()).isEqualTo(7);
        assertThat(get("/api/v1/exam/students?unassigned=true", coordinator).data().get("total").asInt()).isEqualTo(1);
        assertThat(get("/api/v1/exam/students?q=" + r1, coordinator).data().get("content")).hasSize(1);
        assertThat(get("/api/v1/exam/me", coordinator).data().get("setup").get("studentsMapped").asInt()).isEqualTo(2);

        // a section that still has students cannot be deleted; an empty one can
        assertThat(call(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete("/api/v1/exam/sections/" + sectionA), coordinator, null).status()).isEqualTo(409);
        String sectionD = get("/api/v1/exam/sections?branchId=" + cse, coordinator).data().findValues("id").stream().map(JsonNode::asText)
                .filter(id -> !id.equals(sectionA) && get0("/api/v1/exam/sections?branchId=" + cse, coordinator, id).equals("D")).findFirst().orElseThrow();
        assertThat(call(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete("/api/v1/exam/sections/" + sectionD), coordinator, null).status()).isEqualTo(200);

        // subjects and teachers
        assertThat(post("/api/v1/exam/subjects", coordinator, Map.of("code", "cs301", "name", "Data Structures", "branchId", cse, "semester", 3)).status()).isEqualTo(201);
        assertThat(post("/api/v1/exam/subjects", coordinator, Map.of("code", "CS301", "name", "Duplicate")).status()).isEqualTo(409);
        JsonNode t = addStaff(head, "Tina Teacher", "TEACHER", List.of(cse));
        String subjectId = get("/api/v1/exam/subjects", coordinator).data().get(0).get("id").asText();
        assertThat(get("/api/v1/exam/subjects", coordinator).data().get(0).get("code").asText()).isEqualTo("CS301");
        assertThat(put("/api/v1/exam/subjects/" + subjectId + "/teachers", coordinator, Map.of("memberIds", List.of(t.get("memberId").asText()))).status()).isEqualTo(200);
        assertThat(get("/api/v1/exam/subjects", coordinator).data().get(0).get("teachers")).hasSize(1);
        // a coordinator is not a teacher: only teachers (and HODs) can take a subject
        String coordMember = get("/api/v1/exam/staff", head).data().findValues("memberId").stream().map(JsonNode::asText).filter(id -> !id.equals(t.get("memberId").asText())).findFirst().orElseThrow();
        Resp notTeacher = put("/api/v1/exam/subjects/" + subjectId + "/teachers", coordinator, Map.of("memberIds", List.of(coordMember)));
        assertThat(notTeacher.status()).isEqualTo(400);
        assertThat(notTeacher.body().path("errorCode").asText()).isEqualTo("BAD_TEACHER");
        assertThat(get("/api/v1/exam/subjects", coordinator).data().get(0).get("teachers")).as("the earlier teacher stays").hasSize(1);
    }

    private String get0(String url, String token, String id) {
        try { for (JsonNode n : get(url, token).data()) if (n.get("id").asText().equals(id)) return n.get("name").asText(); } catch (Exception e) { throw new IllegalStateException(e); }
        return "";
    }

    @Test
    void collegesStayApartAndTheLastHeadStays() throws Exception {
        String tpoA = registerCollege("exa"), tpoB = registerCollege("exb");
        String cseA = addBranch(tpoA, "CSE"), cseB = addBranch(tpoB, "CSE");
        String rollA = "A" + uid();
        addStudent(tpoA, cseA, rollA, 8.0, 0);
        String admin = adminToken();
        String headA = createHead(admin, collegeId(tpoA), "ha" + uid() + "@college.test");
        String headB = createHead(admin, collegeId(tpoB), "hb" + uid() + "@college.test");
        JsonNode staffA = addStaff(headA, "Anil Teacher", "TEACHER", List.of(cseA));
        String sectionA = post("/api/v1/exam/sections", headA, Map.of("branchId", cseA, "batchYear", 2027, "names", List.of("A"))).data().get(0).get("id").asText();

        // college B sees none of college A: staff, sections, students, subjects
        assertThat(get("/api/v1/exam/staff", headB).data()).hasSize(1);
        assertThat(get("/api/v1/exam/sections", headB).data()).isEmpty();
        assertThat(get("/api/v1/exam/students", headB).data().get("total").asInt()).isZero();
        assertThat(put("/api/v1/exam/staff/" + staffA.get("memberId").asText(), headB, Map.of("role", "TEACHER", "departmentIds", List.of())).status()).isEqualTo(404);
        assertThat(post("/api/v1/exam/staff/" + staffA.get("memberId").asText() + "/revoke", headB, null).status()).isEqualTo(404);
        assertThat(post("/api/v1/exam/staff/" + staffA.get("memberId").asText() + "/reset-password", headB, null).status()).isEqualTo(404);
        assertThat(put("/api/v1/exam/sections/" + sectionA, headB, Map.of("name", "Hacked")).status()).isEqualTo(404);
        assertThat(post("/api/v1/exam/students/assign", headB, Map.of("rolls", List.of(rollA), "sectionId", sectionA)).status()).isEqualTo(404);
        // college B cannot use college A's department when creating a section or a staff member
        assertThat(post("/api/v1/exam/sections", headB, Map.of("branchId", cseA, "batchYear", 2027, "names", List.of("X"))).status()).isEqualTo(404);
        assertThat(post("/api/v1/exam/staff", headB, Map.of("fullName", "T", "email", "t" + uid() + "@c.test", "role", "TEACHER", "departmentIds", List.of(cseA))).status()).isEqualTo(400);

        // the last head cannot remove or demote themselves
        String headBMember = get("/api/v1/exam/staff", headB).data().get(0).get("memberId").asText();
        Resp selfRevoke = post("/api/v1/exam/staff/" + headBMember + "/revoke", headB, null);
        assertThat(selfRevoke.status()).isEqualTo(409);
        assertThat(selfRevoke.body().path("errorCode").asText()).isEqualTo("SELF_REVOKE");
        assertThat(put("/api/v1/exam/staff/" + headBMember, headB, Map.of("role", "TEACHER", "departmentIds", List.of(cseB))).body().path("errorCode").asText()).isEqualTo("LAST_HEAD");

        // revoking staff stops their sign-in at once; restoring brings it back
        post("/api/v1/exam/staff/" + staffA.get("memberId").asText() + "/revoke", headA, null);
        assertThat(post("/api/v1/auth/login", null, Map.of("email", staffA.get("email").asText(), "password", staffA.get("password").asText())).status()).isEqualTo(403);
        post("/api/v1/exam/staff/" + staffA.get("memberId").asText() + "/restore", headA, null);
        assertThat(post("/api/v1/auth/login", null, Map.of("email", staffA.get("email").asText(), "password", staffA.get("password").asText())).status()).isEqualTo(200);

        // a reset gives a new working password and the old one stops
        Resp reset = post("/api/v1/exam/staff/" + staffA.get("memberId").asText() + "/reset-password", headA, null);
        String fresh = reset.data().get("temporaryPassword").asText();
        assertThat(post("/api/v1/auth/login", null, Map.of("email", staffA.get("email").asText(), "password", staffA.get("password").asText())).status()).isEqualTo(401);
        assertThat(post("/api/v1/auth/login", null, Map.of("email", staffA.get("email").asText(), "password", fresh)).status()).isEqualTo(200);

        // the placement cell still works for both colleges (nothing of the existing portal changed)
        assertThat(get("/api/v1/college/students", tpoA).data().path("total").asInt(1)).isGreaterThanOrEqualTo(0);
        assertThat(get("/api/v1/college/students", tpoA).status()).isEqualTo(200);
        // what the exam portal did is in the college's audit log
        assertThat(jdbc.queryForObject("select count(*) from college_audit_logs where college_id = ? and action like 'EXAM_%'", Long.class, collegeId(tpoA))).isGreaterThan(0);
    }
}
