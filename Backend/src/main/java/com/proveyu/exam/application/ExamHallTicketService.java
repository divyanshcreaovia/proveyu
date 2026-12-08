package com.proveyu.exam.application;

import com.proveyu.exam.security.ExamContext;
import com.proveyu.shared.error.DomainException;
import lombok.RequiredArgsConstructor;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.text.Normalizer;
import java.time.DateTimeException;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * The hall ticket of a student for one published exam round: who they are and, for every paper, the date, time, lab and seat. The examination team prints
 * them for the whole round or for one department / section / student; a student downloads their own. Everything comes from the data already in the portal.
 */
@Service
@RequiredArgsConstructor
public class ExamHallTicketService {
    private static final int MAX_STUDENTS = 3000;
    private static final int ROWS_PER_PAGE = 10;

    private final JdbcTemplate jdbc;

    private record Line(String code, String subject, Instant start, Instant end, Integer minutes, String lab, Integer seat) {}
    private record Ticket(String roll, String name, String dept, int batch, String section, List<Line> lines) {}

    /** For the examination team: every student of the round (or the chosen department, section or student). */
    @Transactional(readOnly = true)
    public byte[] forRound(ExamContext ctx, UUID cycleId, UUID branchId, UUID sectionId, UUID studentId, String tz) {
        ctx.require(ctx.role().canRunExams() || ctx.role() == com.proveyu.exam.domain.ExamRole.HOD || ctx.role() == com.proveyu.exam.domain.ExamRole.DEAN, "You cannot print hall tickets");
        StringBuilder where = new StringBuilder(" and p.college_id = ?");
        List<Object> args = new ArrayList<>(List.of(cycleId.toString(), ctx.collegeId().toString()));
        if (!ctx.role().seesAllDepartments() && !ctx.departmentIds().isEmpty()) {
            where.append(" and st.branch_id in (").append(String.join(",", Collections.nCopies(ctx.departmentIds().size(), "?"))).append(")");
            ctx.departmentIds().forEach(d -> args.add(d.toString()));
        }
        if (branchId != null) { where.append(" and st.branch_id = ?"); args.add(branchId.toString()); }
        if (sectionId != null) { where.append(" and pr.section_id = ?"); args.add(sectionId.toString()); }
        if (studentId != null) { where.append(" and st.id = ?"); args.add(studentId.toString()); }
        return build(cycleId, where.toString(), args, ctx.collegeId(), true, tz);
    }

    /** For a student: their own papers of the round, with the seat once it has been told. */
    @Transactional(readOnly = true)
    public byte[] forStudent(UUID userId, UUID cycleId, String tz) {
        List<String> found = jdbc.query("select st.college_id from college_students st where st.user_id = ? and st.deleted_at is null limit 1", (rs, i) -> rs.getString(1), userId.toString());
        if (found.isEmpty()) throw new DomainException("Student not found", HttpStatus.NOT_FOUND, "NOT_FOUND");
        return build(cycleId, " and st.user_id = ? and p.college_id = ?", new ArrayList<>(List.of(cycleId.toString(), userId.toString(), found.get(0))), UUID.fromString(found.get(0)), false, tz);
    }

