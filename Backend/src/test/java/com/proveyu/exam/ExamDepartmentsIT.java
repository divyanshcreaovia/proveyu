package com.proveyu.exam;

import com.fasterxml.jackson.databind.JsonNode;
import com.proveyu.auth.domain.Role;
import com.proveyu.auth.domain.User;
import com.proveyu.auth.infrastructure.UserRepository;
import com.proveyu.support.IntegrationTestBase;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Departments from the examination portal: the same list as the placement cell's branches, so a change in one portal shows in the other. Only the
 * head and coordinator change it; a department still used by anything (students, exam sections, ...) is not deleted, in either portal.
 */
class ExamDepartmentsIT extends IntegrationTestBase {
    @Autowired private UserRepository users;
    @Autowired private PasswordEncoder encoder;

    private String head(String tpo) throws Exception {
        String admin = "admin" + uid() + "@proveyu.test";
        users.save(User.builder().email(admin).fullName("Admin").passwordHash(encoder.encode("Admin@1234")).role(Role.ADMIN).active(true).emailVerifiedAt(Instant.now()).build());
        String email = "head" + uid() + "@college.test";
        String cid = get("/api/v1/college/settings/profile", tpo).data().get("collegeId").asText();
        assertThat(post("/api/v1/admin/exam-users", login(admin, "Admin@1234"), Map.of("collegeId", cid, "fullName", "Head", "email", email, "password", "Exam1234")).status()).isEqualTo(201);
        return login(email, "Exam1234");
    }

    private String staff(String head, String name, String role, List<String> depts) throws Exception {
        String email = name.toLowerCase() + uid() + "@college.test";
        Resp r = post("/api/v1/exam/staff", head, Map.of("fullName", name, "email", email, "role", role, "departmentIds", depts));
        return login(email, r.data().get("temporaryPassword").asText());
    }

    private Resp del(String url, String token) throws Exception { return call(MockMvcRequestBuilders.delete(url), token, null); }

    private List<String> codes(JsonNode list) {
        List<String> out = new ArrayList<>();
        list.forEach(d -> out.add(d.get("code").asText() + ":" + d.get("name").asText()));
        return out;
    }

