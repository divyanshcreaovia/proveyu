package com.proveyu.student.prep.application;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.proveyu.shared.error.DomainException;
import lombok.RequiredArgsConstructor;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.*;

/**
 * A test written in Excel instead of JSON: one row per MCQ or written question. The sheet is turned into the same
 * test definition an uploaded JSON file has, so it goes through the same checks.
 */
@Component
@RequiredArgsConstructor
public class TestSpreadsheet {

    private static final List<String> COLUMNS = List.of("Section", "Type", "Question", "Option A", "Option B", "Option C", "Option D",
            "Option E", "Option F", "Correct option", "Marks", "Explanation / model answer");
    private static final int MAX_ROWS = 500;

    private final ObjectMapper json;

    public byte[] template() {
        try (Workbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            CellStyle bold = wb.createCellStyle();
            Font font = wb.createFont();
            font.setBold(true);
            bold.setFont(font);
            Sheet test = wb.createSheet("Test");
            String[][] about = {{"Title", "My class test 1"}, {"Duration in minutes (5-300)", "30"}, {"Description (optional)", ""}};
            for (int i = 0; i < about.length; i++) {
                Row r = test.createRow(i);
                r.createCell(0).setCellValue(about[i][0]);
                r.getCell(0).setCellStyle(bold);
                r.createCell(1).setCellValue(about[i][1]);
            }
            test.setColumnWidth(0, 32 * 256);
            test.setColumnWidth(1, 50 * 256);
            Sheet q = wb.createSheet("Questions");
            Row head = q.createRow(0);
            for (int i = 0; i < COLUMNS.size(); i++) {
                head.createCell(i).setCellValue(COLUMNS.get(i));
                head.getCell(i).setCellStyle(bold);
                q.setColumnWidth(i, (i == 2 || i == 11 ? 50 : 16) * 256);
            }
            String[][] examples = {
                    {"Aptitude", "MCQ", "What is 20% of 250?", "40", "50", "60", "70", "", "", "B", "1", "250 x 0.2 = 50"},
                    {"Aptitude", "WRITTEN", "Explain how you would estimate the speed of a train from the platform.", "", "", "", "", "", "", "", "5", "Time a known length."}};
            for (int i = 0; i < examples.length; i++) {
                Row r = q.createRow(i + 1);
                for (int c = 0; c < examples[i].length; c++) r.createCell(c).setCellValue(examples[i][c]);
            }
            q.createFreezePane(0, 1);
            wb.write(out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    /** The test definition as JSON text. */
    public String toJson(InputStream in) {
        try (Workbook wb = WorkbookFactory.create(in)) {
            DataFormatter f = new DataFormatter(Locale.ROOT);
            Sheet test = wb.getSheet("Test"), questions = wb.getSheet("Questions");
            if (test == null || questions == null) throw bad("Use the Excel template: it needs the sheets 'Test' and 'Questions'");
            if (questions.getLastRowNum() > MAX_ROWS) throw bad("At most " + MAX_ROWS + " questions in one test");
            Map<String, Object> doc = new LinkedHashMap<>();
            doc.put("title", cell(f, test.getRow(0), 1));
            String minutes = cell(f, test.getRow(1), 1);
            if (!minutes.matches("\\d{1,3}")) throw bad("Sheet 'Test': write the duration in minutes as a number");
            doc.put("durationMinutes", Integer.parseInt(minutes));
            doc.put("description", cell(f, test.getRow(2), 1));

            Map<String, List<Map<String, Object>>> sections = new LinkedHashMap<>();
            List<String> errors = new ArrayList<>();
            for (int i = 1; i <= questions.getLastRowNum(); i++) {
                Row row = questions.getRow(i);
                String text = cell(f, row, 2);
                if (text.isEmpty()) continue;
                String where = "Row " + (i + 1) + ": ";
                String type = cell(f, row, 1).toUpperCase(Locale.ROOT);
                if (type.isEmpty()) type = "MCQ";
                Map<String, Object> q = new LinkedHashMap<>();
                q.put("text", text);
                if (type.equals("MCQ")) {
                    q.put("type", "MCQ");
                    List<String> options = new ArrayList<>();
                    boolean gap = false;
                    for (int c = 3; c <= 8; c++) {
                        String o = cell(f, row, c);
                        if (o.isEmpty()) gap = true;
                        else if (gap) { errors.add(where + "fill the options from A without leaving a blank between them"); break; }
                        else options.add(o);
                    }
                    String correct = cell(f, row, 9).toUpperCase(Locale.ROOT);
                    int answer = correct.length() == 1 ? correct.charAt(0) - 'A' : -1;
                    if (answer < 0 || answer >= options.size()) errors.add(where + "'Correct option' must be the letter of a filled option (A, B, ...)");
                    q.put("options", options);
                    q.put("answer", answer);
                } else if (type.equals("WRITTEN") || type.equals("TEXT")) {
                    q.put("type", "TEXT");
                } else {
                    errors.add(where + "Type must be MCQ or WRITTEN");
                }
                String marks = cell(f, row, 10);
                if (!marks.isEmpty()) {
                    if (marks.matches("\\d{1,3}")) q.put("marks", Integer.parseInt(marks));
                    else errors.add(where + "Marks must be a whole number");
                }
                String explanation = cell(f, row, 11);
                if (!explanation.isEmpty()) q.put("explanation", explanation);
                String section = cell(f, row, 0);
                sections.computeIfAbsent(section.isEmpty() ? "Questions" : section, k -> new ArrayList<>()).add(q);
            }
            if (!errors.isEmpty()) {
                throw bad(String.join("; ", errors.subList(0, Math.min(errors.size(), 8)))
                        + (errors.size() > 8 ? " (+" + (errors.size() - 8) + " more)" : ""));
            }
            doc.put("sections", sections.entrySet().stream().map(e -> Map.of("name", e.getKey(), "questions", e.getValue())).toList());
            return json.writeValueAsString(doc);
        } catch (DomainException e) {
            throw e;
        } catch (Exception e) {
            throw bad("Could not read the Excel file. Use the template and save it as .xlsx");
        }
    }

    private static String cell(DataFormatter f, Row row, int i) {
        return row == null || row.getCell(i) == null ? "" : f.formatCellValue(row.getCell(i)).trim();
    }

    private static DomainException bad(String message) {
        return new DomainException(message, HttpStatus.BAD_REQUEST, "INVALID_TEST");
    }
}