    private byte[] build(UUID cycleId, String where, List<Object> args, UUID collegeId, boolean staff, String tz) {
        ZoneId zone;
        try { zone = ZoneId.of(tz == null || tz.isBlank() ? "Asia/Kolkata" : tz); } catch (DateTimeException e) { zone = ZoneId.of("Asia/Kolkata"); }
        List<Map<String, Object>> cyc = jdbc.queryForList("select name, academic_year, status from campus_exam_cycles where id = ? and college_id = ?", cycleId.toString(), collegeId.toString());
        if (cyc.isEmpty()) throw new DomainException("Exam round not found", HttpStatus.NOT_FOUND, "NOT_FOUND");
        if (!"PUBLISHED".equals(cyc.get(0).get("status"))) throw new DomainException("Hall tickets are available once the exam round is published.", HttpStatus.CONFLICT, "NOT_PUBLISHED");
        String seatCond = staff ? "" : " and p.seats_sent_at is not null";
        Map<String, Ticket> tickets = new LinkedHashMap<>();
        jdbc.query("""
                select st.id, st.roll_number, concat(st.first_name,' ',coalesce(st.last_name,'')), b.code, st.batch_year, x.name,
                       s.code, s.name, p.starts_at, p.ends_at, t.duration_minutes, l.name, e.seat_no
                  from campus_exam_paper_students ps
                  join campus_exam_papers p on p.id = ps.paper_id and p.cycle_id = ?
                  join campus_exam_subjects s on s.id = p.subject_id
                  join college_students st on st.id = ps.student_id and st.deleted_at is null
                  join college_branches b on b.id = st.branch_id
                  left join campus_exam_student_profile pr on pr.student_id = st.id
                  left join campus_exam_sections x on x.id = pr.section_id
                  left join prep_tests t on t.id = p.test_id
                  left join campus_exam_seats e on e.paper_id = p.id and e.student_id = st.id""" + (staff ? "" : " and p.seats_sent_at is not null") + """

                  left join campus_exam_labs l on l.id = e.lab_id
                 where 1 = 1""" + where + " order by st.roll_number, p.starts_at, s.code",
                rs -> {
                    Ticket tk = tickets.computeIfAbsent(rs.getString(1), k -> {
                        try { return new Ticket(rs.getString(2), rs.getString(3).trim(), rs.getString(4), rs.getInt(5), rs.getString(6), new ArrayList<>()); }
                        catch (java.sql.SQLException ex) { throw new IllegalStateException(ex); }
                    });
                    tk.lines().add(new Line(rs.getString(7), rs.getString(8), rs.getTimestamp(9).toInstant(), rs.getTimestamp(10).toInstant(), (Integer) rs.getObject(11), rs.getString(12), (Integer) rs.getObject(13)));
                }, args.toArray());
        if (tickets.isEmpty()) throw new DomainException(staff ? "No student matches. Nothing to print." : "You have no exam in this round.", HttpStatus.NOT_FOUND, "NOTHING");
        if (tickets.size() > MAX_STUDENTS) throw new DomainException("That is " + tickets.size() + " hall tickets. Choose a department or section and print in parts.", HttpStatus.BAD_REQUEST, "TOO_MANY");
        String college = jdbc.query("select college_name from college_profiles where college_id = ?", rs -> rs.next() ? rs.getString(1) : "", collegeId.toString());
        try {
            return pdf(college, (String) cyc.get(0).get("name"), (String) cyc.get(0).get("academic_year"), new ArrayList<>(tickets.values()), zone, staff);
        } catch (IOException e) {
            throw new DomainException("Could not build the hall tickets", HttpStatus.INTERNAL_SERVER_ERROR, "PDF_FAILED");
        }
    }

    // ------------------------------------------------------------------ the PDF
    private static final float M = 40;
    private static final float[] NAVY = {0.09f, 0.20f, 0.38f};
    private static final float[] SOFT = {0.94f, 0.96f, 0.99f};
    private static final float[] LINE = {0.80f, 0.84f, 0.90f};
    private static final float[] GREY = {0.42f, 0.45f, 0.50f};