    @Test
    void departmentsAreOneListForBothPortals() throws Exception {
        String tpo = registerCollege("dp");
        String cse = addBranch(tpo, "CSE");
        addStudent(tpo, cse, "D" + uid(), 8, 0);
        String head = head(tpo);
        String coordinator = staff(head, "Coord", "EXAM_COORDINATOR", List.of());
        String dean = staff(head, "Dean", "DEAN", List.of()), hod = staff(head, "Hod", "HOD", List.of(cse)), teacher = staff(head, "Teach", "TEACHER", List.of(cse));

        // the head adds a department: it is the placement cell's branch too
        Resp added = post("/api/v1/exam/departments", head, Map.of("code", "aids", "name", "AI & Data Science"));
        assertThat(added.status()).as(added.body().toString()).isEqualTo(201);
        String aids = added.data().get("id").asText();
        assertThat(added.data().get("code").asText()).as("codes are upper case, as in the placement portal").isEqualTo("AIDS");
        assertThat(codes(get("/api/v1/college/settings/branches", tpo).data())).contains("AIDS:AI & Data Science");
        assertThat(get("/api/v1/college/settings/branches", tpo).data().findValuesAsText("code")).containsExactlyInAnyOrder("AIDS", "CSE");
        assertThat(codes(get("/api/v1/exam/departments", head).data())).contains("AIDS:AI & Data Science");

        // the other way: the placement cell adds a branch, the examination portal has it at once
        addBranch(tpo, "ECE");
        assertThat(get("/api/v1/exam/departments/manage", head).data().findValuesAsText("code")).contains("AIDS", "CSE", "ECE");

        // refused: same code in any case (also one the placement cell made), a code with spaces, and every role that only reads
        assertThat(post("/api/v1/exam/departments", head, Map.of("code", "Aids", "name", "Again")).body().path("errorCode").asText()).isEqualTo("DUPLICATE_BRANCH");
        assertThat(post("/api/v1/exam/departments", head, Map.of("code", "cse", "name", "Again")).body().path("errorCode").asText()).isEqualTo("DUPLICATE_BRANCH");
        assertThat(post("/api/v1/exam/departments", head, Map.of("code", "A B", "name", "Space")).status()).isEqualTo(400);
        assertThat(post("/api/v1/exam/departments", head, Map.of("code", "", "name", "")).status()).isEqualTo(400);
        for (String t : List.of(dean, hod, teacher)) {
            assertThat(post("/api/v1/exam/departments", t, Map.of("code", "X" + uid().substring(0, 3), "name", "No")).status()).isEqualTo(403);
            assertThat(put("/api/v1/exam/departments/" + aids, t, Map.of("code", "AIDS", "name", "No")).status()).isEqualTo(403);
            assertThat(del("/api/v1/exam/departments/" + aids, t).status()).isEqualTo(403);
        }
        assertThat(post("/api/v1/exam/departments", coordinator, Map.of("code", "civ", "name", "Civil")).status()).as("the coordinator may add").isEqualTo(201);

        // rename from the examination portal: the placement portal shows the new name
        Resp renamed = put("/api/v1/exam/departments/" + aids, head, Map.of("code", "AIML", "name", "AI & Machine Learning"));
        assertThat(renamed.status()).isEqualTo(200);
        assertThat(codes(get("/api/v1/college/settings/branches", tpo).data())).contains("AIML:AI & Machine Learning").doesNotContain("AIDS:AI & Data Science");
        assertThat(put("/api/v1/exam/departments/" + aids, head, Map.of("code", "CSE", "name", "Clash")).body().path("errorCode").asText()).isEqualTo("DUPLICATE_BRANCH");

        // a department in use is not deleted, from either portal, and the message says why (before, the placement portal failed with a database error here)
        assertThat(post("/api/v1/exam/sections", head, Map.of("branchId", aids, "batchYear", 2027, "names", List.of("A"))).status()).isIn(200, 201);
        Resp inUse = del("/api/v1/exam/departments/" + aids, head);
        assertThat(inUse.body().path("errorCode").asText()).isEqualTo("BRANCH_IN_USE");
        assertThat(inUse.body().path("message").asText()).contains("1 exam section");
        Resp tpoInUse = del("/api/v1/college/settings/branches/" + aids, tpo);
        assertThat(tpoInUse.status()).as("placement portal: a clear refusal, not a server error").isEqualTo(409);
        assertThat(tpoInUse.body().path("message").asText()).contains("exam section");
        JsonNode row = null;
        for (JsonNode d : get("/api/v1/exam/departments/manage", head).data()) if (d.get("id").asText().equals(aids)) row = d;
        assertThat(row.get("sections").asInt()).isEqualTo(1);
        assertThat(row.get("usedBy").toString()).contains("1 exam section");
        Resp withStudents = del("/api/v1/exam/departments/" + cse, head);
        assertThat(withStudents.body().path("errorCode").asText()).isEqualTo("BRANCH_IN_USE");
        assertThat(withStudents.body().path("message").asText()).contains("1 student");

        // once nothing uses it, it can go; it is gone from both portals
        String section = get("/api/v1/exam/sections?branchId=" + aids, head).data().get(0).get("id").asText();
        assertThat(del("/api/v1/exam/sections/" + section, head).status()).isIn(200, 204);
        assertThat(del("/api/v1/exam/departments/" + aids, head).status()).isEqualTo(200);
        assertThat(get("/api/v1/college/settings/branches", tpo).data().findValuesAsText("code")).doesNotContain("AIML");
        assertThat(get("/api/v1/exam/departments", head).data().findValuesAsText("code")).doesNotContain("AIML");

        // an HOD sees only their own; another college cannot touch these
        assertThat(get("/api/v1/exam/departments/manage", hod).data().findValuesAsText("code")).containsExactly("CSE");
        assertThat(get("/api/v1/exam/departments/manage", teacher).status()).as("a teacher has no Departments page, so no placement counts either").isEqualTo(403);
        assertThat(get("/api/v1/exam/departments", teacher).status()).as("the plain list (dropdowns) stays open to a teacher").isEqualTo(200);
        String otherHead = head(registerCollege("dq"));
        assertThat(put("/api/v1/exam/departments/" + cse, otherHead, Map.of("code", "CSE", "name", "Taken")).status()).isEqualTo(404);
        assertThat(del("/api/v1/exam/departments/" + cse, otherHead).status()).isEqualTo(404);
    }
}
