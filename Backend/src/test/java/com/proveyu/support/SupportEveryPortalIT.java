package com.proveyu.support;

import com.fasterxml.jackson.databind.JsonNode;
import com.proveyu.auth.domain.Role;
import com.proveyu.auth.domain.User;
import com.proveyu.auth.infrastructure.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Instant;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** Help & support works in every portal that has a sign-in, and the platform team sees which portal a message came from. */
class SupportEveryPortalIT extends IntegrationTestBase {
    @Autowired private UserRepository users;
    @Autowired private PasswordEncoder encoder;

    private String user(Role role) throws Exception {
        String email = role.name().toLowerCase() + uid() + "@proveyu.test";
        users.save(User.builder().email(email).fullName(role + " user").passwordHash(encoder.encode("Passw0rd1")).role(role).active(true).emailVerifiedAt(Instant.now()).build());
        return login(email, "Passw0rd1");
    }

    private Resp ask(String token, String subject) throws Exception {
        return post("/api/v1/support/tickets", token, Map.of("category", "OTHER", "subject", subject, "message", "I need some help with this portal please."));
    }

    @Test
    void everyPortalCanWriteToTheTeamAndTheTeamSeesWhereItCameFrom() throws Exception {
        String tpo = registerCollege("sp");
        String cid = get("/api/v1/college/settings/profile", tpo).data().get("collegeId").asText();
        String admin = user(Role.ADMIN);
        String examEmail = "exam" + uid() + "@college.test", cxoEmail = "cxo" + uid() + "@college.test";
        assertThat(post("/api/v1/admin/exam-users", admin, Map.of("collegeId", cid, "fullName", "Exam Head", "email", examEmail, "password", "Exam1234")).status()).isEqualTo(201);
        assertThat(post("/api/v1/admin/cxo-users", admin, Map.of("collegeId", cid, "fullName", "The Principal", "email", cxoEmail, "password", "Cxo12345")).status()).isEqualTo(201);

        assertThat(ask(tpo, "From the placement cell").status()).isEqualTo(201);
        assertThat(ask(login(examEmail, "Exam1234"), "From the examination portal").status()).isEqualTo(201);
        assertThat(ask(login(cxoEmail, "Cxo12345"), "From the leadership portal").status()).isEqualTo(201);
        assertThat(ask(user(Role.RECRUITER), "From a company").status()).isEqualTo(201);
        assertThat(ask(user(Role.CANDIDATE), "From a student").status()).isEqualTo(201);
        assertThat(ask(admin, "The admin is the support team").status()).as("the platform team does not write to itself").isEqualTo(403);

        JsonNode list = get("/api/v1/admin/support?size=50", admin).data();
        JsonNode rows = list.has("rows") ? list.get("rows") : list.get("content");
        java.util.Map<String, JsonNode> bySubject = new java.util.HashMap<>();
        rows.forEach(r -> bySubject.put(r.get("subject").asText(), r));
        assertThat(bySubject.get("From the examination portal").get("portal").asText()).isEqualTo("EXAM");
        assertThat(bySubject.get("From the examination portal").get("collegeName").asText()).as("the college is known for exam staff").isNotBlank();
        assertThat(bySubject.get("From the leadership portal").get("portal").asText()).isEqualTo("CXO");
        assertThat(bySubject.get("From the leadership portal").get("collegeName").asText()).isNotBlank();
        assertThat(bySubject.get("From a company").get("portal").asText()).isEqualTo("COMPANY");
        assertThat(bySubject.get("From the placement cell").get("portal").asText()).isEqualTo("COLLEGE");
        assertThat(bySubject.get("From a student").get("portal").asText()).isEqualTo("STUDENT");

        // a person sees their own requests only
        String examToken = login(examEmail, "Exam1234");
        JsonNode mine = get("/api/v1/support/tickets", examToken).data();
        assertThat(mine).hasSize(1);
        assertThat(mine.get(0).get("subject").asText()).isEqualTo("From the examination portal");
    }
}
