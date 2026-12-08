package com.proveyu.exam.application;

import com.proveyu.exam.domain.ExamRole;
import com.proveyu.exam.security.ExamContext;
import com.proveyu.shared.error.DomainException;
import lombok.RequiredArgsConstructor;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.text.Normalizer;
import java.util.*;

/**
 * The whole result of an exam round in one sheet (Excel or PDF): a row for each student, a column for each subject (marks, or AB when the student did not write it),
 * and the total. Staff only: the head and the coordinators see everything, the dean and a head of department the departments they have.
 */
@Service
@RequiredArgsConstructor
public class ExamResultSheetService {
    private static final int MAX_STUDENTS = 5000;
    private final JdbcTemplate jdbc;

    private record Subject(UUID paperId, String code, String name) {}
    private record Row(UUID studentId, String roll, String name, String dept, int batch, String section, Map<UUID, String> marks, BigDecimal total) {}
    private record Sheet(String college, String cycle, List<Subject> subjects, List<Row> rows) {}

    @Transactional(readOnly = true)
    public byte[] excel(ExamContext ctx, UUID cycleId, UUID branchId) {
        Sheet s = load(ctx, cycleId, branchId);
        try (XSSFWorkbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet0 ws = new Sheet0(wb.createSheet("Result"));
            CellStyle bold = wb.createCellStyle(); Font f = wb.createFont(); f.setBold(true); bold.setFont(f);
            org.apache.poi.ss.usermodel.Row title = ws.sheet.createRow(0); title.createCell(0).setCellValue(s.college() + " - " + s.cycle()); title.getCell(0).setCellStyle(bold);
            org.apache.poi.ss.usermodel.Row head = ws.sheet.createRow(2);
            List<String> cols = new ArrayList<>(List.of("Roll number", "Name", "Department", "Batch", "Section"));
            s.subjects().forEach(x -> cols.add(x.code()));
            cols.add("Total");
            for (int i = 0; i < cols.size(); i++) { head.createCell(i).setCellValue(cols.get(i)); head.getCell(i).setCellStyle(bold); }
            int r = 3;
            for (Row row : s.rows()) {
                org.apache.poi.ss.usermodel.Row x = ws.sheet.createRow(r++);
                x.createCell(0).setCellValue(row.roll()); x.createCell(1).setCellValue(row.name()); x.createCell(2).setCellValue(row.dept()); x.createCell(3).setCellValue(row.batch());
                x.createCell(4).setCellValue(row.section() == null ? "" : row.section());
                int c = 5;
                for (Subject sub : s.subjects()) {
                    String m = row.marks().get(sub.paperId());
                    if (m == null) x.createCell(c++).setCellValue("");
                    else if (m.equals("AB") || m.equals("-")) x.createCell(c++).setCellValue(m);
                    else x.createCell(c++).setCellValue(Double.parseDouble(m));
                }
                x.createCell(c).setCellValue(row.total().doubleValue());
            }
            for (int i = 0; i < cols.size(); i++) ws.sheet.autoSizeColumn(i);
            wb.write(out);
            return out.toByteArray();
        } catch (IOException e) { throw new DomainException("The sheet could not be made", HttpStatus.INTERNAL_SERVER_ERROR, "SHEET_FAILED"); }
    }

    private record Sheet0(org.apache.poi.ss.usermodel.Sheet sheet) {}

