package com.proveyu.college.integration;

import com.fasterxml.jackson.databind.JsonNode;
import com.proveyu.college.application.ReportService;
import com.proveyu.support.IntegrationTestBase;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** A coordinator limited to one branch can neither see nor change the other branch's students, nor run college-wide drives. */
class CollegeBranchScopeIT extends IntegrationTestBase {

    @Autowired JdbcTemplate jdbc;
    @Autowired ReportService reports;

    private String tpo, cse, ece, coordinator, company;

    private String member(String role, List<String> branches) throws Exception {
        Resp inv = post("/api/v1/college/team/invites", tpo,
                Map.of("email", "m" + uid() + "@staff.edu.in", "fullName", role, "role", role, "branchIds", branches));
        return post("/api/v1/college/auth/accept-invite", null, Map.of("token", inv.data().get("devInviteToken").asText(), "password", "Staff1234"))
                .data().get("token").asText();
    }

    private Resp drive(String token, String title, List<String> branches) throws Exception {
        Map<String, Object> body = new HashMap<>(Map.of("companyId", company, "title", title, "roleTitle", "SDE", "driveType", "ON_CAMPUS",
                "ctcLpa", 6, "registrationDeadline", Instant.now().plus(5, ChronoUnit.DAYS).toString()));
        body.put("eligibility", Map.of("branchIds", branches));
        return post("/api/v1/college/drives", token, body);
    }

    private static String code(Resp r) {
        return r.body().path("code").asText(r.body().path("errorCode").asText());
    }

    @Test
    void branchLimitedCoordinator() throws Exception {
        tpo = registerCollege("scope");
        cse = addBranch(tpo, "CSE");
        ece = addBranch(tpo, "ECE");
        JsonNode mine = addStudent(tpo, cse, "C" + uid(), 8, 0), other = addStudent(tpo, ece, "E" + uid(), 8, 0);
        coordinator = member("COLLEGE_COORDINATOR", List.of(cse));
        company = post("/api/v1/college/companies", tpo, Map.of("name", "Scope " + uid())).data().get("id").asText();

        // a college-wide drive with one student of each branch, in its first round
        String wide = drive(tpo, "Wide", List.of()).data().get("id").asText();
        assertThat(post("/api/v1/college/drives/" + wide + "/status", tpo, Map.of("status", "PUBLISHED")).status()).isEqualTo(200);
        post("/api/v1/college/drives/" + wide + "/applications", tpo, Map.of("studentIds", List.of(mine.get("id").asText(), other.get("id").asText())));
        Map<String, String> app = new HashMap<>();
        for (JsonNode a : get("/api/v1/college/drives/" + wide + "/applications", tpo).data().get("content")) app.put(a.get("studentId").asText(), a.get("id").asText());
        String myApp = app.get(mine.get("id").asText()), otherApp = app.get(other.get("id").asText());
        patch("/api/v1/college/applications/status", tpo, Map.of("applicationIds", List.copyOf(app.values()), "status", "SHORTLISTED"));
        String round = post("/api/v1/college/drives/" + wide + "/rounds", tpo, Map.of("name", "Aptitude", "roundType", "APTITUDE")).data().get("id").asText();
        assertThat(post("/api/v1/college/rounds/" + round + "/start", coordinator, null).status()).as("starting acts on every branch").isEqualTo(403);
        assertThat(post("/api/v1/college/rounds/" + round + "/start", tpo, null).status()).isEqualTo(200);

        // results: own students only
        assertThat(put("/api/v1/college/rounds/" + round + "/results", coordinator,
                Map.of("results", List.of(Map.of("applicationId", myApp, "result", "PASS")))).status()).isEqualTo(200);
        assertThat(put("/api/v1/college/rounds/" + round + "/results", coordinator,
                Map.of("results", List.of(Map.of("applicationId", otherApp, "result", "FAIL")))).status()).isEqualTo(404);
        for (JsonNode r : get("/api/v1/college/rounds/" + round + "/results", tpo).data()) {
            if (r.get("applicationId").asText().equals(otherApp)) assertThat(r.get("result").asText()).isEqualTo("PENDING");
        }
        assertThat(post("/api/v1/college/rounds/" + round + "/complete", coordinator, null).status()).isEqualTo(403);

        // the college-wide drive itself is out of reach, and says so
        assertThat(get("/api/v1/college/drives/" + wide, coordinator).data().get("canManage").asBoolean()).isFalse();
        assertThat(post("/api/v1/college/drives/" + wide + "/status", coordinator, Map.of("status", "CANCELLED")).status()).isEqualTo(403);
        assertThat(post("/api/v1/college/drives/" + wide + "/clone", coordinator, null).status()).isEqualTo(403);
        assertThat(post("/api/v1/college/drives/" + wide + "/recruiters", coordinator,
                Map.of("email", "hr" + uid() + "@co.in", "fullName", "HR", "shareDetails", true)).status()).isEqualTo(403);
        Resp refused = drive(coordinator, "Everyone", List.of());
        assertThat(refused.status()).isEqualTo(403);
        assertThat(code(refused)).isEqualTo("BRANCH_SCOPE");
        assertThat(drive(coordinator, "Other branch", List.of(cse, ece)).status()).isEqualTo(403);

        // a drive of the coordinator's own branch works normally, but cannot be widened by editing it
        Resp own = drive(coordinator, "CSE only", List.of(cse));
        assertThat(own.status()).isEqualTo(201);
        assertThat(own.data().get("canManage").asBoolean()).isTrue();
        String ownId = own.data().get("id").asText();
        assertThat(put("/api/v1/college/drives/" + ownId, coordinator, Map.of("companyId", company, "title", "CSE only", "roleTitle", "SDE",
                "driveType", "ON_CAMPUS", "ctcLpa", 6, "eligibility", Map.of("branchIds", List.of()))).status()).isEqualTo(403);
        assertThat(post("/api/v1/college/drives/" + ownId + "/status", coordinator, Map.of("status", "PUBLISHED")).status()).isEqualTo(200);

        // eligibility overrides of the other branch are neither listed nor removable
        String override = post("/api/v1/college/drives/" + wide + "/overrides", tpo,
                Map.of("studentId", other.get("id").asText(), "action", "EXCLUDE", "reason", "scope test")).data().get("id").asText();
        assertThat(get("/api/v1/college/drives/" + wide + "/overrides", coordinator).data()).isEmpty();
        assertThat(call(MockMvcRequestBuilders.delete("/api/v1/college/overrides/" + override), coordinator, null).status()).isEqualTo(404);
        assertThat(get("/api/v1/college/drives/" + wide + "/overrides", tpo).data()).hasSize(1);

        // interviews of the other branch: a plain "not found", not a server error
        String start = Instant.now().plus(3, ChronoUnit.DAYS).toString(), end = Instant.now().plus(3, ChronoUnit.DAYS).plus(30, ChronoUnit.MINUTES).toString();
        Map<String, Object> slot = Map.of("driveId", wide, "applicationId", otherApp, "startsAt", start, "endsAt", end);
        assertThat(post("/api/v1/college/interviews", coordinator, slot).status()).isEqualTo(404);
        String slotId = post("/api/v1/college/interviews", tpo, slot).data().get("id").asText();
        assertThat(post("/api/v1/college/interviews/" + slotId + "/remind", coordinator, null).status()).isEqualTo(404);
        assertThat(patch("/api/v1/college/interviews/" + slotId + "/status", coordinator, Map.of("status", "CANCELLED")).status()).isEqualTo(404);
        Resp bulk = post("/api/v1/college/interviews/bulk-action", coordinator, Map.of("slotIds", List.of(slotId), "action", "CANCELLED"));
        assertThat(bulk.data().get("updated").asInt()).isZero();
        assertThat(get("/api/v1/college/interviews/drive/" + wide, tpo).data().get(0).get("status").asText()).isEqualTo("SCHEDULED");

        // removing a company is a college-wide action
        String spare = post("/api/v1/college/companies", coordinator, Map.of("name", "Spare " + uid())).data().get("id").asText();
        assertThat(call(MockMvcRequestBuilders.delete("/api/v1/college/companies/" + spare), coordinator, null).status()).isEqualTo(403);
        assertThat(call(MockMvcRequestBuilders.delete("/api/v1/college/companies/" + spare), tpo, null).status()).isEqualTo(200);
    }

