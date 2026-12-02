package com.proveyu.college.integration;

import com.proveyu.support.IntegrationTestBase;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Every college staff endpoint, called as each role: a role gets what the Team page's role matrix promises and nothing more.
 * The endpoints are read from Spring, so a new one is covered without touching this test.
 * Branch scope (which students a coordinator sees) is a separate matter and is not checked here.
 */
class CollegeRolePermissionsIT extends IntegrationTestBase {

    @Autowired @Qualifier("requestMappingHandlerMapping") RequestMappingHandlerMapping mappings;

    private record Endpoint(String method, String path) {}

    private List<Endpoint> staffEndpoints() {
        List<Endpoint> out = new ArrayList<>();
        mappings.getHandlerMethods().forEach((info, handler) -> {
            for (String path : info.getPatternValues()) {
                if (!path.startsWith("/api/v1/college/") || path.startsWith("/api/v1/college/student/") || path.startsWith("/api/v1/college/auth/")) continue;
                for (RequestMethod m : info.getMethodsCondition().getMethods()) out.add(new Endpoint(m.name(), path));
            }
        });
        return out;
    }

    /** Team, settings, e-mail templates and the audit log belong to the TPO alone. */
    private static boolean tpoOnly(Endpoint e) {
        if (e.path.startsWith("/api/v1/college/audit-logs") || e.path.startsWith("/api/v1/college/settings/email-templates")
                || e.path.startsWith("/api/v1/college/team/invites")) return true;
        return !e.method.equals("GET") && (e.path.startsWith("/api/v1/college/settings/") || e.path.startsWith("/api/v1/college/team/"));
    }

    private int status(Endpoint e, String token) throws Exception {
        String url = e.path.replace("{type}", "x").replace("{kind}", "x").replace("{key}", "x")
                .replaceAll("\\{[^}]+}", UUID.randomUUID().toString()); // nothing exists under these ids, so allowed calls change nothing
        var req = MockMvcRequestBuilders.request(HttpMethod.valueOf(e.method), url);
        if (token != null) req.header("Authorization", "Bearer " + token);
        if (!e.method.equals("GET")) req.contentType(MediaType.APPLICATION_JSON).content("{}");
        return mvc.perform(req).andReturn().getResponse().getStatus();
    }

    private String join(String tpo, String role) throws Exception {
        Resp invite = post("/api/v1/college/team/invites", tpo,
                Map.of("email", role.toLowerCase() + uid() + "@staff.edu.in", "fullName", role, "role", role));
        String email = invite.data().get("email").asText();
        post("/api/v1/college/auth/accept-invite", null, Map.of("token", invite.data().get("devInviteToken").asText(), "password", "Staff1234"));
        return login(email, "Staff1234");
    }

    private String studentToken(String tpo) throws Exception {
        String email = addStudent(tpo, addBranch(tpo, "CSE"), "R" + uid(), 8.0, 0).get("email").asText();
        String otp = post("/api/v1/auth/forgot-password", null, Map.of("email", email)).data().get("devOtp").asText();
        post("/api/v1/auth/reset-password", null, Map.of("email", email, "resetToken", otp, "newPassword", "Student123"));
        return login(email, "Student123");
    }

    @Test
    void everyRoleGetsExactlyItsPermissions() throws Exception {
        String tpo = registerCollege("rbac");
        String coordinator = join(tpo, "COLLEGE_COORDINATOR"), viewer = join(tpo, "COLLEGE_VIEWER"), student = studentToken(tpo);
        List<Endpoint> endpoints = staffEndpoints();
        assertThat(endpoints).hasSizeGreaterThan(100);

        List<String> wrong = new ArrayList<>();
        for (Endpoint e : endpoints) {
            boolean read = e.method.equals("GET");
            check(wrong, "TPO", e, status(e, tpo), true);
            check(wrong, "coordinator", e, status(e, coordinator), !tpoOnly(e));
            check(wrong, "viewer", e, status(e, viewer), read && !tpoOnly(e));
            check(wrong, "student", e, status(e, student), false);
            check(wrong, "signed out", e, status(e, null), false);
        }
        assertThat(wrong).isEmpty();
    }

    private static void check(List<String> wrong, String who, Endpoint e, int status, boolean allowed) {
        boolean refused = status == 401 || status == 403;
        if (allowed == refused) wrong.add(who + (allowed ? " was refused " : " was let into ") + e.method + " " + e.path + " (" + status + ")");
    }
}