    @Transactional(readOnly = true)
    public byte[] pdf(ExamContext ctx, UUID cycleId, UUID branchId) {
        Sheet s = load(ctx, cycleId, branchId);
        if (s.subjects().size() > 10) throw new DomainException("This round has too many subjects for one PDF page width. Download the Excel sheet instead", HttpStatus.CONFLICT, "TOO_WIDE");
        PDType1Font font = new PDType1Font(Standard14Fonts.FontName.HELVETICA), bold = new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD);
        PDRectangle size = new PDRectangle(PDRectangle.A4.getHeight(), PDRectangle.A4.getWidth());
        float margin = 28, rowH = 15; int perPage = (int) ((size.getHeight() - 2 * margin - 40) / rowH) - 1;
        try (PDDocument doc = new PDDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            int idx = 0, page = 0;
            do {
                PDPage p = new PDPage(size); doc.addPage(p);
                try (PDPageContentStream cs = new PDPageContentStream(doc, p)) {
                    float y = size.getHeight() - margin;
                    text(cs, bold, 11, margin, y, ascii(s.college() + " - " + s.cycle()));
                    y -= 22;
                    float nameW = 140, rollW = 80, deptW = 55, secW = 40, totW = 45;
                    float subW = (size.getWidth() - 2 * margin - nameW - rollW - deptW - secW - totW) / Math.max(1, s.subjects().size());
                    List<String> heads = new ArrayList<>(List.of("Roll no.", "Name", "Dept", "Sec")); s.subjects().forEach(x -> heads.add(x.code())); heads.add("Total");
                    float[] w = new float[heads.size()]; w[0] = rollW; w[1] = nameW; w[2] = deptW; w[3] = secW; for (int i = 0; i < s.subjects().size(); i++) w[4 + i] = subW; w[w.length - 1] = totW;
                    line(cs, bold, 8, margin, y, w, heads);
                    y -= rowH;
                    for (int n = 0; n < perPage && idx < s.rows().size(); n++, idx++) {
                        Row row = s.rows().get(idx);
                        List<String> cells = new ArrayList<>(List.of(row.roll(), row.name(), row.dept(), row.section() == null ? "" : row.section()));
                        for (Subject sub : s.subjects()) cells.add(row.marks().getOrDefault(sub.paperId(), ""));
                        cells.add(row.total().stripTrailingZeros().toPlainString());
                        line(cs, font, 8, margin, y, w, cells);
                        y -= rowH;
                    }
                    text(cs, font, 7, size.getWidth() - margin - 40, margin - 12, "Page " + (++page));
                }
            } while (idx < s.rows().size());
            doc.save(out);
            return out.toByteArray();
        } catch (IOException e) { throw new DomainException("The sheet could not be made", HttpStatus.INTERNAL_SERVER_ERROR, "SHEET_FAILED"); }
    }

    private void line(PDPageContentStream cs, PDType1Font f, float size, float x, float y, float[] w, List<String> cells) throws IOException {
        float cx = x;
        for (int i = 0; i < cells.size(); i++) { text(cs, f, size, cx, y, fit(ascii(cells.get(i)), f, size, w[i] - 4)); cx += w[i]; }
    }

    private void text(PDPageContentStream cs, PDType1Font f, float size, float x, float y, String t) throws IOException {
        cs.beginText(); cs.setFont(f, size); cs.newLineAtOffset(x, y); cs.showText(t); cs.endText();
    }

    private String fit(String t, PDType1Font f, float size, float width) throws IOException {
        while (t.length() > 1 && f.getStringWidth(t) / 1000 * size > width) t = t.substring(0, t.length() - 1);
        return t;
    }

    private static String ascii(String s) {
        String n = Normalizer.normalize(s == null ? "" : s, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        StringBuilder b = new StringBuilder();
        for (char c : n.toCharArray()) b.append(c >= 32 && c < 127 ? c : '?');
        return b.toString();
    }

    private Sheet load(ExamContext ctx, UUID cycleId, UUID branchId) {
        ctx.require(ctx.role() == ExamRole.EXAM_HEAD || ctx.role() == ExamRole.EXAM_COORDINATOR || ctx.role() == ExamRole.DEAN || ctx.role() == ExamRole.HOD, "You cannot download the result sheet");
        List<String> cyc = jdbc.queryForList("select name from campus_exam_cycles where id = ? and college_id = ? and status <> 'DRAFT'", String.class, cycleId.toString(), ctx.collegeId().toString());
        if (cyc.isEmpty()) throw new DomainException("Publish the round first", HttpStatus.NOT_FOUND, "NOT_FOUND");
        List<Subject> subjects = jdbc.query("select p.id, sub.code, sub.name from campus_exam_papers p join campus_exam_subjects sub on sub.id = p.subject_id where p.cycle_id = ? and p.college_id = ? order by p.starts_at, sub.code",
                (rs, i) -> new Subject(UUID.fromString(rs.getString(1)), rs.getString(2), rs.getString(3)), cycleId.toString(), ctx.collegeId().toString());
        StringBuilder where = new StringBuilder();
        List<Object> args = new ArrayList<>(List.of(cycleId.toString(), ctx.collegeId().toString()));
        if (!ctx.role().seesAllDepartments() && !ctx.departmentIds().isEmpty()) {
            where.append(" and st.branch_id in (").append(String.join(",", Collections.nCopies(ctx.departmentIds().size(), "?"))).append(")");
            ctx.departmentIds().forEach(d -> args.add(d.toString()));
        }
        if (branchId != null) { where.append(" and st.branch_id = ?"); args.add(branchId.toString()); }
        // one line per student and paper: the best submitted score, or AB when there is none
        List<Object[]> raw = jdbc.query("""
                select st.id, st.roll_number, st.first_name, st.last_name, b.code, st.batch_year, sec.name, ps.paper_id, max(a.score), count(a.submitted_at), count(a.id)
                  from campus_exam_paper_students ps join campus_exam_papers p on p.id = ps.paper_id join college_students st on st.id = ps.student_id
                  join college_branches b on b.id = st.branch_id
                  left join campus_exam_student_profile pr on pr.student_id = st.id left join campus_exam_sections sec on sec.id = pr.section_id
                  left join prep_attempts a on a.test_id = p.test_id and a.user_id = st.user_id and a.submitted_at is not null
                 where p.cycle_id = ? and p.college_id = ?""" + where + " group by st.id, st.roll_number, st.first_name, st.last_name, b.code, st.batch_year, sec.name, ps.paper_id order by b.code, st.batch_year, st.roll_number",
                (rs, i) -> new Object[]{rs.getString(1), rs.getString(2), rs.getString(3), rs.getString(4), rs.getString(5), rs.getInt(6), rs.getString(7), rs.getString(8), rs.getBigDecimal(9), rs.getInt(10)}, args.toArray());
        Map<String, Row> rows = new LinkedHashMap<>();
        Map<String, BigDecimal> totals = new HashMap<>();
        for (Object[] o : raw) {
            String id = (String) o[0];
            Row row = rows.computeIfAbsent(id, k -> new Row(UUID.fromString(id), (String) o[1], ((String) o[2] + " " + (o[3] == null ? "" : o[3])).trim(), (String) o[4], (Integer) o[5], (String) o[6], new HashMap<>(), BigDecimal.ZERO));
            int submitted = (Integer) o[9];
            BigDecimal score = (BigDecimal) o[8];
            row.marks().put(UUID.fromString((String) o[7]), submitted == 0 || score == null ? "AB" : score.stripTrailingZeros().toPlainString());
            if (submitted > 0 && score != null) totals.merge(id, score, BigDecimal::add);
        }
        if (rows.size() > MAX_STUDENTS) throw new DomainException("Too many students for one sheet. Choose a department", HttpStatus.CONFLICT, "TOO_MANY");
        List<Row> out = rows.values().stream().map(r -> new Row(r.studentId(), r.roll(), r.name(), r.dept(), r.batch(), r.section(), r.marks(), totals.getOrDefault(r.studentId().toString(), BigDecimal.ZERO))).toList();
        String college = ctx.collegeName() == null ? "" : ctx.collegeName();
        return new Sheet(college, cyc.get(0), subjects, out);
    }
}