    @Test
    void scheduledReportCarriesOnlyTheCreatorsBranches() throws Exception {
        tpo = registerCollege("rep");
        cse = addBranch(tpo, "CSE");
        ece = addBranch(tpo, "ECE");
        coordinator = member("COLLEGE_COORDINATOR", List.of(cse));
        Map<String, Object> schedule = Map.of("reportType", "branch", "format", "CSV", "frequency", "DAILY", "recipients", "a@x.in");
        String id = post("/api/v1/college/report-schedules", coordinator, schedule).data().get("id").asText();
        String tpoSchedule = post("/api/v1/college/report-schedules", tpo, schedule).data().get("id").asText();

        // a limited coordinator sees and changes only their own schedules
        assertThat(get("/api/v1/college/report-schedules", coordinator).data()).hasSize(1);
        assertThat(get("/api/v1/college/report-schedules", tpo).data()).hasSize(2);
        assertThat(patch("/api/v1/college/report-schedules/" + tpoSchedule, coordinator, Map.of("active", false)).status()).isEqualTo(404);

        // when the creator loses access, the schedule switches itself off instead of sending
        String memberId = null;
        for (JsonNode m : get("/api/v1/college/team/members", tpo).data()) if (m.get("role").asText().equals("COLLEGE_COORDINATOR")) memberId = m.get("id").asText();
        post("/api/v1/college/team/members/" + memberId + "/revoke", tpo, null);
        jdbc.update("update college_scheduled_reports set next_run_at = '2020-01-01' where id = ?", id);
        reports.runDueSchedules();
        assertThat(jdbc.queryForObject("select active from college_scheduled_reports where id = ?", Boolean.class, id)).isFalse();
        assertThat(jdbc.queryForObject("select last_run_at from college_scheduled_reports where id = ?", java.sql.Timestamp.class, id)).isNull();
    }
}
