package com.proveyu.college.integration;

import com.fasterxml.jackson.databind.JsonNode;
import com.proveyu.support.IntegrationTestBase;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/** Actions on many records at once, and the placement cell's helpers: to-do list, follow-ups, mail settings, Excel tests, report pack. */
class CollegeBulkAndAddOnsIT extends IntegrationTestBase {

    private byte[] download(String url, String token) throws Exception {
        var res = mvc.perform(MockMvcRequestBuilders.get(url).header("Authorization", "Bearer " + token)).andReturn().getResponse();
        assertThat(res.getStatus()).isEqualTo(200);
        return res.getContentAsByteArray();
    }

    private static long todo(Resp r, String key) {
        for (JsonNode i : r.data().get("items")) if (i.get("key").asText().equals(key)) return i.get("count").asLong();
        return 0;
    }

    @Test
    void bulkActions() throws Exception {
        String tpo = registerCollege("bulk");
        String cse = addBranch(tpo, "CSE");
        List<String> students = new ArrayList<>();
        for (int i = 0; i < 6; i++) students.add(addStudent(tpo, cse, "B" + i + uid(), 8, 0).get("id").asText());

        // students: status (needs a reason), trash, restore; one that cannot change is reported, the rest go through
        Resp noReason = post("/api/v1/college/students/bulk", tpo, Map.of("studentIds", students, "action", "STATUS", "status", "DEBARRED"));
        assertThat(noReason.status()).isEqualTo(400);
        Resp debar = post("/api/v1/college/students/bulk", tpo, Map.of("studentIds", students, "action", "STATUS", "status", "DEBARRED", "reason", "test"));
        assertThat(debar.data().get("updated").asInt()).isEqualTo(6);
        post("/api/v1/college/students/bulk", tpo, Map.of("studentIds", students, "action", "STATUS", "status", "ACTIVE", "reason", "back"));
        post("/api/v1/college/students/bulk", tpo, Map.of("studentIds", students.subList(0, 1), "action", "DELETE"));
        Resp again = post("/api/v1/college/students/bulk", tpo, Map.of("studentIds", students.subList(0, 2), "action", "DELETE"));
        assertThat(again.data().get("updated").asInt()).isEqualTo(1);
        assertThat(again.data().get("skipped")).hasSize(1);
        assertThat(post("/api/v1/college/students/bulk", tpo, Map.of("studentIds", students.subList(0, 2), "action", "RESTORE"))
                .data().get("updated").asInt()).isEqualTo(2);

        // drive: override many, register, shortlist, schedule on two panels at once
        String company = post("/api/v1/college/companies", tpo, Map.of("name", "Bulk " + uid())).data().get("id").asText();
        String drive = post("/api/v1/college/drives", tpo, Map.of("companyId", company, "title", "Bulk drive", "roleTitle", "SDE",
                "driveType", "ON_CAMPUS", "ctcLpa", 6, "registrationDeadline", Instant.now().plus(2, ChronoUnit.DAYS).toString())).data().get("id").asText();
        post("/api/v1/college/drives/" + drive + "/status", tpo, Map.of("status", "PUBLISHED"));
        assertThat(post("/api/v1/college/drives/" + drive + "/overrides/bulk", tpo,
                Map.of("studentIds", students.subList(4, 6), "action", "EXCLUDE", "reason", "bulk exclude")).data().get("updated").asInt()).isEqualTo(2);
        post("/api/v1/college/drives/" + drive + "/applications", tpo, Map.of("studentIds", students.subList(0, 4)));
        List<String> apps = new ArrayList<>();
        get("/api/v1/college/drives/" + drive + "/applications", tpo).data().get("content").forEach(a -> apps.add(a.get("id").asText()));
        assertThat(apps).hasSize(4);

        Instant start = Instant.now().plus(2, ChronoUnit.DAYS);
        Resp rooms = post("/api/v1/college/interviews/bulk", tpo, Map.of("driveId", drive, "applicationIds", apps, "startAt", start.toString(),
                "durationMinutes", 20, "parallelPanels", 2, "room", "Only one"));
        assertThat(rooms.status()).isEqualTo(400);
        Resp scheduled = post("/api/v1/college/interviews/bulk", tpo, Map.of("driveId", drive, "applicationIds", apps, "startAt", start.toString(),
                "durationMinutes", 20, "gapMinutes", 0, "parallelPanels", 2, "room", "R1, R2"));
        assertThat(scheduled.data().get("created")).hasSize(4);
        Resp waiting = get("/api/v1/college/analytics/todo", tpo);
        assertThat(waiting.status()).isEqualTo(200);
        Set<String> panels = new HashSet<>(), times = new HashSet<>();
        List<String> slots = new ArrayList<>();
        scheduled.data().get("created").forEach(s -> {
            panels.add(s.get("panelName").asText() + "/" + s.get("room").asText());
            times.add(s.get("startsAt").asText());
            slots.add(s.get("id").asText());
        });
        assertThat(panels).containsExactlyInAnyOrder("Panel 1/R1", "Panel 2/R2");
        assertThat(times).as("two at a time").hasSize(2);

        assertThat(post("/api/v1/college/interviews/bulk-action", tpo, Map.of("slotIds", slots, "action", "REMIND")).data().get("updated").asInt()).isEqualTo(4);
        assertThat(post("/api/v1/college/interviews/bulk-action", tpo, Map.of("slotIds", slots.subList(0, 2), "action", "CANCELLED", "reason", "panel away"))
                .data().get("updated").asInt()).isEqualTo(2);
        Resp done = post("/api/v1/college/interviews/bulk-action", tpo, Map.of("slotIds", slots, "action", "COMPLETED"));
        assertThat(done.data().get("updated").asInt()).as("cancelled ones are left alone").isEqualTo(2);
        assertThat(done.data().get("skipped")).hasSize(2);

        // offers: many at once, then the same status for all of them
        post("/api/v1/college/offers/bulk", tpo, Map.of("driveId", drive, "studentIds", students.subList(0, 3), "roleTitle", "SDE", "ctcLpa", 6));
        List<String> offers = new ArrayList<>();
        get("/api/v1/college/offers?size=50", tpo).data().get("content").forEach(o -> offers.add(o.get("id").asText()));
        assertThat(offers).hasSize(3);
        assertThat(todo(get("/api/v1/college/analytics/todo", tpo), "offersWaiting")).isEqualTo(3);
        assertThat(post("/api/v1/college/offers/bulk-status", tpo, Map.of("offerIds", offers, "status", "ACCEPTED")).data().get("updated").asInt()).isEqualTo(3);
        Resp twice = post("/api/v1/college/offers/bulk-status", tpo, Map.of("offerIds", offers, "status", "ACCEPTED"));
        assertThat(twice.data().get("updated").asInt()).isZero();
        assertThat(twice.data().get("skipped")).hasSize(3);
        assertThat(todo(get("/api/v1/college/analytics/todo", tpo), "offersWaiting")).isZero();
    }

