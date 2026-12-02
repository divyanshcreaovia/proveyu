package com.proveyu.student.integration;

import com.fasterxml.jackson.databind.JsonNode;
import com.proveyu.support.IntegrationTestBase;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** Announcements to chosen students, and the three ways of sending: Announcements page, notification, e-mail. */
class AnnouncementChannelsIT extends IntegrationTestBase {

    private record Student(String id, String token) {}

    private String activate(String email) throws Exception {
        String otp = post("/api/v1/auth/forgot-password", null, Map.of("email", email)).data().get("devOtp").asText();
        post("/api/v1/auth/reset-password", null, Map.of("email", email, "resetToken", otp, "newPassword", "Student123"));
        return "Student123";
    }

    private Student student(String tpo, String branch) throws Exception {
        var added = addStudent(tpo, branch, "R" + uid(), 8.0, 0);
        String email = added.get("email").asText();
        return new Student(added.get("id").asText(), login(email, activate(email)));
    }

    private Resp send(String token, String title, Map<String, Object> filter, Boolean inPortal, Boolean bell) throws Exception {
        Map<String, Object> body = new HashMap<>(Map.of("title", title, "body", "x".repeat(400), "filter", filter, "sendEmail", false));
        if (inPortal != null) body.put("inPortal", inPortal);
        if (bell != null) body.put("bell", bell);
        return post("/api/v1/college/announcements", token, body);
    }

    private int inPortal(Student s, String title) throws Exception {
        int n = 0;
        for (JsonNode a : get("/api/v1/college/student/announcements", s.token()).data().get("content")) if (a.get("title").asText().equals(title)) n++;
        return n;
    }

    private String notification(Student s, String title) throws Exception {
        for (JsonNode n : get("/api/v1/notifications", s.token()).data()) if (n.get("message").asText().startsWith(title + ": ")) return n.get("message").asText();
        return null;
    }

    @Test
    void chosenStudentsAndChannels() throws Exception {
        String tpo = registerCollege("ann"), otherCollege = registerCollege("ano");
        String cse = addBranch(tpo, "CSE"), ece = addBranch(tpo, "ECE");
        Student one = student(tpo, cse), two = student(tpo, cse), three = student(tpo, ece);
        Student foreign = student(otherCollege, addBranch(otherCollege, "CSE"));

        // only the ticked students, whatever other criteria come along; another college's student never matches
        Resp r = send(tpo, "Chosen", Map.of("studentIds", List.of(one.id(), three.id(), foreign.id()), "batchYears", List.of(1999)), null, null);
        assertThat(r.status()).isEqualTo(200);
        assertThat(r.data().get("recipientCount").asInt()).isEqualTo(2);
        assertThat(r.data().get("inPortal").asBoolean() && r.data().get("bell").asBoolean()).as("an old style request still goes to both").isTrue();
        assertThat(inPortal(one, "Chosen") + inPortal(three, "Chosen")).isEqualTo(2);
        assertThat(inPortal(two, "Chosen") + inPortal(foreign, "Chosen")).isZero();
        assertThat(notification(one, "Chosen")).isNotNull();
        assertThat(notification(two, "Chosen")).isNull();
        assertThat(notification(foreign, "Chosen")).isNull();

        // an empty or unknown choice must never mean "everyone"
        assertThat(send(tpo, "Nobody", Map.of("studentIds", List.of()), null, null).status()).isEqualTo(400);
        assertThat(send(tpo, "Nobody", Map.of("studentIds", List.of(UUID.randomUUID().toString())), null, null).status()).isEqualTo(400);
        assertThat(inPortal(one, "Nobody")).isZero();

        // notification only: nothing on the Announcements page, and the notification holds the whole message
        assertThat(send(tpo, "Bell", Map.of("studentIds", List.of(one.id())), false, true).status()).isEqualTo(200);
        assertThat(inPortal(one, "Bell")).isZero();
        assertThat(notification(one, "Bell")).isEqualTo("Bell: " + "x".repeat(400));

        // Announcements page only: no notification
        assertThat(send(tpo, "Page", Map.of("studentIds", List.of(one.id())), true, false).status()).isEqualTo(200);
        assertThat(inPortal(one, "Page")).isEqualTo(1);
        assertThat(notification(one, "Page")).isNull();

        // e-mail only is a valid choice; no channel at all is refused
        assertThat(post("/api/v1/college/announcements", tpo, Map.of("title", "Mail", "body", "b", "filter", Map.of("studentIds", List.of(one.id())),
                "sendEmail", true, "inPortal", false, "bell", false)).status()).isEqualTo(200);
        assertThat(inPortal(one, "Mail")).isZero();
        assertThat(notification(one, "Mail")).isNull();
        assertThat(send(tpo, "None", Map.of("studentIds", List.of(one.id())), false, false).status()).isEqualTo(400);

        // the sent list remembers how each one went out
        for (JsonNode a : get("/api/v1/college/announcements", tpo).data().get("content")) {
            if (a.get("title").asText().equals("Bell")) assertThat(a.get("inPortal").asBoolean()).isFalse();
            if (a.get("title").asText().equals("Page")) assertThat(a.get("bell").asBoolean()).isFalse();
        }

        // a coordinator limited to CSE cannot reach an ECE student by id
        Resp invite = post("/api/v1/college/team/invites", tpo, Map.of("email", "co" + uid() + "@x.in", "fullName", "Coord",
                "role", "COLLEGE_COORDINATOR", "branchIds", List.of(cse)));
        String coord = post("/api/v1/college/auth/accept-invite", null, Map.of("token", invite.data().get("devInviteToken").asText(),
                "password", "Coord1234")).data().get("token").asText();
        Resp scoped = send(coord, "Scoped", Map.of("studentIds", List.of(one.id(), three.id())), null, null);
        assertThat(scoped.data().get("recipientCount").asInt()).isEqualTo(1);
        assertThat(inPortal(three, "Scoped")).isZero();

        // the search box finds a student by first name, roll number and the full name typed together
        JsonNode target = get("/api/v1/college/students/" + one.id(), tpo).data().get("student");
        String full = target.get("firstName").asText() + " " + target.path("lastName").asText("");
        for (String q : List.of(target.get("firstName").asText(), target.get("rollNumber").asText(), full.trim())) {
            assertThat(get("/api/v1/college/students?q=" + q, tpo).data().get("totalElements").asInt()).as("search " + q).isGreaterThanOrEqualTo(1);
        }

        // a student cannot send
        assertThat(send(one.token(), "Hack", Map.of("studentIds", List.of(two.id())), null, null).status()).isEqualTo(403);
    }
}
