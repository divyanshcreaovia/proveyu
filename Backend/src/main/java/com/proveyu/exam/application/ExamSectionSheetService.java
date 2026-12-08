package com.proveyu.exam.application;

import com.proveyu.college.application.CollegeFileService;
import com.proveyu.exam.security.ExamContext;
import com.proveyu.shared.error.DomainException;
import lombok.RequiredArgsConstructor;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.apache.poi.ss.usermodel.*;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.*;

/**
 * Sets the section (and semester) of many students from one sheet: roll number, section, semester. The sheet is read and checked first (preview); only rows
 * that are right are saved, the others are listed with the reason. A blank section or semester leaves what the student has now. Nothing is created: the
 * section must already exist for the student's department and batch.
 */
@Service
@RequiredArgsConstructor
public class ExamSectionSheetService {
    private static final int MAX_ROWS = 10_000;
    public static final String TEMPLATE = "roll_number,section,semester\nCSE2027001,A,5\nCSE2027002,A,5\nCSE2027031,B,5\n";

    private final JdbcTemplate jdbc;
    private final CollegeFileService files;
    private final com.proveyu.college.application.AuditService audit;

    public record RowIssue(int row, String field, String message) {}
    public record Line(int row, String roll, String name, String department, int batchYear, String section, Integer semester) {}
    public record SheetResult(boolean dryRun, int totalRows, int validRows, int updated, int errorRows, List<RowIssue> errors, List<Line> preview) {}

    private record Raw(int row, String roll, String section, String semester) {}

    @Transactional
    public SheetResult run(ExamContext ctx, MultipartFile file, boolean dryRun) {
        ctx.require(ctx.role().canSetup(), "Only the examination head or coordinator can set sections and semesters");
        files.validate(file, CollegeFileService.SHEET_EXT);
        List<Raw> rows = read(file);
        if (rows.isEmpty()) throw new DomainException("The file has no rows", HttpStatus.BAD_REQUEST, "SHEET_EMPTY");
        if (rows.size() > MAX_ROWS) throw new DomainException("The file has more than " + MAX_ROWS + " rows. Split it and upload the parts.", HttpStatus.BAD_REQUEST, "SHEET_TOO_LARGE");

        String college = ctx.collegeId().toString();
        // sections of the college by department, batch and name (case does not matter)
        Map<String, String> sections = new HashMap<>();
        jdbc.query("select id, branch_id, batch_year, name from campus_exam_sections where college_id = ?",
                rs -> { sections.put(rs.getString(2) + "|" + rs.getInt(3) + "|" + rs.getString(4).trim().toLowerCase(Locale.ROOT), rs.getString(1)); }, college);
        // the students of the sheet, in chunks
        Map<String, Map<String, Object>> students = new HashMap<>();
        List<String> rolls = rows.stream().map(Raw::roll).filter(Objects::nonNull).distinct().toList();
        for (int i = 0; i < rolls.size(); i += 500) {
            List<String> chunk = rolls.subList(i, Math.min(rolls.size(), i + 500));
            List<Object> args = new ArrayList<>(List.of(college));
            args.addAll(chunk);
            jdbc.query("select s.id, s.roll_number, concat(s.first_name,' ',coalesce(s.last_name,'')) nm, s.branch_id, s.batch_year, b.code from college_students s join college_branches b on b.id = s.branch_id"
                            + " where s.college_id = ? and s.deleted_at is null and s.roll_number in (" + String.join(",", Collections.nCopies(chunk.size(), "?")) + ")",
                    rs -> {
                        Map<String, Object> m = new HashMap<>();
                        m.put("id", rs.getString(1)); m.put("name", rs.getString(3).trim()); m.put("branch", rs.getString(4)); m.put("batch", rs.getInt(5)); m.put("code", rs.getString(6));
                        students.put(rs.getString(2).toLowerCase(Locale.ROOT), m);
                    }, args.toArray());
        }

        List<RowIssue> errors = new ArrayList<>();
        List<Object[]> good = new ArrayList<>();      // student id, section id or null, semester or null
        List<Line> preview = new ArrayList<>();
        Map<String, Integer> seen = new HashMap<>();
        int valid = 0;
        for (Raw r : rows) {
            List<RowIssue> e = new ArrayList<>();
            if (r.roll() == null) { errors.add(new RowIssue(r.row(), "roll_number", "Required")); continue; }
            Integer dup = seen.putIfAbsent(r.roll().toLowerCase(Locale.ROOT), r.row());
            if (dup != null) { errors.add(new RowIssue(r.row(), "roll_number", "Same roll number as row " + dup)); continue; }
            Map<String, Object> st = students.get(r.roll().toLowerCase(Locale.ROOT));
            if (st == null) { errors.add(new RowIssue(r.row(), "roll_number", "No student with roll number " + r.roll())); continue; }
            if (!ctx.sees(UUID.fromString((String) st.get("branch")))) { errors.add(new RowIssue(r.row(), "roll_number", r.roll() + " is not in your department")); continue; }
            String sectionId = null;
            if (r.section() != null) {
                sectionId = sections.get(st.get("branch") + "|" + st.get("batch") + "|" + r.section().toLowerCase(Locale.ROOT));
                if (sectionId == null) e.add(new RowIssue(r.row(), "section", "There is no section '" + r.section() + "' for " + st.get("code") + " " + st.get("batch") + ". Create it on the Sections page first."));
            }
            Integer sem = null;
            if (r.semester() != null) {
                try { sem = Integer.parseInt(r.semester().replaceAll("\\.0+$", "")); } catch (NumberFormatException ex) { sem = null; }
                if (sem == null || sem < 1 || sem > 12) { e.add(new RowIssue(r.row(), "semester", "Semester must be a number from 1 to 12")); sem = null; }
            }
            if (r.section() == null && r.semester() == null) e.add(new RowIssue(r.row(), "section", "Give a section or a semester"));
            if (!e.isEmpty()) { errors.addAll(e); continue; }
            valid++;
            good.add(new Object[]{st.get("id"), sectionId, sem});
            if (preview.size() < 100) preview.add(new Line(r.row(), r.roll(), (String) st.get("name"), (String) st.get("code"), (Integer) st.get("batch"), r.section(), sem));
        }
        int updated = 0;
        if (!dryRun && !good.isEmpty()) {
            jdbc.batchUpdate("insert into campus_exam_student_profile (student_id, college_id) values (?, ?) on duplicate key update college_id = college_id",
                    good.stream().map(g -> new Object[]{g[0], college}).toList());
            jdbc.batchUpdate("update campus_exam_student_profile set section_id = coalesce(?, section_id), semester = coalesce(?, semester) where student_id = ? and college_id = ?",
                    good.stream().map(g -> new Object[]{g[1], g[2], g[0], college}).toList());
            updated = good.size();
            audit.log(ctx.collegeId(), ctx.userId(), ctx.fullName(), "EXAM_STUDENTS_MAPPED", "EXAM_STUDENT", null,
                    "Set section or semester for " + updated + " students from a sheet (" + errors.size() + " problems skipped)", null);
        }
        Set<Integer> bad = new HashSet<>();
        errors.forEach(x -> bad.add(x.row()));
        return new SheetResult(dryRun, rows.size(), valid, updated, bad.size(), errors.size() > 200 ? errors.subList(0, 200) : errors, preview);
    }

