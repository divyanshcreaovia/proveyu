package com.proveyu.exam;

import com.fasterxml.jackson.databind.JsonNode;
import com.proveyu.auth.domain.Role;
import com.proveyu.auth.domain.User;
import com.proveyu.auth.infrastructure.UserRepository;
import com.proveyu.exam.application.AcademicYear;
import com.proveyu.support.IntegrationTestBase;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Instant;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The year of study of every student (1st year ... final year, passed out) for every kind of course, the course length the examination office can set
 * for a student (lateral entry), and the month the academic year starts in. Who may change them, and that a change shows in the student list.
 */
class ExamCourseYearsIT extends IntegrationTestBase {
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

    private String student(String tpo, String branch, String roll, int batch, String degree) throws Exception {
        Map<String, Object> b = new HashMap<>(Map.of("rollNumber", roll, "firstName", "Stu" + roll, "email", roll.toLowerCase() + "@stu.in", "branchId", branch, "batchYear", batch,
                "cgpa", 8.0, "activeBacklogs", 0));
        if (degree != null) b.put("degree", degree);
        Resp r = post("/api/v1/college/students", tpo, b);
        assertThat(r.status()).as(r.body().toString()).isEqualTo(201);
        return roll;
    }

    private Map<String, JsonNode> byRoll(String token) throws Exception {
        Map<String, JsonNode> m = new HashMap<>();
        get("/api/v1/exam/students?size=100", token).data().get("content").forEach(s -> m.put(s.get("rollNumber").asText(), s));
        return m;
    }

    /** What the rules say for a degree and batch today, worked out the way a person would. */
    private int expected(int batch, String degree, Integer set, int month) {
        return AcademicYear.yearOfStudy(batch, AcademicYear.courseYears(degree, set), LocalDate.now(), month);
    }

