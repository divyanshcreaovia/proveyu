package com.proveyu.college.integration;

import com.fasterxml.jackson.databind.JsonNode;
import com.proveyu.support.IntegrationTestBase;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** What the student does reaches the placement team; CTC figures count placements only; chat keeps its order. */
class CollegeSyncFixesIT extends IntegrationTestBase {

    private String activate(String email) throws Exception {
        String otp = post("/api/v1/auth/forgot-password", null, Map.of("email", email)).data().get("devOtp").asText();
        post("/api/v1/auth/reset-password", null, Map.of("email", email, "resetToken", otp, "newPassword", "Student123"));
        return login(email, "Student123");
    }

    private String member(String tpo, String role, List<String> branches) throws Exception {
        Resp inv = post("/api/v1/college/team/invites", tpo, Map.of("email", "m" + uid() + "@staff.edu.in", "fullName", role, "role", role, "branchIds", branches));
        return post("/api/v1/college/auth/accept-invite", null, Map.of("token", inv.data().get("devInviteToken").asText(), "password", "Staff1234")).data().get("token").asText();
    }

    private List<String> messages(String token) throws Exception {
        List<String> out = new ArrayList<>();
        for (JsonNode n : get("/api/v1/notifications", token).data()) out.add(n.get("message").asText());
        return out;
    }

    @Test
    void offerAnswersAndCtcFigures() throws Exception {
        String tpo = registerCollege("syn");
        String cse = addBranch(tpo, "CSE"), ece = addBranch(tpo, "ECE");
        JsonNode asha = addStudent(tpo, cse, "A" + uid(), 8, 0), bala = addStudent(tpo, cse, "B" + uid(), 8, 0);
        String ashaToken = activate(asha.get("email").asText()), balaToken = activate(bala.get("email").asText());
        String cseCoordinator = member(tpo, "COLLEGE_COORDINATOR", List.of(cse)), eceCoordinator = member(tpo, "COLLEGE_COORDINATOR", List.of(ece));
        String company = post("/api/v1/college/companies", tpo, Map.of("name", "Acme " + uid())).data().get("id").asText();
        Map<String, Object> offer = Map.of("companyId", company, "roleTitle", "SDE", "ctcLpa", 10);
        String accepted = post("/api/v1/college/offers", tpo, merge(offer, asha.get("id").asText())).data().get("id").asText();
        String waiting = post("/api/v1/college/offers", tpo, merge(Map.of("companyId", company, "roleTitle", "SDE", "ctcLpa", 30), bala.get("id").asText())).data().get("id").asText();

        // an unanswered offer is not a placement: the average, median and highest CTC are Asha's alone, once she accepts
        assertThat(post("/api/v1/college/student/offers/" + accepted + "/respond", ashaToken, Map.of("accept", true)).status()).isEqualTo(200);
        JsonNode kpis = get("/api/v1/college/analytics/dashboard", tpo).data().get("kpis");
        assertThat(kpis.get("placedStudents").asInt()).isEqualTo(1);
        assertThat(kpis.get("avgCtc").decimalValue()).isEqualByComparingTo("10");
        assertThat(kpis.get("highestCtc").decimalValue()).as("Bala's 30 LPA offer has not been accepted").isEqualByComparingTo("10");
        JsonNode branch = null;
        for (JsonNode r : get("/api/v1/college/reports/branch/preview", tpo).data().get("rows")) if (r.get(0).asText().startsWith("CSE")) branch = r;
        assertThat(branch).isNotNull();
        assertThat(Double.parseDouble(branch.get(9).asText())).as("highest CTC column of the branch report").isEqualTo(10.0);

        // the TPO and the coordinator of the student's branch hear about the answer; the other branch's coordinator does not
        assertThat(messages(tpo)).anyMatch(m -> m.contains("accepted the offer from Acme") && m.contains(asha.get("rollNumber").asText()));
        assertThat(messages(cseCoordinator)).anyMatch(m -> m.contains("accepted the offer from Acme"));
        assertThat(messages(eceCoordinator)).noneMatch(m -> m.contains("the offer from Acme"));
        assertThat(post("/api/v1/college/student/offers/" + waiting + "/respond", balaToken, Map.of("accept", false)).status()).isEqualTo(200);
        assertThat(messages(tpo)).anyMatch(m -> m.contains("declined the offer from Acme") && m.contains(bala.get("rollNumber").asText()));
        // a change made by the TPO is not announced back to the TPO
        int before = messages(tpo).size();
        patch("/api/v1/college/offers/" + accepted + "/status", tpo, Map.of("status", "JOINED"));
        assertThat(messages(tpo)).hasSize(before);
    }

    private static Map<String, Object> merge(Map<String, Object> base, String studentId) {
        Map<String, Object> m = new java.util.HashMap<>(base);
        m.put("studentId", studentId);
        return m;
    }

    @Test
    void chatKeepsTheOrderItWasSentIn() throws Exception {
        String tpo = registerCollege("cht");
        JsonNode student = addStudent(tpo, addBranch(tpo, "CSE"), "C" + uid(), 8, 0);
        String studentToken = activate(student.get("email").asText());
        String tpoUser = get("/api/v1/college/student/chat/contacts", studentToken).data().get(0).get("userId").asText();
        List<String> sent = new ArrayList<>();
        for (int i = 1; i <= 12; i++) {
            String text = "message " + i;
            sent.add(text);
            assertThat(post("/api/v1/chat/messages", studentToken, Map.of("receiverId", tpoUser, "message", text)).status()).isIn(200, 201);
        }
        List<String> seen = new ArrayList<>();
        for (JsonNode m : get("/api/v1/chat/messages/" + tpoUser, studentToken).data().get("content")) seen.add(m.get("message").asText());
        assertThat(seen).containsExactlyElementsOf(sent);
    }
}