    @Test
    void helpersForThePlacementCell() throws Exception {
        String tpo = registerCollege("help");
        assertThat(get("/api/v1/college/analytics/todo", tpo).data().get("setup")).allSatisfy(s -> assertThat(s.get("done").asBoolean()).isFalse());
        String cse = addBranch(tpo, "CSE");
        addStudent(tpo, cse, "H" + uid(), 8, 0);
        assertThat(get("/api/v1/college/students?missingResume=true", tpo).data().get("totalElements").asInt()).isEqualTo(1);

        String company = post("/api/v1/college/companies", tpo, Map.of("name", "L&T " + uid())).data().get("id").asText();
        assertThat(put("/api/v1/college/companies/" + company + "/follow-up", tpo,
                Map.of("date", LocalDate.now().minusDays(1).toString(), "note", "Call HR")).status()).isEqualTo(200);
        assertThat(get("/api/v1/college/companies/" + company, tpo).data().toString()).contains("Call HR");
        Resp due = get("/api/v1/college/analytics/todo", tpo);
        assertThat(todo(due, "followUps")).isEqualTo(1);
        assertThat(due.data().get("items").toString()).as("names the company and links to it").contains("/college/companies?open=" + company, "L&T");
        put("/api/v1/college/companies/" + company + "/follow-up", tpo, Map.of());
        assertThat(todo(get("/api/v1/college/analytics/todo", tpo), "followUps")).isZero();

        assertThat(put("/api/v1/college/settings/mail", tpo, Map.of("fromName", "LTCE Placement Cell", "replyTo", "tpo@college.edu.in")).status()).isEqualTo(200);
        assertThat(get("/api/v1/college/settings/mail", tpo).data().get("fromName").asText()).isEqualTo("LTCE Placement Cell");
        assertThat(put("/api/v1/college/settings/mail", tpo, Map.of("fromName", "x\r\nBcc: a@b.c", "replyTo", "")).status()).isEqualTo(400);

        // the Excel template, as downloaded, uploads as a draft test; a wrong answer letter is explained by row
        byte[] template = download("/api/v1/college/prep/tests/excel-template", tpo);
        Resp up = call(MockMvcRequestBuilders.multipart("/api/v1/college/prep/tests/excel")
                .file(new MockMultipartFile("file", "t.xlsx", "application/octet-stream", template)), tpo, null);
        assertThat(up.status()).as(up.body().toString()).isEqualTo(200);
        assertThat(up.data().get("title").asText()).isEqualTo("My class test 1");
        Resp broken = call(MockMvcRequestBuilders.multipart("/api/v1/college/prep/tests/excel")
                .file(new MockMultipartFile("file", "t.xlsx", "application/octet-stream", withCorrectOption(template, "F"))), tpo, null);
        assertThat(broken.status()).isEqualTo(400);
        assertThat(broken.body().get("message").asText()).contains("Row 2");

        try (Workbook pack = WorkbookFactory.create(new ByteArrayInputStream(download("/api/v1/college/reports/pack", tpo)))) {
            assertThat(pack.getNumberOfSheets()).isEqualTo(5);
        }
    }

    private static byte[] withCorrectOption(byte[] xlsx, String letter) throws Exception {
        try (Workbook wb = WorkbookFactory.create(new ByteArrayInputStream(xlsx)); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet q = wb.getSheet("Questions");
            Row row = q.getRow(1);
            row.getCell(9).setCellValue(letter);
            wb.write(out);
            return out.toByteArray();
        }
    }
}