    private byte[] pdf(String college, String cycle, String year, List<Ticket> tickets, ZoneId zone, boolean staff) throws IOException {
        PDType1Font regular = new PDType1Font(Standard14Fonts.FontName.HELVETICA);
        PDType1Font bold = new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD);
        DateTimeFormatter date = DateTimeFormatter.ofPattern("EEE, d MMM yyyy", Locale.ENGLISH).withZone(zone);
        DateTimeFormatter time = DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH).withZone(zone);
        try (PDDocument doc = new PDDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            for (Ticket t : tickets) {
                int pages = Math.max(1, (t.lines().size() + ROWS_PER_PAGE - 1) / ROWS_PER_PAGE);
                for (int pg = 0; pg < pages; pg++) {
                    PDPage page = new PDPage(PDRectangle.A4);
                    doc.addPage(page);
                    float w = page.getMediaBox().getWidth(), h = page.getMediaBox().getHeight(), cw = w - 2 * M;
                    try (PDPageContentStream cs = new PDPageContentStream(doc, page)) {
                        // header band
                        rect(cs, 0, h - 92, w, 92, NAVY);
                        rect(cs, 0, h - 95, w, 3, new float[]{0.95f, 0.69f, 0.16f});
                        color(cs, 1, 1, 1);
                        text(cs, bold, 18, M, h - 40, fit(bold, 18, college, cw - 150));
                        text(cs, regular, 10.5f, M, h - 60, fit(regular, 10.5f, cycle + (year == null || year.isBlank() ? "" : "   |   " + year), cw - 150));
                        textRight(cs, bold, 20, w - M, h - 40, "HALL TICKET");
                        if (pages > 1) textRight(cs, regular, 9.5f, w - M, h - 60, "page " + (pg + 1) + " of " + pages);
                        color(cs, 0, 0, 0);

                        // student card with a box for the photo
                        float cardTop = h - 118, cardH = 90;
                        rect(cs, M, cardTop - cardH, cw, cardH, SOFT);
                        frame(cs, M, cardTop - cardH, cw, cardH, LINE);
                        float colB = M + 20 + 215;
                        field(cs, bold, regular, M + 16, cardTop - 24, "NAME", fit(bold, 11.5f, t.name(), 200));
                        field(cs, bold, regular, colB, cardTop - 24, "ROLL NUMBER", t.roll());
                        field(cs, bold, regular, M + 16, cardTop - 62, "DEPARTMENT", t.dept());
                        field(cs, bold, regular, colB, cardTop - 62, "BATCH / SECTION", t.batch() + (t.section() == null ? "" : "  /  " + t.section()));

                        // schedule table
                        float y = cardTop - cardH - 30;
                        text(cs, bold, 11, M, y + 8, "EXAM SCHEDULE");
                        y -= 10;
                        float[] x = {M + 10, M + 66, M + 226, M + 318, M + 424};
                        rect(cs, M, y - 8, cw, 24, NAVY);
                        color(cs, 1, 1, 1);
                        String[] head = {"Code", "Subject", "Date", "Time", "Lab / seat"};
                        for (int i = 0; i < head.length; i++) text(cs, bold, 9.5f, x[i], y, head[i]);
                        color(cs, 0, 0, 0);
                        y -= 8;
                        int from = pg * ROWS_PER_PAGE, to = Math.min(t.lines().size(), from + ROWS_PER_PAGE);
                        for (int i = from; i < to; i++) {
                            Line l = t.lines().get(i);
                            float rowTop = y;
                            if ((i - from) % 2 == 1) rect(cs, M, rowTop - 32, cw, 32, SOFT);
                            float ty = rowTop - 14;
                            text(cs, bold, 9.5f, x[0], ty, l.code());
                            text(cs, regular, 9.5f, x[1], ty, fit(regular, 9.5f, l.subject(), 146));
                            text(cs, regular, 9.5f, x[2], ty, date.format(l.start()));
                            text(cs, regular, 9.5f, x[3], ty, time.format(l.start()) + " - " + time.format(l.end()));
                            if (l.minutes() != null) { color(cs, GREY[0], GREY[1], GREY[2]); text(cs, regular, 8, x[3], ty - 11, l.minutes() + " min test"); color(cs, 0, 0, 0); }
                            if (l.lab() == null) { color(cs, GREY[0], GREY[1], GREY[2]); text(cs, regular, 9.5f, x[4], ty, "to be told"); color(cs, 0, 0, 0); }
                            else { text(cs, bold, 9.5f, x[4], ty, fit(bold, 9.5f, l.lab(), cw - 424 - 6)); if (l.seat() != null) text(cs, regular, 8.5f, x[4], ty - 11, "Seat " + l.seat()); }
                            cs.setStrokingColor(LINE[0], LINE[1], LINE[2]); cs.setLineWidth(0.5f);
                            cs.moveTo(M, rowTop - 32); cs.lineTo(M + cw, rowTop - 32); cs.stroke();
                            y -= 32;
                        }

                        // instructions
                        float boxH = 112, by = y - 24 - boxH;
                        rect(cs, M, by, cw, boxH, new float[]{1f, 0.97f, 0.89f});
                        rect(cs, M, by, 4, boxH, new float[]{0.95f, 0.69f, 0.16f});
                        text(cs, bold, 10.5f, M + 16, by + boxH - 20, "INSTRUCTIONS");
                        String[] rules = {
                                "Reach the lab at least 15 minutes before the exam starts and sit on the seat given above.",
                                "Sign in to the portal with your own account. Keep your college ID card with you.",
                                "Keep the camera and microphone allowed. Do not leave the exam screen or open other tabs.",
                                "Phones, notes and other devices are not allowed unless the paper says so.",
                                "Tell the invigilator at once if your system hangs or the network is lost."};
                        float ry = by + boxH - 38;
                        for (int i = 0; i < rules.length; i++) { text(cs, bold, 9, M + 16, ry, (i + 1) + "."); text(cs, regular, 9, M + 30, ry, rules[i]); ry -= 14; }

                        // signatures and footer
                        cs.setStrokingColor(LINE[0], LINE[1], LINE[2]); cs.setLineWidth(0.6f);
                        cs.moveTo(M, 56); cs.lineTo(w - M, 56); cs.stroke();
                        color(cs, GREY[0], GREY[1], GREY[2]);
                        text(cs, regular, 8.5f, M, 40, "This is a digital hall ticket. Show it on your phone or bring a printed copy to the lab.");
                        color(cs, 0, 0, 0);
                    }
                }
            }
            doc.save(out);
            return out.toByteArray();
        }
    }

    private static void color(PDPageContentStream cs, float r, float g, float b) throws IOException { cs.setNonStrokingColor(r, g, b); }

    private static void rect(PDPageContentStream cs, float x, float y, float w, float h, float[] c) throws IOException {
        cs.setNonStrokingColor(c[0], c[1], c[2]);
        cs.addRect(x, y, w, h);
        cs.fill();
        cs.setNonStrokingColor(0f, 0f, 0f);
    }

    private static void frame(PDPageContentStream cs, float x, float y, float w, float h, float[] c) throws IOException {
        cs.setStrokingColor(c[0], c[1], c[2]);
        cs.setLineWidth(0.8f);
        cs.addRect(x, y, w, h);
        cs.stroke();
    }

    private static void field(PDPageContentStream cs, PDType1Font bold, PDType1Font regular, float x, float y, String label, String value) throws IOException {
        cs.setNonStrokingColor(GREY[0], GREY[1], GREY[2]);
        text(cs, regular, 7.5f, x, y + 12, label);
        cs.setNonStrokingColor(0f, 0f, 0f);
        text(cs, bold, 11.5f, x, y - 3, fit(bold, 11.5f, value, 200));
    }

    private static float width(PDType1Font f, float size, String s) throws IOException { return f.getStringWidth(ascii(s)) / 1000f * size; }

    /** The text cut so that it fits in the given width. */
    private static String fit(PDType1Font f, float size, String s, float max) throws IOException {
        String a = ascii(s);
        if (width(f, size, a) <= max) return a;
        while (a.length() > 1 && width(f, size, a + "...") > max) a = a.substring(0, a.length() - 1);
        return a + "...";
    }

    private static void textRight(PDPageContentStream cs, PDType1Font f, float size, float xRight, float y, String s) throws IOException { text(cs, f, size, xRight - width(f, size, s), y, s); }

    private static String clip(String s, int n) { String a = ascii(s); return a.length() <= n ? a : a.substring(0, n - 1) + "."; }

    private static void text(PDPageContentStream cs, PDType1Font f, float size, float x, float y, String s) throws IOException {
        cs.beginText();
        cs.setFont(f, size);
        cs.newLineAtOffset(x, y);
        cs.showText(ascii(s));
        cs.endText();
    }

    /** The standard PDF fonts only draw Latin letters: accents are dropped and anything else becomes "?". */
    static String ascii(String s) {
        if (s == null) return "";
        String n = Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        StringBuilder b = new StringBuilder();
        for (char c : n.toCharArray()) b.append(c >= 32 && c < 127 ? c : (c == '–' || c == '—' ? '-' : '?'));
        return b.toString();
    }
}