    @Test
    void everyKindOfCourseShowsItsOwnYearAndTheOfficeCanSetTheLength() throws Exception {
        String tpo = registerCollege("cy");
        String cse = addBranch(tpo, "CSE");
        int now = AcademicYear.startYear(LocalDate.now());
        String tech = student(tpo, cse, "T" + uid(), now + 1, "B.Tech");                  // the batch that passes out this academic year
        String mba = student(tpo, cse, "M" + uid(), now + 1, "MBA");                      // the same batch, a 2 year course: its second year
        String mbaNew = student(tpo, cse, "N" + uid(), now + 2, "MBA");                   // first year
        String arch = student(tpo, cse, "A" + uid(), now + 1, "B.Arch");                  // 5 year: the fifth year
        String integrated = student(tpo, cse, "I" + uid(), now + 5, "Integrated M.Tech"); // 5 year: just started
        String nodeg = student(tpo, cse, "X" + uid(), now + 1, null);                      // no degree written: counts as 4 years
        String gone = student(tpo, cse, "G" + uid(), now, "B.Tech");                      // passed out
        String lateral = student(tpo, cse, "L" + uid(), now + 2, "B.Tech");               // came in to the second year
        String head = head(tpo);

        Map<String, JsonNode> list = byRoll(head);
        assertThat(list).hasSize(8);
        Object[][] want = {{tech, now + 1, "B.Tech"}, {mba, now + 1, "MBA"}, {mbaNew, now + 2, "MBA"}, {arch, now + 1, "B.Arch"}, {integrated, now + 5, "Integrated M.Tech"},
                {nodeg, now + 1, null}, {gone, now, "B.Tech"}, {lateral, now + 2, "B.Tech"}};
        for (Object[] w : want) {
            JsonNode s = list.get((String) w[0]);
            int y = expected((int) w[1], (String) w[2], null, 6);
            assertThat(s.get("yearOfStudy").asInt()).as((String) w[2] + " batch " + w[1]).isEqualTo(y);
            assertThat(s.get("courseYears").asInt()).isEqualTo(AcademicYear.courseYears((String) w[2]));
            assertThat(s.get("courseYearsSet").asBoolean()).isFalse();
            assertThat(s.get("finalYear").asBoolean()).isEqualTo(y != 0 && y == AcademicYear.courseYears((String) w[2]));
        }
        assertThat(list.get(mba).get("finalYear").asBoolean()).as("the last year of a 2 year course").isTrue();
        assertThat(list.get(arch).get("yearOfStudy").asInt()).isEqualTo(5);
        assertThat(list.get(arch).get("finalYear").asBoolean()).isTrue();
        assertThat(list.get(tech).get("yearOfStudy").asInt()).isEqualTo(4);
        assertThat(list.get(mbaNew).get("yearOfStudy").asInt()).isEqualTo(1);
        assertThat(list.get(integrated).get("yearOfStudy").asInt()).isEqualTo(1);
        assertThat(list.get(gone).get("yearOfStudy").asInt()).isZero();

        // lateral entry: the office says 3 years are left; the second year of a 3 year stay
        Resp set = post("/api/v1/exam/students/assign", head, Map.of("rolls", List.of(lateral), "courseYears", 3));
        assertThat(set.status()).as(set.body().toString()).isEqualTo(200);
        assertThat(set.data().get("updated").asInt()).isEqualTo(1);
        JsonNode l = byRoll(head).get(lateral);
        assertThat(l.get("courseYearsSet").asBoolean()).isTrue();
        assertThat(l.get("courseYears").asInt()).isEqualTo(3);
        assertThat(l.get("yearOfStudy").asInt()).isEqualTo(expected(now + 2, "B.Tech", 3, 6));
        assertThat(l.get("yearOfStudy").asInt()).isEqualTo(2);
        // setting it does not touch the section or semester, and the other students are untouched
        assertThat(byRoll(head).get(tech).get("courseYearsSet").asBoolean()).isFalse();
        // clearing it goes back to the degree text
        assertThat(post("/api/v1/exam/students/assign", head, Map.of("rolls", List.of(lateral), "clearCourseYears", true)).status()).isEqualTo(200);
        assertThat(byRoll(head).get(lateral).get("courseYearsSet").asBoolean()).isFalse();
        assertThat(byRoll(head).get(lateral).get("yearOfStudy").asInt()).isEqualTo(expected(now + 2, "B.Tech", null, 6));
        // nothing chosen is refused; a nonsense length is refused
        assertThat(post("/api/v1/exam/students/assign", head, Map.of("rolls", List.of(lateral))).body().path("errorCode").asText()).isEqualTo("NOTHING_TO_SET");
        assertThat(post("/api/v1/exam/students/assign", head, Map.of("rolls", List.of(lateral), "courseYears", 0)).status()).isEqualTo(400);
        assertThat(post("/api/v1/exam/students/assign", head, Map.of("rolls", List.of(lateral), "courseYears", 9)).status()).isEqualTo(400);

        // who may set it: head and coordinator; dean, HOD and teacher read only
        String coordinator = staff(head, "Coord", "EXAM_COORDINATOR", List.of());
        assertThat(post("/api/v1/exam/students/assign", coordinator, Map.of("rolls", List.of(lateral), "courseYears", 3)).status()).isEqualTo(200);
        post("/api/v1/exam/students/assign", head, Map.of("rolls", List.of(lateral), "clearCourseYears", true));
        for (String who : List.of(staff(head, "Dean", "DEAN", List.of()), staff(head, "Hod", "HOD", List.of(cse)), staff(head, "Teach", "TEACHER", List.of(cse)))) {
            assertThat(post("/api/v1/exam/students/assign", who, Map.of("rolls", List.of(lateral), "courseYears", 3)).status()).isEqualTo(403);
            assertThat(put("/api/v1/exam/settings", who, Map.of("academicYearStartMonth", 7)).status()).isEqualTo(403);
            assertThat(get("/api/v1/exam/settings", who).status()).as("everybody can read the setting").isEqualTo(200);
        }
    }

    @Test
    void theMonthTheAcademicYearStartsInMovesEveryYear() throws Exception {
        String tpo = registerCollege("cm");
        String cse = addBranch(tpo, "CSE");
        int now = AcademicYear.startYear(LocalDate.now());
        String s = student(tpo, cse, "S" + uid(), now + 1, "B.Tech");
        String head = head(tpo);
        assertThat(get("/api/v1/exam/settings", head).data().get("academicYearStartMonth").asInt()).as("June when nothing is chosen").isEqualTo(6);
        // for every month the page agrees with the rule
        for (int month = 1; month <= 12; month++) {
            assertThat(put("/api/v1/exam/settings", head, Map.of("academicYearStartMonth", month)).status()).isEqualTo(200);
            assertThat(get("/api/v1/exam/settings", head).data().get("academicYearStartMonth").asInt()).isEqualTo(month);
            assertThat(byRoll(head).get(s).get("yearOfStudy").asInt()).as("month " + month).isEqualTo(expected(now + 1, "B.Tech", null, month));
        }
        assertThat(put("/api/v1/exam/settings", head, Map.of("academicYearStartMonth", 0)).status()).isEqualTo(400);
        assertThat(put("/api/v1/exam/settings", head, Map.of("academicYearStartMonth", 13)).status()).isEqualTo(400);
        assertThat(get("/api/v1/exam/settings", head).data().get("academicYearStartMonth").asInt()).as("a refused change leaves it as it was").isEqualTo(12);
        // another college has its own month
        String other = head(registerCollege("cn"));
        assertThat(get("/api/v1/exam/settings", other).data().get("academicYearStartMonth").asInt()).isEqualTo(6);
    }
}
