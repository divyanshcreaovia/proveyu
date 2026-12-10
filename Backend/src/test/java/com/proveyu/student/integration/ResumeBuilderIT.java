package com.proveyu.student.integration;

import com.fasterxml.jackson.databind.JsonNode;
import com.proveyu.support.IntegrationTestBase;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.TestPropertySource;

import java.io.ByteArrayOutputStream;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;

/** Student resume builder (the PDF renderer is pointed at a closed port, so the test does not depend on one running): storage, pre-fill from the college record, ownership, ATS score, PDF import and the PDF service being down. */
@TestPropertySource(properties = "resume.renderer.url=http://127.0.0.1:1")
class ResumeBuilderIT extends IntegrationTestBase {

    private static final String BASE = "/api/v1/college/student/resumes";

    private String student(String tpo, String branch) throws Exception {
        String roll = "R" + uid();
        String email = addStudent(tpo, branch, roll, 8.4, 0).get("email").asText();
        Resp start = post("/api/v1/college/auth/student-signup", null, Map.of("email", email, "rollNumber", roll));
        post("/api/v1/auth/reset-password", null, Map.of("email", email, "resetToken", start.data().get("devOtp").asText(), "newPassword", "Student123"));
        return login(email, "Student123");
    }

    private static byte[] pdf(String... lines) throws Exception {
        try (PDDocument doc = new PDDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            PDPage page = new PDPage();
            doc.addPage(page);
            try (PDPageContentStream cs = new PDPageContentStream(doc, page)) {
                cs.beginText();
                cs.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 11);
                cs.setLeading(15);
                cs.newLineAtOffset(50, 750);
                for (String l : lines) { cs.showText(l); cs.newLine(); }
                cs.endText();
            }
            doc.save(out);
            return out.toByteArray();
        }
    }

    @Test
    void resumeFlow() throws Exception {
        String tpo = registerCollege("res");
        String cse = addBranch(tpo, "CSE");
        String me = student(tpo, cse);
        String other = student(tpo, cse);

        assertThat(get(BASE, me).data()).isEmpty();

        // create from the college record: name, e-mail, education with the CGPA
        Resp created = post(BASE, me, Map.of("title", "Backend resume", "templateKey", "modern", "prefill", true));
        assertThat(created.status()).isEqualTo(200);
        String id = created.data().get("id").asText();
        JsonNode data = created.data().get("data");
        assertThat(data.at("/basics/name").asText()).startsWith("Stu");
        assertThat(data.at("/basics/email").asText()).contains("@stu.in");
        JsonNode education = null;
        for (JsonNode s : data.get("sections")) if (s.get("type").asText().equals("education")) education = s;
        assertThat(education).isNotNull();
        assertThat(education.at("/items/0/meta").asText()).isEqualTo("CGPA: 8.4");
        assertThat(created.data().get("templateKey").asText()).isEqualTo("modern");

        // unknown template and a non-object body are rejected
        assertThat(post(BASE, me, Map.of("title", "x", "templateKey", "fancy")).status()).isEqualTo(400);
        assertThat(put(BASE + "/" + id, me, Map.of("title", "x", "data", "not an object")).status()).isEqualTo(400);

        // save: the text and the theme come back as written
        Resp saved = put(BASE + "/" + id, me, Map.of("title", "Backend resume v2", "templateKey", "compact",
                "theme", Map.of("accent", "#0f766e", "font", "lato", "fontSize", 10, "lineHeight", 1.3, "margin", 12, "dateFormat", "MM/YYYY"),
                "data", Map.of("version", 1, "basics", Map.of("name", "Riya Sharma", "email", "riya@example.com", "phone", "+91 98765 43210",
                        "linkedin", "linkedin.com/in/riya", "github", "github.com/riya"),
                        "sections", java.util.List.of(
                                Map.of("id", "e", "type", "education", "title", "Education", "visible", true, "items", java.util.List.of(Map.of("title", "ABC Institute", "end", "2026"))),
                                Map.of("id", "s", "type", "skills", "title", "Skills", "visible", true, "items", java.util.List.of(Map.of("title", "Languages", "text", "Java, SQL"))),
                                Map.of("id", "p", "type", "projects", "title", "Projects", "visible", true, "items", java.util.List.of(Map.of("title", "Portal", "bullets",
                                        java.util.List.of("Built a REST API used by 1200 students", "Reduced load time by 40% with caching"))))))));
        assertThat(saved.status()).isEqualTo(200);
        JsonNode read = get(BASE + "/" + id, me).data();
        assertThat(read.get("title").asText()).isEqualTo("Backend resume v2");
        assertThat(read.get("templateKey").asText()).isEqualTo("compact");
        assertThat(read.at("/theme/dateFormat").asText()).isEqualTo("MM/YYYY");
        assertThat(read.at("/data/basics/name").asText()).isEqualTo("Riya Sharma");
        assertThat(read.at("/data/sections/2/items/0/bullets")).hasSize(2);

        // another student cannot read, change, copy or delete it; the placement cell has no access to the builder
        assertThat(get(BASE + "/" + id, other).status()).isEqualTo(404);
        assertThat(put(BASE + "/" + id, other, Map.of("title", "mine now")).status()).isEqualTo(404);
        assertThat(post(BASE + "/" + id + "/duplicate", other, null).status()).isEqualTo(404);
        assertThat(call(delete(BASE + "/" + id), other, null).status()).isEqualTo(404);
        assertThat(get(BASE, tpo).status()).isEqualTo(403);
        assertThat(get(BASE, other).data()).isEmpty();

        // ATS on the saved data: keywords from a job description, score kept on the resume
        Resp ats = post(BASE + "/" + id + "/ats", me, Map.of("jobDescription", "Java developer with SQL, Docker and REST API experience. Docker Docker."));
        assertThat(ats.status()).isEqualTo(200);
        assertThat(ats.data().get("fromPdf").asBoolean()).isFalse();
        assertThat(ats.data().at("/keywords/applicable").asBoolean()).isTrue();
        assertThat(ats.data().at("/keywords/found").toString()).contains("java").contains("sql");
        assertThat(ats.data().at("/keywords/missing").toString()).contains("docker");
        int score = ats.data().get("score").asInt();
        assertThat(score).isBetween(1, 100);
        assertThat(get(BASE, me).data().get(0).get("atsScore").asInt()).isEqualTo(score);
        assertThat(get(BASE + "/" + id, me).data().at("/atsReport/score").asInt()).isEqualTo(score);

        // duplicate, list order (newest edit first), delete
        Resp copy = post(BASE + "/" + id + "/duplicate", me, null);
        assertThat(copy.data().get("title").asText()).isEqualTo("Backend resume v2 (copy)");
        assertThat(get(BASE, me).data()).hasSize(2);
        assertThat(call(delete(BASE + "/" + copy.data().get("id").asText()), me, null).status()).isEqualTo(200);
        assertThat(get(BASE, me).data()).hasSize(1);

        // the PDF is made by the renderer service; with it down the student gets a clear 503, and nothing is stored
        assertThat(post(BASE + "/" + id + "/pdf", me, Map.of("html", "<div class=\"rs-page\">x</div>")).status()).isEqualTo(503);
        assertThat(post(BASE + "/" + id + "/save-to-locker", me, Map.of("html", "<div class=\"rs-page\">x</div>")).status()).isEqualTo(503);
        assertThat(post(BASE + "/" + id + "/pdf", me, Map.of("html", "<p>no pages</p>")).status()).isEqualTo(400);
        assertThat(get("/api/v1/college/student/documents", me).data()).isEmpty();
        // the ATS check still works without the renderer (it falls back to the saved data)
        assertThat(post(BASE + "/" + id + "/ats", me, Map.of("html", "<div class=\"rs-page\">x</div>")).data().get("fromPdf").asBoolean()).isFalse();

        // upload any PDF for an ATS check, and import one into the editor
        byte[] file = pdf("Riya Sharma", "riya@example.com | +91 98765 43210 | linkedin.com/in/riya", "EDUCATION", "ABC Institute of Technology   2022 - 2026",
                "B.Tech in Computer Science", "SKILLS", "Languages: Java, Python, SQL", "PROJECTS", "Placement Portal  Jan 2025 - Jun 2025",
                "- Built a REST API with Spring Boot used by 1200 students", "- Reduced page load time by 40% with Redis caching");
        Resp check = call(multipart(BASE + "/ats-upload").file(new MockMultipartFile("file", "cv.pdf", "application/pdf", file)).param("jobDescription", "Spring Boot, Redis"), me, null);
        assertThat(check.status()).isEqualTo(200);
        assertThat(check.data().get("fromPdf").asBoolean()).isTrue();
        assertThat(check.data().at("/keywords/found").toString()).contains("spring boot").contains("redis");

        Resp imported = call(multipart(BASE + "/import").file(new MockMultipartFile("file", "cv.pdf", "application/pdf", file)), me, null);
        assertThat(imported.status()).isEqualTo(200);
        assertThat(imported.data().at("/basics/name").asText()).isEqualTo("Riya Sharma");
        assertThat(imported.data().at("/basics/email").asText()).isEqualTo("riya@example.com");
        assertThat(imported.data().toString()).contains("ABC Institute of Technology").contains("Built a REST API with Spring Boot");

        // a file that is not a PDF is refused
        assertThat(call(multipart(BASE + "/ats-upload").file(new MockMultipartFile("file", "cv.pdf", "application/pdf", "hello".getBytes())), me, null).status()).isEqualTo(400);

        // AI: a blank bullet is refused before any model is called
        assertThat(post(BASE + "/ai/bullet", me, Map.of("role", "Intern", "text", " ")).status()).isEqualTo(400);

        // a student keeps at most 10 resumes
        for (int i = 0; i < 9; i++) assertThat(post(BASE, me, Map.of("title", "R" + i, "prefill", false)).status()).isEqualTo(200);
        assertThat(post(BASE, me, Map.of("title", "one too many", "prefill", false)).status()).isEqualTo(409);
    }
}