    // ------------------------------------------------------------------ reading
    private List<Raw> read(MultipartFile file) {
        String ext = CollegeFileService.extensionOf(file.getOriginalFilename());
        try (InputStream in = file.getInputStream()) {
            return ext.equals(".csv") ? readCsv(in) : readExcel(in);
        } catch (DomainException e) {
            throw e;
        } catch (IOException | RuntimeException e) {
            throw new DomainException("Could not read the file: " + e.getMessage(), HttpStatus.BAD_REQUEST, "SHEET_UNREADABLE");
        }
    }

    private static String header(String h) {
        String k = h == null ? "" : h.replace("﻿", "").trim().toLowerCase(Locale.ROOT).replaceAll("[\\s.-]+", "_");
        return switch (k) {
            case "roll", "roll_no", "rollno", "roll_number", "rollnumber", "roll_num" -> "roll";
            case "section", "section_name", "division", "div" -> "section";
            case "semester", "sem" -> "semester";
            default -> k;
        };
    }

    private static String blank(String s) { return s == null || s.isBlank() ? null : s.trim(); }

    private static void requireHeaders(Collection<String> headers) {
        if (!headers.contains("roll")) throw new DomainException("The first row must have a roll_number column (and section and/or semester). Download the template for the format.", HttpStatus.BAD_REQUEST, "SHEET_BAD_HEADER");
        if (!headers.contains("section") && !headers.contains("semester")) throw new DomainException("Add a section and/or a semester column next to roll_number.", HttpStatus.BAD_REQUEST, "SHEET_BAD_HEADER");
    }

    private List<Raw> readCsv(InputStream in) throws IOException {
        List<Raw> out = new ArrayList<>();
        try (CSVParser p = CSVFormat.DEFAULT.builder().setHeader().setSkipHeaderRecord(true).setIgnoreEmptyLines(true).setTrim(true).build().parse(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            Map<String, String> map = new HashMap<>();
            p.getHeaderNames().forEach(h -> map.putIfAbsent(header(h), h));
            requireHeaders(map.keySet());
            for (CSVRecord r : p) {
                String roll = cell(r, map.get("roll")), sec = cell(r, map.get("section")), sem = cell(r, map.get("semester"));
                if (roll != null || sec != null || sem != null) out.add(new Raw((int) r.getRecordNumber() + 1, roll, sec, sem));
            }
        }
        return out;
    }

    private static String cell(CSVRecord r, String name) { return name != null && r.isMapped(name) && r.isSet(name) ? blank(r.get(name)) : null; }

    private List<Raw> readExcel(InputStream in) throws IOException {
        List<Raw> out = new ArrayList<>();
        try (Workbook wb = WorkbookFactory.create(in)) {
            Sheet sheet = wb.getSheetAt(0);
            DataFormatter fmt = new DataFormatter(Locale.ROOT);
            Row head = sheet.getRow(sheet.getFirstRowNum());
            if (head == null) return out;
            Map<String, Integer> idx = new HashMap<>();
            for (Cell c : head) idx.putIfAbsent(header(fmt.formatCellValue(c)), c.getColumnIndex());
            requireHeaders(idx.keySet());
            for (int i = sheet.getFirstRowNum() + 1; i <= sheet.getLastRowNum(); i++) {
                Row row = sheet.getRow(i);
                if (row == null) continue;
                String roll = excel(row, idx.get("roll"), fmt), sec = excel(row, idx.get("section"), fmt), sem = excel(row, idx.get("semester"), fmt);
                if (roll != null || sec != null || sem != null) out.add(new Raw(i + 1, roll, sec, sem));
            }
        }
        return out;
    }

    private static String excel(Row row, Integer i, DataFormatter fmt) {
        if (i == null) return null;
        Cell c = row.getCell(i);
        return c == null ? null : blank(fmt.formatCellValue(c));
    }
}
