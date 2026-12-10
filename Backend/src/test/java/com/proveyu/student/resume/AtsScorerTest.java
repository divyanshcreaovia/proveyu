package com.proveyu.student.resume;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.proveyu.student.resume.application.AtsScorer;
import com.proveyu.student.resume.application.ResumeText;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class AtsScorerTest {

    private static final String GOOD = """
            Riya Sharma
            riya@example.com | +91 98765 43210 | linkedin.com/in/riya | github.com/riya
            SUMMARY
            Final-year computer science student building Java and Angular applications.
            EDUCATION
            ABC Institute of Technology | B.Tech in Computer Science | CGPA 8.4 | 2022 - 2026
            SKILLS
            Languages: Java, Python, SQL, TypeScript
            PROJECTS
            Placement Portal | Spring Boot, Angular, MySQL | 2025
            • Built a REST API with Spring Boot used by 1,200 students across 4 colleges
            • Reduced page load time by 40% by adding Redis caching and pagination
            • Designed an Angular dashboard that cut manual tracking effort by 60%
            • Implemented JWT authentication and role based access for 3 user types
            • Deployed the application with Docker and Nginx on a cloud server
            EXPERIENCE
            Software Intern | XYZ Labs | 2025
            • Developed 12 unit tests with JUnit, raising coverage from 45% to 78%
            """;

    @Test
    void goodResumeScoresHigh() {
        var r = AtsScorer.score(GOOD, 1, true, null);
        assertTrue(r.score() >= 80, "score was " + r.score());
        assertFalse(r.keywords().applicable());
    }

    @Test
    void emptyResumeScoresLow() {
        var r = AtsScorer.score("hello", 1, true, null);
        assertTrue(r.score() < 30, "score was " + r.score());
    }

    @Test
    void keywordsAreMatchedWithSynonyms() {
        String jd = "We need a backend developer with Java, Spring Boot, MySQL, Docker, Kubernetes and REST APIs. Knowledge of k8s is a plus. Java Java.";
        var r = AtsScorer.score(GOOD, 1, true, jd);
        assertTrue(r.keywords().applicable());
        assertTrue(r.keywords().found().contains("java"));
        assertTrue(r.keywords().found().contains("docker"));
        assertTrue(r.keywords().missing().contains("kubernetes"), "k8s in the JD must become kubernetes: " + r.keywords());
    }

    @Test
    void checksThatCannotBeMadeAreLeftOut() {
        var noPdf = AtsScorer.score(GOOD, 0, false, null);
        assertTrue(noPdf.checks().stream().noneMatch(c -> c.group().equals("Parsing")));
        assertTrue(noPdf.checks().stream().noneMatch(c -> c.key().equals("pages")));
        assertTrue(noPdf.score() >= 80);
    }

    @Test
    void weakBulletsAreFlagged() {
        String weak = "Amit Kumar\namit@example.com 9876543210\nPROJECTS\n• Responsible for the website\n• I worked on the backend\n";
        var r = AtsScorer.score(weak, 1, false, null);
        var verbs = r.checks().stream().filter(c -> c.key().equals("action-verbs")).findFirst().orElseThrow();
        assertEquals(AtsScorer.Status.FAIL, verbs.status());
        var phr = r.checks().stream().filter(c -> c.key().equals("weak-phrases")).findFirst().orElseThrow();
        assertEquals(AtsScorer.Status.FAIL, phr.status());
    }

    @Test
    void textIsBuiltFromResumeDataInReadingOrder() throws Exception {
        var data = new ObjectMapper().readTree("""
                {"basics":{"name":"Riya Sharma","email":"riya@example.com","phone":"+91 98765 43210"},
                 "sections":[{"type":"skills","title":"Skills","visible":true,"items":[{"title":"Languages","text":"Java, **SQL**"}]},
                             {"type":"projects","title":"Hidden","visible":false,"items":[{"title":"X","bullets":["a"]}]},
                             {"type":"projects","title":"Projects","visible":true,"items":[{"title":"Portal","start":"2025-01","current":true,"bullets":["Built **an** API"]}]}]}
                """);
        String t = ResumeText.from(data);
        assertTrue(t.startsWith("Riya Sharma\nriya@example.com"));
        assertTrue(t.contains("Languages: Java, SQL"));
        assertFalse(t.contains("Hidden"));
        assertTrue(t.contains("• Built an API"));
        assertTrue(t.contains("2025-01 - Present"));
    }
}
