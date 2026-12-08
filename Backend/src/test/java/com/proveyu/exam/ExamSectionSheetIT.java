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
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** One sheet sets the section and semester of many students: checked first, only right rows are saved, who may do it. */
class ExamSectionSheetIT extends IntegrationTestBase {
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

    private void student(String tpo, String branch, String roll, int batch) throws Exception {
        Map<String, Object> b = new HashMap<>(Map.of("rollNumber", roll, "firstName", "Stu" + roll, "email", roll.toLowerCase() + "@stu.in", "branchId", branch, "batchYear", batch, "cgpa", 8.0, "activeBacklogs", 0));
        assertThat(post("/api/v1/college/students", tpo, b).status()).isEqualTo(201);
    }

    private JsonNode send(String token, String csv, boolean dry) throws Exception {
        var res = mvc.perform(MockMvcRequestBuilders.multipart("/api/v1/exam/students/sections-import").file(new MockMultipartFile("file", "s.csv", "text/csv", csv.getBytes()))
                .param("dryRun", String.valueOf(dry)).header("Authorization", "Bearer " + token)).andReturn().getResponse();
        assertThat(res.getStatus()).as(res.getContentAsString()).isEqualTo(200);
        return json.readTree(res.getContentAsString()).get("data");
    }

    private JsonNode row(String token, String roll) throws Exception {
        return get("/api/v1/exam/students?q=" + roll, token).data().get("content").get(0);
    }

    @Test
    void sheetSetsSectionsAndSemestersAndListsTheBadRows() throws Exception {
        String tpo = registerCollege("sh");
        String cse = addBranch(tpo, "CSE"), it = addBranch(tpo, "IT");
        String a = "SA" + uid(), b = "SB" + uid(), c = "SC" + uid(), d = "SD" + uid();
        student(tpo, cse, a, 2027); student(tpo, cse, b, 2027); student(tpo, cse, c, 2027); student(tpo, it, d, 2027);
        String head = head(tpo);
        assertThat(post("/api/v1/exam/sections", head, Map.of("branchId", cse, "batchYear", 2027, "names", List.of("A", "B"))).status()).isIn(200, 201);
        assertThat(post("/api/v1/exam/sections", head, Map.of("branchId", it, "batchYear", 2027, "names", List.of("A"))).status()).isIn(200, 201);

        String csv = "Roll No,Section,Sem\n" + a + ",a,5\n" + b + ",B,5\n" + c + ",Z,5\n" + "NOSUCH1,A,5\n" + a + ",B,5\n" + d + ",B,5\n";
        JsonNode dry = send(head, csv, true);
        assertThat(dry.get("dryRun").asBoolean()).isTrue();
        assertThat(dry.get("totalRows").asInt()).isEqualTo(6);
        assertThat(dry.get("validRows").asInt()).isEqualTo(2);
        assertThat(dry.get("errorRows").asInt()).isEqualTo(4);
        assertThat(row(head, a).get("sectionName").isNull() || !row(head, a).has("sectionName")).as("a check saves nothing").isTrue();

        JsonNode done = send(head, csv, false);
        assertThat(done.get("updated").asInt()).isEqualTo(2);
        assertThat(row(head, a).get("sectionName").asText()).isEqualTo("A");
        assertThat(row(head, a).get("semester").asInt()).isEqualTo(5);
        assertThat(row(head, b).get("sectionName").asText()).isEqualTo("B");
        assertThat(row(head, c).has("sectionName") && !row(head, c).get("sectionName").isNull()).as("a section that does not exist is not made up").isFalse();

        // semester only, section left as it is
        send(head, "roll_number,semester\n" + a + ",6\n", false);
        assertThat(row(head, a).get("sectionName").asText()).isEqualTo("A");
        assertThat(row(head, a).get("semester").asInt()).isEqualTo(6);
        // a sheet without the right columns is refused
        var bad = mvc.perform(MockMvcRequestBuilders.multipart("/api/v1/exam/students/sections-import").file(new MockMultipartFile("file", "s.csv", "text/csv", "name,email\nx,y\n".getBytes()))
                .header("Authorization", "Bearer " + head)).andReturn().getResponse();
        assertThat(bad.getStatus()).isEqualTo(400);
        // the template downloads
        var tpl = mvc.perform(MockMvcRequestBuilders.get("/api/v1/exam/students/sections-template").header("Authorization", "Bearer " + head)).andReturn().getResponse();
        assertThat(tpl.getStatus()).isEqualTo(200);
        assertThat(tpl.getContentAsString()).startsWith("roll_number,section,semester");
    }
}
