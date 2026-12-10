package com.proveyu.student.resume.application;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** A resume whose bullets are drawn as graphics (so the text has no "•") and whose dates sit at the right of each title. */
class ResumeImporterTest {

    private static final String TEXT = """
            Asha Verma
            Backend Developer
            +91-9000000000 | asha.verma@example.com | Pune, India | Experience: 2 Years

              Profile summary

            Backend developer with two years of experience building REST services in Java and Spring Boot for large teams of users.

            Skills
            Java Spring Boot MySQL Docker

              Work Experience
              Backend Developer – Acme Tech Pvt. Ltd.                                                  Jun 2025 - Present

              Implemented caching for the reporting service, optimizing queries and connection handling to
              reduce response latency.
              Designed a queue to decouple and reliably process outbound email and notification delivery.

              Software Intern – Beta Labs Pvt. Ltd.                                                    Jan 2024 - May 2025

              Built internal tools for the support team to search tickets quickly and see the history of every customer.

              Projects
              Order Tracker                                                                             8 Months
              Developed a tracking service with role based access, caching and queues for order status alerts and delivery
              updates sent to customers.

              Education

            B.Tech | Information Technology                                                             2024
            Some Institute of Technology, Bhopal
            Grade - 8.5/10

              Achievements
              Achievements

            Won the first prize at the state level coding contest held for engineering students in 2023.

              Additional information

            Languages: English, Hindi
            """;

    private final JsonNode r = ResumeImporter.parse(TEXT, new ObjectMapper());

    private JsonNode section(String type) {
        for (JsonNode s : r.get("sections")) if (s.get("type").asText().equals(type)) return s;
        throw new AssertionError("no section " + type);
    }

    @Test void readsTheHeader() {
        JsonNode b = r.get("basics");
        assertThat(b.get("name").asText()).isEqualTo("Asha Verma");
        assertThat(b.get("headline").asText()).isEqualTo("Backend Developer");
        assertThat(b.get("email").asText()).isEqualTo("asha.verma@example.com");
        assertThat(b.get("phone").asText()).isEqualTo("+91-9000000000");
        assertThat(b.get("location").asText()).isEqualTo("Pune, India");
    }

    @Test void keepsTheSummary() {
        assertThat(section("summary").get("items").get(0).get("text").asText()).startsWith("Backend developer with two years");
    }

    @Test void splitsJobsWithTheirDatesAndJoinsWrappedBullets() {
        JsonNode jobs = section("experience").get("items");
        assertThat(jobs).hasSize(2);
        assertThat(jobs.get(0).get("title").asText()).isEqualTo("Backend Developer");
        assertThat(jobs.get(0).get("subtitle").asText()).isEqualTo("Acme Tech Pvt. Ltd.");
        assertThat(jobs.get(0).get("start").asText()).isEqualTo("Jun 2025");
        assertThat(jobs.get(0).get("current").asBoolean()).isTrue();
        assertThat(jobs.get(0).get("bullets")).hasSize(2);
        assertThat(jobs.get(0).get("bullets").get(0).asText()).endsWith("to reduce response latency.");
        assertThat(jobs.get(1).get("start").asText()).isEqualTo("Jan 2024");
        assertThat(jobs.get(1).get("end").asText()).isEqualTo("May 2025");
        assertThat(jobs.get(1).get("bullets")).hasSize(1);
    }

    @Test void readsProjectsEducationAndTheRest() {
        JsonNode p = section("projects").get("items").get(0);
        assertThat(p.get("title").asText()).isEqualTo("Order Tracker");
        assertThat(p.get("meta").asText()).isEqualTo("8 Months");
        assertThat(p.get("bullets")).hasSize(1);
        JsonNode e = section("education").get("items").get(0);
        assertThat(e.get("subtitle").asText()).startsWith("Some Institute");
        assertThat(e.get("end").asText()).isEqualTo("2024");
        assertThat(e.get("bullets").get(0).asText()).isEqualTo("Grade - 8.5/10");
        assertThat(section("achievements").get("items")).hasSize(1);
        assertThat(section("custom").get("items").get(0).get("title").asText()).startsWith("Languages:");
    }

    /** Company line above the role and the dates, no blank line between jobs, "+91 98200 11223" phone, and "Languages" used as a skills label. */
    private static final String OTHER = """
            Neha Kulkarni
            Java Backend Engineer | Pune, India
            +91 98200 11223
            neha@example.com

            EXPERIENCE
            Orbit Systems Pvt. Ltd., Pune
            Senior Engineer Mar 2023 - Present
            Redesigned the order pipeline using Kafka and Spring Boot, cutting processing time from twelve seconds to three.
            Led a team of four engineers to migrate three modules to microservices without any downtime during the cutover.
            Lumen Technologies, Mumbai
            Engineer Jul 2021 - Feb 2023
            Built billing APIs serving twenty five thousand monthly users with very high uptime across all regions.

            SKILLS
            Languages
            Java, Python, SQL
            Tools
            Docker, Git

            LANGUAGES
            English, Hindi
            """;

    @Test void handlesOtherLayouts() {
        JsonNode o = ResumeImporter.parse(OTHER, new ObjectMapper());
        assertThat(o.get("basics").get("phone").asText()).isEqualTo("+91 98200 11223");
        assertThat(o.get("basics").get("headline").asText()).isEqualTo("Java Backend Engineer");
        assertThat(o.get("basics").get("location").asText()).isEqualTo("Pune, India");
        JsonNode jobs = null, skills = null;
        for (JsonNode s : o.get("sections")) { if (s.get("type").asText().equals("experience")) jobs = s.get("items"); if (s.get("type").asText().equals("skills")) skills = s.get("items"); }
        assertThat(jobs).hasSize(2);
        assertThat(jobs.get(0).get("title").asText()).isEqualTo("Senior Engineer");
        assertThat(jobs.get(0).get("subtitle").asText()).isEqualTo("Orbit Systems Pvt. Ltd., Pune");
        assertThat(jobs.get(0).get("bullets")).hasSize(2);
        assertThat(jobs.get(1).get("title").asText()).isEqualTo("Engineer");
        assertThat(skills.get(0).get("text").asText()).contains("Java").contains("Docker");
    }
}
