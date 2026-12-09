package com.proveyu.cxo.application;

import com.proveyu.cxo.domain.CxoModel.Dimension;
import com.proveyu.cxo.domain.CxoModel.WidgetData;
import com.proveyu.cxo.domain.CxoModel.WidgetSpec;
import com.proveyu.cxo.domain.CxoModel.WidgetType;
import com.proveyu.support.IntegrationTestBase;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.TreeMap;
import java.util.UUID;
import java.util.function.Consumer;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Does one college ever see another's numbers, for EVERY metric, split, batch and branch filter and every student list?
 * <p>
 * College ALPHA has small hand-made data with known answers in every table the metrics read (interviews, announcements, off-campus,
 * proctoring, mock tests, AI interviews, Code ground, documents...). Other colleges (BRAVO with a lot of random data that uses the same
 * branch codes, CHARLIE with odd data: no branches, no genders, no CGPA, offers without a package; DELTA with nothing at all) are added
 * around it. Every number ALPHA gets, and every list of its students, must be exactly the same before and after the others exist.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class CxoIsolationIT extends IntegrationTestBase {

    @Autowired JdbcTemplate jdbc;
    @Autowired MetricCatalog catalog;
    @Autowired QueryEngine engine;

    UUID alpha, bravo, charlie, delta, echo;
    Map<String, String> alphaBefore, bravoBefore;

    // ------------------------------------------------------------------ seeding

    UUID newCollege() throws Exception {
        List<String> before = jdbc.queryForList("select college_id from college_profiles", String.class);
        registerCollege("iso");
        List<String> after = jdbc.queryForList("select college_id from college_profiles", String.class);
        after.removeAll(before);
        UUID id = UUID.fromString(after.get(0));
        for (String t : List.of("college_branches", "college_batches", "college_tiers")) jdbc.update("delete from " + t + " where college_id = ?", id.toString());
        return id;
    }

    void seed(Consumer<JdbcTemplate> body) {
        jdbc.execute((org.springframework.jdbc.core.ConnectionCallback<Void>) conn -> {
            JdbcTemplate t = new JdbcTemplate(new SingleConnectionDataSource(conn, true));
            t.execute("SET FOREIGN_KEY_CHECKS=0");
            body.accept(t);
            t.execute("SET FOREIGN_KEY_CHECKS=1");
            return null;
        });
    }

    static String id() { return UUID.randomUUID().toString(); }

    String branch(JdbcTemplate t, UUID col, String code) {
        List<String> have = t.queryForList("select id from college_branches where college_id = ? and code = ?", String.class, col.toString(), code);
        if (!have.isEmpty()) return have.get(0);
        String id = id();
        t.update("insert into college_branches (id, college_id, code, name) values (?,?,?,?)", id, col.toString(), code, code + " dept");
        return id;
    }

    String student(JdbcTemplate t, UUID col, String tag, int n, String branch, String gender, Double cgpa, String status, int batch, String userId, boolean deleted) {
        String id = id();
        t.update("insert into college_students (id, college_id, user_id, roll_number, first_name, last_name, email, gender, branch_id, batch_year, cgpa, status, deleted_at)"
                        + " values (?,?,?,?,?,?,?,?,?,?,?,?,?)", id, col.toString(), userId, tag + "-" + n, tag + "Name" + n, "Last", tag + n + "@iso.test", gender, branch, batch, cgpa,
                status, deleted ? java.sql.Timestamp.valueOf("2026-01-01 00:00:00") : null);
        return id;
    }

    String company(JdbcTemplate t, UUID col, String name, boolean deleted) {
        String id = id();
        t.update("insert into college_companies (id, college_id, name, deleted_at) values (?,?,?,?)", id, col.toString(), name, deleted ? java.sql.Timestamp.valueOf("2026-01-01 00:00:00") : null);
        return id;
    }

    void offer(JdbcTemplate t, UUID col, String student, String company, String status, Double ctc, String date) {
        t.update("insert into college_offers (id, college_id, student_id, company_id, role_title, ctc_lpa, status, offer_date) values (?,?,?,?,?,?,?,?)", id(), col.toString(), student, company,
                "SDE", ctc == null ? 0 : ctc, status, date);
    }

    // ALPHA: small, hand-made, every answer known -------------------------------------------------------------------------------------------
    String s1, s2, s3, s4, s5, s6;

    void seedAlpha() {
        String c = alpha.toString();
        seed(t -> {
            String comp = branch(t, alpha, "COMP"), it = branch(t, alpha, "IT");
            t.update("insert into college_batches (id, college_id, grad_year, label) values (?,?,?,?)", id(), c, 2025, "2025");
            t.update("insert into college_batches (id, college_id, grad_year, label) values (?,?,?,?)", id(), c, 2026, "2026");
            s1 = student(t, alpha, "ALPHA", 1, comp, "F", 9.1, "ACTIVE", 2025, "u-a1", false);
            s2 = student(t, alpha, "ALPHA", 2, comp, "male", 7.5, "PLACED", 2025, "u-a2", false);
            s3 = student(t, alpha, "ALPHA", 3, it, "Female", 6.5, "ACTIVE", 2026, "u-a3", false);
            s4 = student(t, alpha, "ALPHA", 4, it, null, null, "DEBARRED", 2026, "u-a4", false);
            s5 = student(t, alpha, "ALPHA", 5, null, " M ", 8.0, "OPTED_OUT", 2026, "u-a5", false);
            s6 = student(t, alpha, "ALPHA", 6, comp, "Male", 5.5, "ACTIVE", 2026, "u-a6", true); // deleted: counted nowhere
            String acme = company(t, alpha, "ALPHA Acme", false);
            offer(t, alpha, s2, acme, "ACCEPTED", 10.0, "2025-09-10");
            offer(t, alpha, s1, acme, "JOINED", 6.0, "2025-10-02");
            offer(t, alpha, s3, acme, "OFFERED", 8.0, "2026-02-01");
            // interviews: 4 slots (one status each, one repeated)
            for (String[] sl : new String[][]{{"SCHEDULED", "2026-03-01 10:00:00"}, {"COMPLETED", "2026-03-02 10:00:00"}, {"COMPLETED", "2026-04-02 10:00:00"}, {"CANCELLED", "2026-04-03 10:00:00"}}) {
                t.update("insert into college_interview_slots (id, college_id, drive_id, application_id, starts_at, ends_at, status) values (?,?,?,?,?,?,?)", id(), c, id(), id(), sl[1],
                        sl[1].replace("10:00", "11:00"), sl[0]);
            }
            // announcements: 2, with 5 reachable recipients (3 read) and one deleted student's row that must not count
            String an1 = id(), an2 = id();
            t.update("insert into college_announcements (id, college_id, title, body, created_at) values (?,?,?,?,?)", an1, c, "ALPHA notice one", "b", "2026-01-05 09:00:00");
            t.update("insert into college_announcements (id, college_id, title, body, created_at) values (?,?,?,?,?)", an2, c, "ALPHA notice two", "b", "2026-02-10 09:00:00");
            String[][] rec = {{an1, s1, "r"}, {an1, s2, "u"}, {an1, s3, "r"}, {an2, s1, "u"}, {an2, s4, "r"}, {an2, s6, "r"}};
            for (String[] r : rec) t.update("insert into college_announcement_recipients (id, college_id, announcement_id, student_id, read_at) values (?,?,?,?,?)", id(), c, r[0], r[1],
                    r[2].equals("r") ? "2026-02-11 09:00:00" : null);
            // off-campus: 3 applied (2 + 1), one not applied (applied_at null), one from the deleted student
            String j1 = id(), j2 = id();
            for (Object[] j : new Object[][]{{j1, "ALPHA Corp", "Dev"}, {j2, "ALPHA Soft", "QA"}})
                t.update("insert into off_campus_jobs (id, company_name, role_title, job_type, work_mode, apply_url) values (?,?,?,?,?,?)", j[0], j[1], j[2], "FULL_TIME", "ONSITE", "http://x");
            String[][] oc = {{j1, s1, "u-a1", "APPLIED", "2026-03-01 10:00:00"}, {j1, s2, "u-a2", "INTERVIEW", "2026-03-02 10:00:00"}, {j2, s3, "u-a3", "APPLIED", "2026-03-03 10:00:00"},
                    {j2, s4, "u-a4", "APPLIED", null}, {j2, s6, "u-a6", "APPLIED", "2026-03-04 10:00:00"}};
            for (String[] a : oc) t.update("insert into off_campus_applications (id, job_id, student_id, user_id, college_id, status, applied_at) values (?,?,?,?,?,?,?)", id(), a[0], a[1], a[2], c, a[3], a[4]);
            // tests: attempts of s1 (40/50) and s2 (30/60) submitted, s3 not submitted, deleted s6 submitted
            String test = id();
            t.update("insert into prep_tests (id, college_id, title, duration_minutes, definition_json) values (?,?,?,?,?)", test, c, "ALPHA Aptitude", 30, "{}");
            String a1 = id(), a2 = id(), a3 = id(), a4 = id();
            Object[][] at = {{a1, "u-a1", "2026-03-05 10:00:00", 40, 50}, {a2, "u-a2", "2026-03-06 10:00:00", 30, 60}, {a3, "u-a3", null, null, 0}, {a4, "u-a6", "2026-03-07 10:00:00", 50, 50}};
            for (Object[] a : at) t.update("insert into prep_attempts (id, test_id, user_id, started_at, deadline_at, submitted_at, score, max_score) values (?,?,?,?,?,?,?,?)", a[0], test, a[1],
                    "2026-03-05 09:00:00", "2026-03-05 11:00:00", a[2], a[3], a[4]);
            Object[][] ev = {{a1, "u-a1", "TAB_SWITCH"}, {a1, "u-a1", "TAB_SWITCH"}, {a1, "u-a1", "NO_FACE"}, {a2, "u-a2", "TAB_SWITCH"}, {a3, "u-a3", "LOOKING_AWAY"}, {a4, "u-a6", "TAB_SWITCH"}};
            int seq = 0;
            for (Object[] e : ev) t.update("insert into prep_proctor_events (id, attempt_id, user_id, kind, seq, occurred_at) values (?,?,?,?,?,?)", id(), e[0], e[1], e[2], ++seq, "2026-03-05 09:30:00");
            // AI interviews: 3 of non-deleted students (two with a report), one of the deleted student
            String[][] ai = {{s1, "u-a1", "HARD", "70"}, {s2, "u-a2", "EASY", "90"}, {s3, "u-a3", "HARD", null}, {s6, "u-a6", "EASY", "99"}};
            for (String[] x : ai) {
                String sid = id();
                t.update("insert into ai_interview_sessions (id, college_id, student_id, user_id, interview_type, difficulty, role_title, status, planned_questions, credit_source, consent_at, started_at)"
                        + " values (?,?,?,?,?,?,?,?,?,?,?,?)", sid, c, x[0], x[1], "TECHNICAL", x[2], "SDE", "COMPLETED", 5, "FREE", "2026-03-05 09:00:00", "2026-03-05 09:00:00");
                if (x[3] != null) t.update("insert into ai_interview_reports (id, session_id, overall_score, recommendation, model) values (?,?,?,?,?)", id(), sid, x[3], "READY", "m");
            }
            // Code ground: u-a1 three submissions (2 accepted), u-a2 one wrong, u-a3 one accepted, deleted student's one accepted
            Object[][] cg = {{"u-a1", "python", "ACCEPTED", "2026-03-01 12:00:00"}, {"u-a1", "java", "WRONG_ANSWER", "2026-03-02 12:00:00"}, {"u-a1", "python", "ACCEPTED", "2026-03-03 12:00:00"},
                    {"u-a2", "cpp", "WRONG_ANSWER", "2026-03-04 12:00:00"}, {"u-a3", "python", "ACCEPTED", "2026-03-05 12:00:00"}, {"u-a6", "python", "ACCEPTED", "2026-03-06 12:00:00"}};
            for (Object[] x : cg) t.update("insert into code_ground_submissions (user_id, problem_key, language, code, verdict, passed_count, total_count, created_at) values (?,?,?,?,?,?,?,?)", x[0], "p1",
                    x[1], "code", x[2], 1, 1, x[3]);
            Object[][] pr = {{"u-a1", "PROBLEM", "p1", "2026-03-01 12:00:00"}, {"u-a1", "PROBLEM", "p2", "2026-03-03 12:00:00"}, {"u-a2", "PROBLEM", "p1", "2026-03-04 12:00:00"},
                    {"u-a3", "PROBLEM", "p1", null}, {"u-a1", "GUIDE", "g1", "2026-03-01 12:00:00"}, {"u-a6", "PROBLEM", "p1", "2026-03-06 12:00:00"}};
            for (Object[] x : pr) t.update("insert into code_ground_progress (user_id, item_type, item_key, done_at) values (?,?,?,?)", x[0], x[1], x[2], x[3]);
            // documents
            Object[][] docs = {{s1, "RESUME", "VERIFIED"}, {s1, "MARKSHEET_10", "PENDING"}, {s2, "RESUME", "PENDING"}, {s6, "RESUME", "VERIFIED"}};
            for (Object[] d : docs) t.update("insert into college_student_documents (id, college_id, student_id, doc_type, file_id, verification_status) values (?,?,?,?,?,?)", id(), c, d[0], d[1], id(), d[2]);
            seedAlphaExam(t, c, comp, it, test);
        });
    }

    /**
     * ALPHA's campus examination data (V56-V63), hand-made so every answer is known (see alphaExamNumbersAreExactlyWhatWeSeeded). Users u-a1..u-a6
     * are s1..s6; s6 is deleted and must never be counted.
     */
    void seedAlphaExam(JdbcTemplate t, String c, String comp, String it, String test) {
        String cy1 = id(), cy2 = id(), sj1 = id(), sj2 = id(), sj3 = id(), sj4 = id();
        t.update("insert into campus_exam_cycles (id, college_id, name, kind, academic_year, status, created_at) values (?,?,?,?,?,?,?)", cy1, c, "ALPHA Sessional 1", "SESSIONAL_1", "2025-2026", "PUBLISHED", "2026-01-10 10:00:00");
        t.update("insert into campus_exam_cycles (id, college_id, name, kind, academic_year, status, created_at) values (?,?,?,?,?,?,?)", cy2, c, "ALPHA End Sem", "END_SEMESTER", "2025-2026", "DRAFT", "2026-02-10 10:00:00");
        Object[][] subjects = {{sj1, "A101", "ALPHA Maths", comp, 1, 0, 1}, {sj2, "A102", "ALPHA Physics", null, 1, 0, 1}, {sj3, "A201", "ALPHA Robotics", it, 3, 1, 1}, {sj4, "A999", "ALPHA Old", comp, 1, 0, 0}};
        for (Object[] x : subjects) t.update("insert into campus_exam_subjects (id, college_id, code, name, branch_id, semester, elective, active) values (?,?,?,?,?,?,?,?)", x[0], c, x[1], x[2], x[3], x[4], x[5], x[6]);
        String m1 = id(), m2 = id(), m3 = id(), m4 = id();
        Object[][] members = {{m1, "EXAM_HEAD", "ACTIVE"}, {m2, "HOD", "ACTIVE"}, {m3, "TEACHER", "ACTIVE"}, {m4, "TEACHER", "REVOKED"}};
        for (Object[] x : members) t.update("insert into campus_exam_members (id, college_id, user_id, role, status) values (?,?,?,?,?)", x[0], c, id(), x[1], x[2]);
        // papers: p1 (COMP maths, has the test, locked, seats sent, both reminders), p2 (common subject, submitted, seats not sent), p3 (future), p4 (old: 2025)
        String p1 = id(), p2 = id(), p3 = id(), p4 = id();
        t.update("insert into campus_exam_papers (id, college_id, cycle_id, subject_id, test_id, starts_at, ends_at, status, marks_locked_at, seats_sent_at, reminded_day_at, reminded_soon_at)"
                + " values (?,?,?,?,?,?,?,?,?,?,?,?)", p1, c, cy1, sj1, test, "2026-03-05 09:00:00", "2026-03-05 11:00:00", "APPROVED", "2026-03-07 10:00:00", "2026-03-04 10:00:00", "2026-03-04 09:00:00", "2026-03-05 08:00:00");
        t.update("insert into campus_exam_papers (id, college_id, cycle_id, subject_id, test_id, starts_at, ends_at, status, reminded_day_at) values (?,?,?,?,?,?,?,?,?)",
                p2, c, cy1, sj2, null, "2026-03-06 09:00:00", "2026-03-06 11:00:00", "SUBMITTED", "2026-03-05 09:00:00");
        t.update("insert into campus_exam_papers (id, college_id, cycle_id, subject_id, test_id, starts_at, ends_at, status) values (?,?,?,?,?,?,?,?)", p3, c, cy2, sj3, null, "2099-01-01 09:00:00", "2099-01-01 11:00:00", "AWAITING_PAPER");
        t.update("insert into campus_exam_papers (id, college_id, cycle_id, subject_id, test_id, starts_at, ends_at, status) values (?,?,?,?,?,?,?,?)", p4, c, cy1, sj1, null, "2025-12-01 09:00:00", "2025-12-01 11:00:00", "APPROVED");
        t.update("update campus_exam_papers set proctor_camera = 1, proctor_tab_switch = 1, proctor_voice = 0, proctor_screen = 0, proctor_fullscreen = 0, uploaded_at = '2026-03-01 10:00:00', approved_at = '2026-03-02 16:00:00' where id = ?", p1);
        t.update("update campus_exam_papers set proctor_camera = 0, proctor_tab_switch = 0, proctor_voice = 0, proctor_screen = 0, proctor_fullscreen = 0 where id in (?, ?)", p2, p3);
        t.update("update campus_exam_papers set proctor_camera = 1, proctor_tab_switch = 0, proctor_voice = 0, proctor_screen = 0, proctor_fullscreen = 0, uploaded_at = '2025-11-20 08:00:00', approved_at = '2025-11-20 20:00:00' where id = ?", p4);
        Object[][] published = {{p1, s1}, {p1, s2}, {p1, s3}, {p1, s6}, {p2, s1}, {p2, s2}, {p2, s3}, {p2, s4}, {p4, s1}, {p4, s2}};
        for (Object[] x : published) t.update("insert into campus_exam_paper_students (paper_id, student_id) values (?,?)", x[0], x[1]);
        Object[][] rolls = {{p1, s1, "PRESENT"}, {p1, s2, "PRESENT"}, {p1, s3, "ABSENT"}, {p2, s1, "PRESENT"}, {p2, s4, "ABSENT"}, {p2, s6, "PRESENT"}};
        for (Object[] x : rolls) t.update("insert into campus_exam_rollcall (paper_id, student_id, status) values (?,?,?)", x[0], x[1], x[2]);
        String l1 = id(), l2 = id();
        t.update("insert into campus_exam_labs (id, college_id, name, capacity) values (?,?,?,?)", l1, c, "ALPHA Lab 1", 30);
        t.update("insert into campus_exam_labs (id, college_id, name, capacity) values (?,?,?,?)", l2, c, "ALPHA Lab 2", 20);
        Object[][] seats = {{p1, s1, l1, 1}, {p1, s2, l1, 2}, {p1, s3, l2, 1}, {p2, s1, l1, 1}, {p2, s4, l1, 2}};
        for (Object[] x : seats) t.update("insert into campus_exam_seats (paper_id, student_id, lab_id, seat_no) values (?,?,?,?)", x[0], x[1], x[2], x[3]);
        Object[][] duties = {{l1, m1, "2026-03-05 08:00:00", "2026-03-05 12:00:00"}, {l1, m2, "2026-03-05 08:00:00", "2026-03-05 12:00:00"}, {l2, m1, "2026-03-06 08:00:00", "2026-03-06 12:00:00"}};
        for (Object[] x : duties) t.update("insert into campus_exam_duties (id, college_id, lab_id, member_id, starts_at, ends_at) values (?,?,?,?,?,?)", id(), c, x[0], x[1], x[2], x[3]);
        // notices: 2 sent, 4 reachable rows (the deleted student's does not count), 2 read
        String n1 = id(), n2 = id();
        t.update("insert into campus_exam_notices (id, college_id, title, body, scope, created_at) values (?,?,?,?,?,?)", n1, c, "ALPHA exam notice one", "b", "ALL", "2026-03-01 09:00:00");
        t.update("insert into campus_exam_notices (id, college_id, title, body, scope, created_at) values (?,?,?,?,?,?)", n2, c, "ALPHA exam notice two", "b", "CYCLE", "2026-03-04 09:00:00");
        t.update("insert into campus_exam_notice_files (notice_id, file_id) values (?,?)", n1, id());
        Object[][] nr = {{n1, s1, "r"}, {n1, s2, "u"}, {n1, s3, "r"}, {n2, s1, "u"}, {n2, s6, "r"}};
        for (Object[] x : nr) t.update("insert into campus_exam_notice_recipients (notice_id, student_id, read_at) values (?,?,?)", x[0], x[1], x[2].equals("r") ? "2026-03-05 09:00:00" : null);
        // messages between staff: 3 (1 message, 2 help), 4 recipient rows, 2 read
        String g1 = id(), g2 = id(), g3 = id(), u1 = id(), u2 = id();
        Object[][] msgs = {{g1, "MESSAGE"}, {g2, "HELP"}, {g3, "HELP"}};
        for (Object[] x : msgs) t.update("insert into campus_exam_messages (id, college_id, thread_id, kind, sender_name, subject, body, created_at) values (?,?,?,?,?,?,?,?)", x[0], c, id(), x[1], "ALPHA Staff", "s", "b", "2026-03-05 09:00:00");
        Object[][] mr = {{g1, u1, "r"}, {g1, u2, "u"}, {g2, u1, "r"}, {g3, u2, "u"}};
        for (Object[] x : mr) t.update("insert into campus_exam_message_recipients (message_id, user_id, read_at) values (?,?,?)", x[0], x[1], x[2].equals("r") ? "2026-03-05 10:00:00" : null);
        // sections (3, two with a class teacher), the students put in them, electives and their log
        String sec1 = id(), sec2 = id(), sec3 = id();
        Object[][] secs = {{sec1, comp, 2025, "A"}, {sec2, comp, 2025, "B"}, {sec3, it, 2026, "A"}};
        for (Object[] x : secs) t.update("insert into campus_exam_sections (id, college_id, branch_id, batch_year, name) values (?,?,?,?,?)", x[0], c, x[1], x[2], x[3]);
        t.update("insert into campus_exam_class_teachers (section_id, college_id, member_id) values (?,?,?)", sec1, c, m3);
        t.update("insert into campus_exam_class_teachers (section_id, college_id, member_id) values (?,?,?)", sec3, c, m2);
        Object[][] prof = {{s1, sec1, 1}, {s2, sec1, 1}, {s3, sec3, 3}, {s4, sec3, 3}, {s5, null, null}, {s6, sec2, 1}};
        for (Object[] x : prof) t.update("insert into campus_exam_student_profile (student_id, college_id, section_id, semester) values (?,?,?,?)", x[0], c, x[1], x[2]);
        for (String st : new String[]{s3, s4, s6}) t.update("insert into campus_exam_subject_students (subject_id, student_id, college_id, created_at) values (?,?,?,?)", sj3, st, c, "2026-02-01 10:00:00");
        Object[][] log = {{s3, "ADDED"}, {s4, "ADDED"}, {s5, "REMOVED"}};
        for (Object[] x : log) t.update("insert into campus_exam_registration_log (id, college_id, subject_id, student_id, action, created_at) values (?,?,?,?,?,?)", id(), c, sj3, x[0], x[1], "2026-02-01 10:00:00");
        // programmes and the degree of each student: s1, s2 "B.Tech", s3 "btech" (the same programme), s4 "M.Tech" (not listed), s5 none
        t.update("insert into college_programmes (id, college_id, name, name_key, course_years) values (?,?,?,?,?)", id(), c, "B.Tech", "btech", 4);
        t.update("insert into college_programmes (id, college_id, name, name_key, course_years) values (?,?,?,?,?)", id(), c, "MBA", "mba", 2);
        String[][] deg = {{s1, "B.Tech"}, {s2, "B.Tech"}, {s3, "btech"}, {s4, "M.Tech"}};
        for (String[] x : deg) t.update("update college_students set degree = ? where id = ?", x[1], x[0]);
    }

    // BRAVO / ALPHA-extra: a lot of random data in every table, with the same branch codes as ALPHA --------------------------------------------------
    void seedRandom(UUID col, String tag, int students, long seedValue, boolean weird) {
        Random rnd = new Random(seedValue);
        String c = col.toString();
        seed(t -> {
            List<String> branches = new ArrayList<>();
            if (!weird) for (String code : List.of("COMP", "IT", "MECH")) branches.add(branch(t, col, code));
            t.update("insert ignore into college_batches (id, college_id, grad_year, label) values (?,?,?,?)", id(), c, 2025, "2025");
            t.update("insert ignore into college_batches (id, college_id, grad_year, label) values (?,?,?,?)", id(), c, 2026, "2026");
            if (!weird) t.update("insert ignore into college_batches (id, college_id, grad_year, label) values (?,?,?,?)", id(), c, 2027, "2027");
            t.update("insert ignore into college_tiers (id, college_id, name, tier_rank, min_ctc_lpa) values (?,?,?,?,?)", id(), c, tag + " tier", 1, 3);
            List<String> companies = new ArrayList<>();
            for (int i = 0; i < 8; i++) companies.add(company(t, col, tag + " Company " + i, weird && i == 0));
            String[] statuses = {"ACTIVE", "PLACED", "DEBARRED", "OPTED_OUT"};
            String[] offerStatuses = {"OFFERED", "ACCEPTED", "DECLINED", "JOINED", "REVOKED"};
            String test = id();
            t.update("insert into prep_tests (id, college_id, title, duration_minutes, definition_json) values (?,?,?,?,?)", test, c, tag + " Test", 30, "{}");
            String job = id();
            t.update("insert into off_campus_jobs (id, company_name, role_title, job_type, work_mode, apply_url) values (?,?,?,?,?,?)", job, tag + " Job Co", "Dev", "FULL_TIME", "ONSITE", "http://x");
            String an = id();
            t.update("insert into college_announcements (id, college_id, title, body, created_at) values (?,?,?,?,?)", an, c, tag + " announcement", "b", "2026-03-01 09:00:00");
            String drive = id();
            t.update("insert into college_drives (id, college_id, company_id, title, role_title, ctc_lpa, drive_date, status) values (?,?,?,?,?,?,?,?)", drive, c, companies.get(1), tag + " drive", "SDE",
                    12, "2026-03-15", "COMPLETED");
            String round = id();
            t.update("insert into college_drive_rounds (id, college_id, drive_id, seq, name, round_type, scheduled_at) values (?,?,?,?,?,?,?)", round, c, drive, 1, tag + " round", "APTITUDE", "2026-03-16 10:00:00");
            List<String> sids = new ArrayList<>(), users = new ArrayList<>();
            for (int n = 1; n <= students; n++) {
                String user = tag + "-user-" + n;
                String sid = student(t, col, tag, n, branches.isEmpty() || rnd.nextInt(8) == 0 ? null : branches.get(rnd.nextInt(branches.size())),
                        weird || rnd.nextInt(6) == 0 ? null : (rnd.nextBoolean() ? "Male" : "Female"), weird || rnd.nextInt(5) == 0 ? null : 5 + rnd.nextInt(50) / 10.0,
                        statuses[rnd.nextInt(statuses.length)], weird ? 2026 : 2025 + rnd.nextInt(3), user, rnd.nextInt(12) == 0);
                sids.add(sid);
                users.add(user);
                for (int k = rnd.nextInt(3); k > 0; k--)
                    offer(t, col, sid, companies.get(rnd.nextInt(companies.size())), offerStatuses[rnd.nextInt(offerStatuses.length)], weird && rnd.nextBoolean() ? null : 3 + rnd.nextInt(300) / 10.0,
                            "2026-0" + (1 + rnd.nextInt(9)) + "-1" + rnd.nextInt(9));
                String app = id();
                t.update("insert into college_applications (id, college_id, drive_id, student_id, status, created_at) values (?,?,?,?,?,?)", app, c, drive, sid,
                        new String[]{"APPLIED", "SHORTLISTED", "SELECTED", "REJECTED", "WITHDRAWN"}[rnd.nextInt(5)], "2026-03-0" + (1 + rnd.nextInt(8)) + " 10:00:00");
                t.update("insert into college_round_results (id, college_id, round_id, application_id, result) values (?,?,?,?,?)", id(), c, round, app, new String[]{"PASS", "FAIL", "ABSENT", "PENDING"}[rnd.nextInt(4)]);
                t.update("insert into college_interview_slots (id, college_id, drive_id, application_id, starts_at, ends_at, status) values (?,?,?,?,?,?,?)", id(), c, drive, app, "2026-03-20 10:00:00", "2026-03-20 11:00:00",
                        new String[]{"SCHEDULED", "COMPLETED", "CANCELLED", "NO_SHOW"}[rnd.nextInt(4)]);
                String att = id();
                t.update("insert into prep_attempts (id, test_id, user_id, started_at, deadline_at, submitted_at, score, max_score) values (?,?,?,?,?,?,?,?)", att, test, user, "2026-03-05 09:00:00",
                        "2026-03-05 11:00:00", "2026-03-05 10:00:00", rnd.nextInt(100), 100);
                for (int k = rnd.nextInt(4); k > 0; k--)
                    t.update("insert into prep_proctor_events (id, attempt_id, user_id, kind, seq, occurred_at) values (?,?,?,?,?,?)", id(), att, user, new String[]{"TAB_SWITCH", "NO_FACE"}[rnd.nextInt(2)], k, "2026-03-05 09:30:00");
                String sess = id();
                t.update("insert into ai_interview_sessions (id, college_id, student_id, user_id, interview_type, difficulty, role_title, status, planned_questions, credit_source, consent_at, started_at)"
                        + " values (?,?,?,?,?,?,?,?,?,?,?,?)", sess, c, sid, user, "HR", new String[]{"EASY", "MEDIUM", "HARD"}[rnd.nextInt(3)], "SDE", "COMPLETED", 5, "FREE", "2026-03-05 09:00:00", "2026-03-05 09:00:00");
                t.update("insert into ai_interview_reports (id, session_id, overall_score, recommendation, model) values (?,?,?,?,?)", id(), sess, 30 + rnd.nextInt(70), "READY", "m");
                t.update("insert into off_campus_applications (id, job_id, student_id, user_id, college_id, status, applied_at) values (?,?,?,?,?,?,?)", id(), job, sid, user, c, "APPLIED", "2026-03-03 10:00:00");
                t.update("insert into college_announcement_recipients (id, college_id, announcement_id, student_id, read_at) values (?,?,?,?,?)", id(), c, an, sid, rnd.nextBoolean() ? "2026-03-02 09:00:00" : null);
                for (int k = rnd.nextInt(4); k > 0; k--)
                    t.update("insert into code_ground_submissions (user_id, problem_key, language, code, verdict, passed_count, total_count, created_at) values (?,?,?,?,?,?,?,?)", user, "p" + k, "python", "x",
                            rnd.nextBoolean() ? "ACCEPTED" : "WRONG_ANSWER", 1, 1, "2026-03-04 12:00:00");
                if (rnd.nextBoolean()) t.update("insert into code_ground_progress (user_id, item_type, item_key, done_at) values (?,?,?,?)", user, "PROBLEM", "p1", "2026-03-04 12:00:00");
                t.update("insert into college_student_documents (id, college_id, student_id, doc_type, file_id, verification_status) values (?,?,?,?,?,?)", id(), c, sid, "RESUME", id(), rnd.nextBoolean() ? "VERIFIED" : "PENDING");
            }
            seedRandomExam(t, col, tag, sids, users, test, branches, rnd);
        });
    }

    /** Random campus examination data (every table of V56-V63) for another college, named with its tag so a leak into ALPHA would show. */
    void seedRandomExam(JdbcTemplate t, UUID col, String tag, List<String> sids, List<String> users, String test, List<String> branches, Random rnd) {
        String c = col.toString();
        String cycle = id(), lab = id(), member = id(), subject = id(), elective = id(), sec = id();
        t.update("insert into campus_exam_cycles (id, college_id, name, kind, academic_year, status, created_at) values (?,?,?,?,?,?,?)", cycle, c, tag + " cycle", "MID_SEMESTER", "2025-2026", "PUBLISHED", "2026-03-01 10:00:00");
        String branch = branches.isEmpty() ? null : branches.get(0);
        t.update("insert into campus_exam_subjects (id, college_id, code, name, branch_id, semester, elective, active) values (?,?,?,?,?,?,?,?)", subject, c, tag + "S1", tag + " subject", branch, 2, 0, 1);
        t.update("insert into campus_exam_subjects (id, college_id, code, name, branch_id, semester, elective, active) values (?,?,?,?,?,?,?,?)", elective, c, tag + "S2", tag + " elective", null, 4, 1, 1);
        t.update("insert into campus_exam_members (id, college_id, user_id, role, status) values (?,?,?,?,?)", member, c, id(), "TEACHER", "ACTIVE");
        t.update("insert into campus_exam_labs (id, college_id, name, capacity) values (?,?,?,?)", lab, c, tag + " lab", 40);
        t.update("insert into campus_exam_duties (id, college_id, lab_id, member_id, starts_at, ends_at) values (?,?,?,?,?,?)", id(), c, lab, member, "2026-03-05 08:00:00", "2026-03-05 12:00:00");
        t.update("insert into campus_exam_sections (id, college_id, branch_id, batch_year, name) values (?,?,?,?,?)", sec, c, branch == null ? id() : branch, 2026, tag + "-A");
        String paper = id();
        t.update("insert into campus_exam_papers (id, college_id, cycle_id, subject_id, test_id, starts_at, ends_at, status, marks_locked_at, seats_sent_at, reminded_day_at) values (?,?,?,?,?,?,?,?,?,?,?)",
                paper, c, cycle, subject, test, "2026-03-05 09:00:00", "2026-03-05 11:00:00", "APPROVED", rnd.nextBoolean() ? "2026-03-07 10:00:00" : null, "2026-03-04 10:00:00", "2026-03-04 09:00:00");
        String notice = id(), msg = id();
        t.update("insert into campus_exam_notices (id, college_id, title, body, scope, created_at) values (?,?,?,?,?,?)", notice, c, tag + " exam notice", "b", "ALL", "2026-03-02 09:00:00");
        t.update("insert into campus_exam_messages (id, college_id, thread_id, kind, sender_name, subject, body, created_at) values (?,?,?,?,?,?,?,?)", msg, c, id(), "HELP", tag + " staff", "s", "b", "2026-03-05 09:00:00");
        t.update("insert into campus_exam_message_recipients (message_id, user_id, read_at) values (?,?,?)", msg, id(), rnd.nextBoolean() ? "2026-03-05 10:00:00" : null);
        t.update("insert into college_programmes (id, college_id, name, name_key, course_years) values (?,?,?,?,?)", id(), c, tag + " Programme", tag.toLowerCase() + "programme", 3);
        int seat = 0;
        for (int i = 0; i < sids.size(); i++) {
            String sid = sids.get(i);
            t.update("insert into campus_exam_paper_students (paper_id, student_id) values (?,?)", paper, sid);
            t.update("insert into campus_exam_rollcall (paper_id, student_id, status) values (?,?,?)", paper, sid, rnd.nextInt(4) == 0 ? "ABSENT" : "PRESENT");
            t.update("insert into campus_exam_seats (paper_id, student_id, lab_id, seat_no) values (?,?,?,?)", paper, sid, lab, ++seat);
            t.update("insert into campus_exam_notice_recipients (notice_id, student_id, read_at) values (?,?,?)", notice, sid, rnd.nextBoolean() ? "2026-03-03 09:00:00" : null);
            t.update("insert into campus_exam_student_profile (student_id, college_id, section_id, semester) values (?,?,?,?)", sid, c, sec, 1 + rnd.nextInt(8));
            if (rnd.nextInt(3) == 0) t.update("insert into campus_exam_subject_students (subject_id, student_id, college_id) values (?,?,?)", elective, sid, c);
            if (rnd.nextInt(3) == 0) t.update("update college_students set degree = ? where id = ?", rnd.nextBoolean() ? tag + " Programme" : "Other", sid);
        }
    }

    // ------------------------------------------------------------------ snapshots: every metric, split, batch and branch filter, and the student lists

    Map<String, String> snapshot(UUID col) {
        Map<String, String> out = new TreeMap<>();
        for (MetricCatalog.Def d : catalog.all()) {
            for (Dimension dim : catalog.dimensions(d)) {
                for (Integer b : new Integer[]{null, 2025, 2026, 2099}) {
                    for (String br : new String[]{null, "COMP", "ZZ"}) {
                        if (br != null && d.branchCol() == null && !catalog.isFunnel(d)) continue; // kept for the whole college only
                        WidgetSpec w = new WidgetSpec("w", "t", dim == Dimension.NONE ? WidgetType.KPI : WidgetType.BAR, d.key(), dim, b, br, null, null, null, "md");
                        WidgetData r = engine.run(w, col);
                        String key = d.key() + "|" + dim + "|" + b + "|" + br;
                        out.put(key, r.value() + "|" + r.labels() + "|" + r.values());
                        if (catalog.drillable(d) && b == null && br == null) {
                            for (String label : dim == Dimension.NONE ? java.util.Collections.<String>singletonList(null) : r.labels().subList(0, Math.min(4, r.labels().size()))) {
                                out.put("drill|" + key + "|" + label, engine.drill(w, label, col, 200).rows().stream().map(x -> x.roll() + "/" + x.name() + "/" + x.branch() + "/" + x.cgpa() + "/" + x.placed())
                                        .sorted().toList().toString());
                            }
                        }
                    }
                }
                if (dim == Dimension.BATCH || dim == Dimension.YEAR) {
                    WidgetSpec w = new WidgetSpec("w", "t", WidgetType.BAR, d.key(), dim, null, null, null, null, null, "md", List.of(2025, 2026, 2099), null);
                    WidgetData r = engine.run(w, col);
                    out.put(d.key() + "|" + dim + "|years", r.labels() + "|" + r.values());
                }
            }
        }
        return out;
    }

    // ------------------------------------------------------------------ the tests, in order

    @BeforeAll
    void setUp() throws Exception {
        alpha = newCollege();
        seedAlpha();
        echo = newCollege();
        seedEcho();
    }

    /** The test seeds rows without their parents (foreign keys off); they are removed so other tests sharing the database never see them. */
    @AfterAll
    void cleanUp() {
        List<String> ids = new ArrayList<>();
        for (UUID u : new UUID[]{alpha, bravo, charlie, delta, echo}) if (u != null) ids.add("'" + u + "'");
        String in = String.join(",", ids);
        String users = "(user_id like 'u-a%' or user_id like 'u-e%' or user_id like '%-user-%')";
        seed(t -> {
            t.update("delete from prep_proctor_events where " + users);
            t.update("delete from prep_attempts where " + users);
            t.update("delete from prep_tests where college_id in (" + in + ")");
            t.update("delete from ai_interview_reports where session_id in (select id from ai_interview_sessions where college_id in (" + in + "))");
            t.update("delete from ai_interview_sessions where college_id in (" + in + ")");
            t.update("delete from off_campus_applications where college_id in (" + in + ")");
            t.update("delete from off_campus_jobs where company_name like 'ALPHA %' or company_name like '%Job Co'");
            t.update("delete from code_ground_submissions where " + users);
            t.update("delete from code_ground_progress where " + users);
            String papers = "(select id from campus_exam_papers where college_id in (" + in + "))", notices = "(select id from campus_exam_notices where college_id in (" + in + "))";
            t.update("delete from campus_exam_paper_students where paper_id in " + papers);
            t.update("delete from campus_exam_rollcall where paper_id in " + papers);
            t.update("delete from campus_exam_seats where paper_id in " + papers);
            t.update("delete from campus_exam_notice_recipients where notice_id in " + notices);
            t.update("delete from campus_exam_message_recipients where message_id in (select id from campus_exam_messages where college_id in (" + in + "))");
            t.update("delete from campus_exam_class_teachers where college_id in (" + in + ")");
            t.update("delete from campus_exam_subject_students where college_id in (" + in + ")");
            for (String table : List.of("campus_exam_student_profile", "campus_exam_registration_log", "campus_exam_duties", "campus_exam_labs", "campus_exam_messages", "campus_exam_notices",
                    "campus_exam_papers", "campus_exam_sections", "campus_exam_subjects", "campus_exam_members", "campus_exam_cycles", "college_programmes"))
                t.update("delete from " + table + " where college_id in (" + in + ")");
            t.update("delete from ai_interview_answers where session_id in (select id from ai_interview_sessions where college_id in (" + in + "))");
            t.update("delete from campus_exam_notice_files where notice_id in " + notices);
            for (String table : List.of("college_eligibility_overrides", "college_round_scorecards", "college_company_feedback", "college_company_contacts", "off_campus_noc_requests",
                    "interview_purchases", "college_members", "college_invites", "support_tickets", "college_import_jobs", "college_scheduled_reports", "college_files", "college_audit_logs", "prep_tests"))
                t.update("delete from " + table + " where college_id in (" + in + ")");
            for (String table : List.of("college_interview_slots", "college_announcement_recipients", "college_announcements", "college_student_documents", "college_round_results",
                    "college_drive_rounds", "college_applications", "college_offers", "college_drives", "college_students", "college_companies"))
                t.update("delete from " + table + " where college_id in (" + in + ")");
        });
    }

    WidgetData run(UUID col, String metric, Dimension dim, Integer batch, com.proveyu.cxo.domain.CxoModel.Filter... filters) {
        return engine.run(new WidgetSpec("w", "t", dim == Dimension.NONE ? WidgetType.KPI : WidgetType.BAR, metric, dim, batch, null, null, null, null, "md")
                .withFilters(List.of(filters)), col);
    }

    /** Filters on real data: every answer below is counted by hand from the seed. */
    @Test @Order(1)
    void alphaFiltersCountExactlyTheRowsAsked() {
        var female = com.proveyu.cxo.domain.CxoModel.Filter.of(Dimension.GENDER, "Female");
        var acme = com.proveyu.cxo.domain.CxoModel.Filter.of(Dimension.COMPANY, "ALPHA Acme");
        var nobody = com.proveyu.cxo.domain.CxoModel.Filter.of(Dimension.COMPANY, "Nobody Ltd");
        var cgpa8 = com.proveyu.cxo.domain.CxoModel.Filter.cgpa(8.0, null);
        assertThat(run(alpha, "students_total", Dimension.NONE, null, female).value()).isEqualTo(2);        // s1 "F", s3 "Female"
        assertThat(run(alpha, "students_total", Dimension.NONE, null, cgpa8).value()).isEqualTo(2);          // s1 9.1, s5 8.0 (8.0 counts: "8 and above")
        assertThat(run(alpha, "students_total", Dimension.NONE, null, com.proveyu.cxo.domain.CxoModel.Filter.cgpa(6.5, 7.5)).value()).isEqualTo(2); // s2 7.5, s3 6.5
        assertThat(run(alpha, "offers", Dimension.NONE, null, acme).value()).isEqualTo(3);
        assertThat(run(alpha, "offers", Dimension.NONE, null, nobody).value()).isEqualTo(0);                  // not a recruiter: 0, never the total
        assertThat(run(alpha, "offers", Dimension.NONE, null, female).value()).isEqualTo(2);                 // s1 joined, s3 offered
        assertThat(run(alpha, "placement_rate", Dimension.NONE, null, female).value()).isEqualTo(50.0);      // s1 placed of s1, s3
        assertThat(byLabel(run(alpha, "offers", Dimension.STATUS, null, female))).containsOnlyKeys("JOINED", "OFFERED");
        assertThat(run(alpha, "ai_interviews", Dimension.NONE, null, com.proveyu.cxo.domain.CxoModel.Filter.of(Dimension.DIFFICULTY, "Hard")).value()).isEqualTo(2); // s1, s3
        // the students behind a filtered number are exactly those counted
        WidgetSpec w = new WidgetSpec("w", "t", WidgetType.KPI, "offers", Dimension.NONE, null, null, null, null, null, "sm").withFilters(List.of(female));
        assertThat(engine.drill(w, null, alpha, 200).rows()).extracting(r -> r.roll()).containsExactlyInAnyOrder("ALPHA-1", "ALPHA-3");
    }

    java.util.Map<String, Double> byLabel(WidgetData d) {
        java.util.Map<String, Double> m = new java.util.LinkedHashMap<>();
        for (int i = 0; i < d.labels().size(); i++) m.put(d.labels().get(i), d.values().get(i));
        return m;
    }

    @Test @Order(1)
    void alphaNumbersAreExactlyWhatWeSeeded() {
        // students and who is counted (the deleted one never is)
        assertThat(run(alpha, "students_total", Dimension.NONE, null).value()).isEqualTo(5);
        assertThat(byLabel(run(alpha, "students_total", Dimension.GENDER, null))).containsEntry("Female", 2.0).containsEntry("Male", 2.0).containsEntry("Not given", 1.0)
                .hasSize(3); // "F", "Female", "male", " M " typed by hand are still two groups, not four
        assertThat(byLabel(run(alpha, "students_total", Dimension.CGPA_BAND, null))).containsEntry("9 and above", 1.0).containsEntry("7-8", 1.0).containsEntry("6-7", 1.0)
                .containsEntry("8-9", 1.0).containsEntry("No CGPA", 1.0);
        assertThat(byLabel(run(alpha, "students_total", Dimension.BRANCH, null))).containsEntry("COMP", 2.0).containsEntry("IT", 2.0).containsEntry("Unknown", 1.0);
        // interviews
        assertThat(run(alpha, "interviews", Dimension.NONE, null).value()).isEqualTo(4);
        assertThat(byLabel(run(alpha, "interviews", Dimension.STATUS, null))).containsEntry("COMPLETED", 2.0).containsEntry("SCHEDULED", 1.0).containsEntry("CANCELLED", 1.0);
        // announcements: 2 sent; 5 reachable rows (the deleted student's does not count), 3 read
        assertThat(run(alpha, "announcements", Dimension.NONE, null).value()).isEqualTo(2);
        assertThat(run(alpha, "announcement_read_rate", Dimension.NONE, null).value()).isEqualTo(60.0);
        assertThat(byLabel(run(alpha, "announcement_read_rate", Dimension.BRANCH, null))).containsEntry("COMP", 33.3).containsEntry("IT", 100.0);
        // off-campus
        assertThat(run(alpha, "offcampus_applications", Dimension.NONE, null).value()).isEqualTo(3);
        assertThat(byLabel(run(alpha, "offcampus_applications", Dimension.STATUS, null))).containsEntry("APPLIED", 2.0).containsEntry("INTERVIEW", 1.0);
        assertThat(byLabel(run(alpha, "offcampus_applications", Dimension.COMPANY, null))).containsEntry("ALPHA Corp", 2.0).containsEntry("ALPHA Soft", 1.0);
        // mock tests and proctoring
        assertThat(run(alpha, "mock_test_attempts", Dimension.NONE, null).value()).isEqualTo(2);
        assertThat(run(alpha, "mock_test_avg_score", Dimension.NONE, null).value()).isEqualTo(65.0); // (80% + 50%) / 2
        assertThat(run(alpha, "proctoring_flags", Dimension.NONE, null).value()).isEqualTo(5);
        assertThat(byLabel(run(alpha, "proctoring_flags", Dimension.TYPE, null))).containsEntry("TAB_SWITCH", 3.0).containsEntry("NO_FACE", 1.0).containsEntry("LOOKING_AWAY", 1.0);
        assertThat(run(alpha, "flagged_attempts", Dimension.NONE, null).value()).isEqualTo(3);
        // AI interviews
        assertThat(run(alpha, "ai_interviews", Dimension.NONE, null).value()).isEqualTo(3);
        assertThat(run(alpha, "ai_interview_score", Dimension.NONE, null).value()).isEqualTo(80.0);
        assertThat(byLabel(run(alpha, "ai_interview_score", Dimension.DIFFICULTY, null))).containsEntry("Hard", 70.0).containsEntry("Easy", 90.0);
        // Code ground
        assertThat(run(alpha, "code_submissions", Dimension.NONE, null).value()).isEqualTo(5);
        assertThat(run(alpha, "code_accept_rate", Dimension.NONE, null).value()).isEqualTo(60.0);
        assertThat(run(alpha, "code_active_coders", Dimension.NONE, null).value()).isEqualTo(3);
        assertThat(run(alpha, "code_problems_solved", Dimension.NONE, null).value()).isEqualTo(3);
        assertThat(byLabel(run(alpha, "code_submissions", Dimension.LANGUAGE, null))).containsEntry("python", 3.0).containsEntry("java", 1.0).containsEntry("cpp", 1.0);
        assertThat(byLabel(run(alpha, "code_problems_solved", Dimension.BRANCH, null))).containsEntry("COMP", 3.0);
        assertThat(byLabel(run(alpha, "code_submissions", Dimension.BATCH, null))).containsEntry("2025", 4.0).containsEntry("2026", 1.0);
        // documents
        assertThat(run(alpha, "student_documents", Dimension.NONE, null).value()).isEqualTo(3);
        assertThat(byLabel(run(alpha, "student_documents", Dimension.STATUS, null))).containsEntry("PENDING", 2.0).containsEntry("VERIFIED", 1.0);
        // offers
        assertThat(run(alpha, "offers", Dimension.NONE, null).value()).isEqualTo(3);
        assertThat(run(alpha, "median_ctc", Dimension.NONE, null).value()).isEqualTo(8.0);
        assertThat(run(alpha, "placed_students", Dimension.NONE, null).value()).isEqualTo(2);
    }


    // ECHO: the wider numbers (eligibility, joining, interviews, companies, tests, AI practice, NOC, team...), hand-made ------------------------------------
    String e1, e2, e3, e4, e5, e6;

    void seedEcho() {
        String c = echo.toString();
        seed(t -> {
            String comp = branch(t, echo, "COMP"), it = branch(t, echo, "IT");
            e1 = student(t, echo, "ECHO", 1, comp, "Female", 8.0, "ACTIVE", 2026, "u-e1", false);
            e2 = student(t, echo, "ECHO", 2, comp, "Male", 6.0, "ACTIVE", 2026, "u-e2", false);
            e3 = student(t, echo, "ECHO", 3, it, "Male", 9.0, "ACTIVE", 2026, "u-e3", false);
            e4 = student(t, echo, "ECHO", 4, it, "Male", 7.0, "DEBARRED", 2026, "u-e4", false);
            e5 = student(t, echo, "ECHO", 5, it, "Male", 6.5, "ACTIVE", 2025, "u-e5", false);
            e6 = student(t, echo, "ECHO", 6, it, "Female", 5.0, "ACTIVE", 2026, "u-e6", false);
            t.update("update college_students set linkedin_url = 'https://l/e1', degree = 'B.Tech', gap_years = 0, active_backlogs = 0 where id = ?", e1);
            t.update("update college_students set github_url = 'https://g/e2', degree = 'B.Tech', gap_years = 1, active_backlogs = 2 where id = ?", e2);
            t.update("update college_students set degree = 'M.Tech', gap_years = 3, active_backlogs = 0 where id = ?", e3);
            String acme = company(t, echo, "ECHO Acme", false), beta = company(t, echo, "ECHO Beta", false), gone = company(t, echo, "ECHO Gone", true);
            t.update("update college_companies set industry = 'IT services', mou_expiry = date_add(curdate(), interval 30 day), next_follow_up = date_add(curdate(), interval 3 day) where id = ?", acme);
            t.update("update college_companies set industry = 'Banking', mou_expiry = date_add(curdate(), interval 200 day), next_follow_up = date_sub(curdate(), interval 5 day) where id = ?", beta);
            t.update("update college_companies set next_follow_up = date_sub(curdate(), interval 9 day) where id = ?", gone);
            t.update("insert into college_company_contacts (id, college_id, company_id, name, is_primary) values (?,?,?,?,?)", id(), c, acme, "Contact", 1);
            for (Object[] f : new Object[][]{{acme, 4}, {acme, 5}, {beta, 3}}) t.update("insert into college_company_feedback (id, college_id, company_id, rating) values (?,?,?,?)", id(), c, f[0], f[1]);
            // drives: D1 (CGPA 7+, at most 1 backlog, bond, stipend), D2 (COMP only), D3 a draft (nobody is eligible for a draft)
            String d1 = id(), d2 = id(), d3 = id();
            t.update("insert into college_drives (id, college_id, company_id, title, role_title, status, drive_date, registration_deadline, min_cgpa, max_active_backlogs, bond_months, stipend_monthly, mode, location)"
                    + " values (?,?,?,?,'SDE',?,?,?,?,?,?,?,?,?)", d1, c, acme, "D1", "PUBLISHED", "2026-02-01", "2026-01-30 12:00:00", 7.0, 1, 12, 20000, "ONLINE", "Pune");
            t.update("insert into college_drives (id, college_id, company_id, title, role_title, status, drive_date, branch_ids, bond_months) values (?,?,?,?,'SDE',?,?,?,?)", d2, c, beta, "D2", "PUBLISHED", "2026-03-01", comp, 0);
            t.update("insert into college_drives (id, college_id, company_id, title, role_title, status, drive_date) values (?,?,?,?,'SDE',?,?)", d3, c, beta, "D3", "DRAFT", "2026-04-01");
            t.update("insert into college_eligibility_overrides (id, college_id, drive_id, student_id, action, reason) values (?,?,?,?,?,?)", id(), c, d1, e2, "INCLUDE", "r");
            t.update("insert into college_eligibility_overrides (id, college_id, drive_id, student_id, action, reason) values (?,?,?,?,?,?)", id(), c, d2, e1, "EXCLUDE", "r");
            t.update("insert into college_eligibility_overrides (id, college_id, drive_id, student_id, action, reason) values (?,?,?,?,?,?)", id(), c, d2, e3, "EXCLUDE", "r");
            String a11 = id(), a31 = id(), a22 = id(), a12 = id();
            for (Object[] a : new Object[][]{{a11, d1, e1, "APPLIED", "2026-01-28 12:00:00"}, {a31, d1, e3, "WITHDRAWN", "2026-01-29 12:00:00"}, {a22, d2, e2, "APPLIED", "2026-02-20 12:00:00"},
                    {a12, d2, e1, "APPLIED", "2026-02-21 12:00:00"}})
                t.update("insert into college_applications (id, college_id, drive_id, student_id, status, created_at) values (?,?,?,?,?,?)", a[0], c, a[1], a[2], a[3], a[4]);
            for (Object[] sc : new Object[][]{{a11, 4, 2, 5}, {a31, 5, null, 5}, {a22, 3, 4, 2}})
                t.update("insert into college_round_scorecards (id, college_id, round_id, application_id, user_id, interviewer_name, technical, communication, attitude, result) values (?,?,?,?,?,?,?,?,?,?)",
                        id(), c, id(), sc[0], "u-x", "I", sc[1], sc[2], sc[3], "PASS");
            // offers: e1 joined (letter on file, joined 30 days after), e3 and e5 (2025) accepted at ECHO Acme, e2 only offered at ECHO Beta
            t.update("insert into college_offers (id, college_id, student_id, drive_id, company_id, role_title, ctc_lpa, status, offer_date, joining_date, offer_letter_file_id) values (?,?,?,?,?,?,?,?,?,?,?)",
                    id(), c, e1, d1, acme, "SDE", 10, "JOINED", "2026-02-10", "2026-03-12", id());
            offer(t, echo, e3, acme, "ACCEPTED", 12.0, "2026-02-20");
            offer(t, echo, e5, acme, "ACCEPTED", 8.0, "2025-10-01");
            offer(t, echo, e2, beta, "OFFERED", 6.0, "2026-03-05");
            // interview slots: reschedules 1,0,0,2,0; reminders on 1,2,4; one no-show; two online, one in person
            Object[][] sl = {{"COMPLETED", 1, "2026-03-01 10:00:00", "link", null, "P1"}, {"COMPLETED", 0, "2026-03-02 10:00:00", "link", null, "P1"}, {"NO_SHOW", 0, "2026-03-03 10:00:00", null, "Room 1", null},
                    {"SCHEDULED", 2, "2026-03-04 10:00:00", null, null, null}, {"CANCELLED", 0, "2026-03-05 10:00:00", null, null, null}};
            for (int i = 0; i < sl.length; i++)
                t.update("insert into college_interview_slots (id, college_id, drive_id, application_id, starts_at, ends_at, status, reschedule_count, meeting_link, room, panel_name, reminder_sent_at) values (?,?,?,?,?,?,?,?,?,?,?,?)",
                        id(), c, d1, id(), sl[i][2], sl[i][2], sl[i][0], sl[i][1], sl[i][3], sl[i][4], sl[i][5], i == 2 || i == 4 ? null : "2026-02-28 10:00:00");
            // documents: verified in 48h and 24h, one pending for long, one pending since today
            Object[][] docs = {{e1, "RESUME", "VERIFIED", "2026-01-01 00:00:00", "2026-01-03 00:00:00"}, {e2, "RESUME", "VERIFIED", "2026-01-01 00:00:00", "2026-01-02 00:00:00"},
                    {e3, "RESUME", "PENDING", "2026-01-01 00:00:00", null}, {e5, "RESUME", "PENDING", null, null}};
            for (Object[] d : docs) t.update("insert into college_student_documents (id, college_id, student_id, doc_type, file_id, verification_status, created_at, verified_at) values (?,?,?,?,?,?,coalesce(?, now()),?)",
                    id(), c, d[0], d[1], id(), d[2], d[3], d[4]);
            // tests: 3 (2 published, 1 released), attempts: e1 auto-submitted on a tab switch with extra time and a review waiting, e2 timed out
            String tx = id(), ty = id(), tz = id();
            t.update("insert into prep_tests (id, college_id, title, duration_minutes, definition_json, published, results_released, mode) values (?,?,?,?,?,?,?,?)", tx, c, "ECHO Exam 1", 30, "{}", 1, 1, "EXAM");
            t.update("insert into prep_tests (id, college_id, title, duration_minutes, definition_json, published, results_released, mode) values (?,?,?,?,?,?,?,?)", ty, c, "ECHO Practice", 30, "{}", 1, 0, "PRACTICE");
            t.update("insert into prep_tests (id, college_id, title, duration_minutes, definition_json, published, results_released, mode) values (?,?,?,?,?,?,?,?)", tz, c, "ECHO Draft", 30, "{}", 0, 0, "EXAM");
            Object[][] at = {{"u-e1", tx, "2026-03-05 10:00:00", "TAB_SWITCH", 10, "PENDING"}, {"u-e2", tx, "2026-03-05 10:00:00", "TIME_UP", 0, "DONE"}, {"u-e2", ty, null, null, 0, null}, {"u-e3", ty, null, null, 0, null}};
            for (Object[] a : at) t.update("insert into prep_attempts (id, test_id, user_id, started_at, deadline_at, submitted_at, score, max_score, auto_submit_reason, extra_minutes, review_status) values (?,?,?,?,?,?,?,?,?,?,?)",
                    id(), a[1], a[0], "2026-03-05 09:00:00", "2026-03-05 11:00:00", a[2], a[2] == null ? null : 5, a[2] == null ? 0 : 10, a[3], a[4], a[5]);
            for (Object[] x : new Object[][]{{"u-e1", "2026-03-01 12:00:00"}, {"u-e1", "2026-03-01 13:00:00"}, {"u-e1", "2026-03-02 12:00:00"}, {"u-e3", "2026-03-01 12:00:00"}})
                t.update("insert into code_ground_submissions (user_id, problem_key, language, code, verdict, passed_count, total_count, created_at) values (?,?,?,?,?,?,?,?)", x[0], "p1", "python", "c", "ACCEPTED", 1, 1, x[1]);
            // AI interviews: ready, needs practice, failed, in progress; answers: 2 voice (120 and 100 words a minute), 2 typed
            Object[][] ai = {{e1, "u-e1", "COMPLETED", "FREE", "READY"}, {e2, "u-e2", "COMPLETED", "PAID", "NEEDS_PRACTICE"}, {e3, "u-e3", "FAILED", "FREE", null}, {e5, "u-e5", "IN_PROGRESS", "FREE", null}};
            String[] sids = new String[4];
            for (int i = 0; i < ai.length; i++) {
                sids[i] = id();
                t.update("insert into ai_interview_sessions (id, college_id, student_id, user_id, interview_type, difficulty, role_title, status, planned_questions, credit_source, consent_at, started_at)"
                        + " values (?,?,?,?,?,?,?,?,?,?,?,?)", sids[i], c, ai[i][0], ai[i][1], "TECHNICAL", "EASY", "SDE", ai[i][2], 5, ai[i][3], "2026-03-05 09:00:00", "2026-03-05 09:00:00");
                if (ai[i][4] != null) t.update("insert into ai_interview_reports (id, session_id, overall_score, recommendation, model) values (?,?,?,?,?)", id(), sids[i], 60, ai[i][4], "m");
            }
            Object[][] an = {{sids[0], "VOICE", 120}, {sids[0], "VOICE", 100}, {sids[0], "TEXT", null}, {sids[1], "TEXT", null}};
            for (Object[] x : an) t.update("insert into ai_interview_answers (id, session_id, question_id, transcript, input_mode, words_per_minute, answered_at) values (?,?,?,?,?,?,?)", id(), x[0], id(), "t", x[1], x[2], "2026-03-05 09:10:00");
            for (Object[] p : new Object[][]{{"PAID", 49900}, {"PAID", 10000}, {"PENDING", 20000}})
                t.update("insert into interview_purchases (id, college_id, student_id, user_id, quantity, amount_paise, status, reference, created_at) values (?,?,?,?,?,?,?,?,?)", id(), c, e1, "u-e1", 1, p[1], p[0], id().substring(0, 12), "2026-03-05 09:00:00");
            // NOC: approved after 2 days, rejected after 1, one waiting
            Object[][] noc = {{e1, "u-e1", "APPROVED", "2026-03-01 00:00:00", "2026-03-03 00:00:00"}, {e2, "u-e2", "REJECTED", "2026-03-01 00:00:00", "2026-03-02 00:00:00"}, {e3, "u-e3", "PENDING", "2026-03-01 00:00:00", null}};
            for (Object[] n : noc) t.update("insert into off_campus_noc_requests (id, application_id, job_id, student_id, user_id, college_id, offer_file_id, status, decided_at, created_at) values (?,?,?,?,?,?,?,?,?,?)",
                    id(), id(), id(), n[0], n[1], c, id(), n[2], n[4], n[3]);
            // team: a coordinator who logged in today and a viewer who has not for 100 days
            t.update("insert into college_members (id, college_id, user_id, role, status, last_login_at) values (?,?,?,?,?,now())", id(), c, "u-e-m1", "COLLEGE_COORDINATOR", "ACTIVE");
            t.update("insert into college_members (id, college_id, user_id, role, status, last_login_at) values (?,?,?,?,?,date_sub(now(), interval 100 day))", id(), c, "u-e-m2", "COLLEGE_VIEWER", "ACTIVE");
            Object[][] inv = {{"2026-03-02 00:00:00", null, null, "2099-01-01 00:00:00"}, {null, "2026-03-02 00:00:00", null, "2099-01-01 00:00:00"}, {null, null, null, "2020-01-01 00:00:00"}, {null, null, null, "2099-01-01 00:00:00"}};
            for (int i = 0; i < inv.length; i++)
                t.update("insert into college_invites (id, college_id, email, full_name, role, token_hash, expires_at, accepted_at, revoked_at, invited_by) values (?,?,?,?,?,?,?,?,?,?)",
                        id(), c, "i" + i + "@echo.test", "N", "COLLEGE_VIEWER", id(), inv[i][3], inv[i][0], inv[i][1], "u-x");
            for (int i = 0; i < 3; i++) t.update("insert into college_audit_logs (id, college_id, actor_user_id, actor_name, action, entity_type, summary) values (?,?,?,?,?,?,?)", id(), c, "u-x", "Echo Actor", "ECHO_ACTION", "STUDENT", "s");
            Object[][] imp = {{0, 100, 10}, {0, 100, 0}, {1, 50, 50}};
            for (Object[] j : imp) t.update("insert into college_import_jobs (id, college_id, file_name, dry_run, total_rows, error_rows, created_by) values (?,?,?,?,?,?,?)", id(), c, "f.xlsx", j[0], j[1], j[2], "u-x");
            t.update("insert into college_scheduled_reports (id, college_id, report_type, format, frequency, recipients, active, created_by, next_run_at) values (?,?,?,?,?,?,?,?,now())", id(), c, "PLACEMENT", "XLSX", "WEEKLY", "a@b.c", 1, "u-x");
            t.update("insert into college_scheduled_reports (id, college_id, report_type, format, frequency, recipients, active, created_by, next_run_at) values (?,?,?,?,?,?,?,?,now())", id(), c, "OFFERS", "PDF", "MONTHLY", "a@b.c", 0, "u-x");
            for (int i = 0; i < 2; i++) t.update("insert into college_files (id, college_id, original_name, stored_name, content_type, size_bytes, category, uploaded_by) values (?,?,?,?,?,?,?,?)", id(), c, "f" + i, "s" + i, "x/y", 1048576, "DOCUMENT", "u-x");
            Object[][] tk = {{"OPEN", "2026-03-01 10:00:00", null}, {"CLOSED", "2026-03-01 10:00:00", "2026-03-01 14:00:00"}, {"CLOSED", "2026-03-02 08:00:00", "2026-03-02 10:00:00"}};
            for (Object[] x : tk) t.update("insert into support_tickets (id, user_id, user_name, user_email, user_role, portal, college_id, category, subject, message, status, created_at, replied_at) values (?,?,?,?,?,?,?,?,?,?,?,?,?)",
                    id(), "u-x", "N", "n@e.t", "COLLEGE_ADMIN", "COLLEGE", c, "GENERAL", "s", "m", x[0], x[1], x[2]);
        });
    }

    /** The wider numbers, counted by hand from seedEcho. */
    @Test @Order(1)
    void echoWiderNumbersAreExactlyWhatWeSeeded() {
        // offers after they are made: 1 joined + 2 accepted; the joining took 30 days; 1 of the 4 live offers has its letter
        assertThat(run(echo, "offer_joining_rate", Dimension.NONE, null).value()).isEqualTo(33.3);
        assertThat(run(echo, "offer_joining_days", Dimension.NONE, null).value()).isEqualTo(30.0);
        assertThat(run(echo, "offer_letter_rate", Dimension.NONE, null).value()).isEqualTo(25.0);
        assertThat(run(echo, "linkedin_github_rate", Dimension.NONE, null).value()).isEqualTo(33.3);       // e1, e2 of 6
        assertThat(run(echo, "avg_drive_stipend", Dimension.NONE, null).value()).isEqualTo(20000.0);
        assertThat(run(echo, "drives_with_bond", Dimension.NONE, null).value()).isEqualTo(1);
        assertThat(run(echo, "avg_bond_months", Dimension.NONE, null).value()).isEqualTo(12.0);
        // eligibility: D1 -> e1, e2 (included by hand), e3; D2 (COMP) -> e2 only (e1, e3 excluded by hand); the debarred e4, the draft D3 and the rest do not count
        assertThat(run(echo, "drive_eligible_students", Dimension.NONE, null).value()).isEqualTo(4);
        assertThat(byLabel(run(echo, "drive_eligible_students", Dimension.DRIVE, null))).containsEntry("D1 \u00b7 ECHO Acme", 3.0).containsEntry("D2 \u00b7 ECHO Beta", 1.0);
        assertThat(run(echo, "drive_apply_rate", Dimension.NONE, null).value()).isEqualTo(50.0);             // e1 on D1 and e2 on D2 applied; e3 withdrew; e2 on D1 did not
        assertThat(run(echo, "drive_not_applied", Dimension.NONE, null).value()).isEqualTo(2);
        assertThat(byLabel(run(echo, "eligibility_overrides", Dimension.ACTION, null))).containsEntry("Included", 1.0).containsEntry("Excluded", 2.0);
        assertThat(run(echo, "application_withdrawal_rate", Dimension.NONE, null).value()).isEqualTo(25.0);
        assertThat(run(echo, "apply_days_before_deadline", Dimension.NONE, null).value()).isEqualTo(2.0);
        // interviews
        assertThat(run(echo, "interview_reschedule_rate", Dimension.NONE, null).value()).isEqualTo(40.0);
        assertThat(run(echo, "interview_no_show_rate", Dimension.NONE, null).value()).isEqualTo(33.3);
        assertThat(run(echo, "interview_reminder_rate", Dimension.NONE, null).value()).isEqualTo(100.0);
        assertThat(byLabel(run(echo, "interviews", Dimension.MODE, null))).containsEntry("Online", 2.0).containsEntry("In person", 1.0).containsEntry("Not set", 2.0);
        assertThat(run(echo, "interview_technical_rating", Dimension.NONE, null).value()).isEqualTo(4.0);
        assertThat(run(echo, "interview_communication_rating", Dimension.NONE, null).value()).isEqualTo(3.0);
        assertThat(run(echo, "interview_attitude_rating", Dimension.NONE, null).value()).isEqualTo(4.0);
        // companies
        assertThat(run(echo, "repeat_companies", Dimension.NONE, null).value()).isEqualTo(1);               // Acme hired in 2025 and 2026
        assertThat(run(echo, "new_companies", Dimension.NONE, null).value()).isEqualTo(2);
        assertThat(run(echo, "mou_expiring_soon", Dimension.NONE, null).value()).isEqualTo(1);
        assertThat(run(echo, "follow_ups_overdue", Dimension.NONE, null).value()).isEqualTo(1);            // the deleted company's does not count
        assertThat(run(echo, "company_contact_coverage", Dimension.NONE, null).value()).isEqualTo(50.0);
        assertThat(run(echo, "company_rating", Dimension.NONE, null).value()).isEqualTo(4.0);
        assertThat(run(echo, "company_feedback_count", Dimension.NONE, null).value()).isEqualTo(3);
        assertThat(byLabel(run(echo, "companies", Dimension.INDUSTRY, null))).containsEntry("IT services", 1.0).containsEntry("Banking", 1.0);
        // documents
        assertThat(run(echo, "documents_verify_days", Dimension.NONE, null).value()).isEqualTo(1.5);
        assertThat(run(echo, "documents_pending_over_week", Dimension.NONE, null).value()).isEqualTo(1);
        // tests and Code ground
        assertThat(run(echo, "test_auto_submits", Dimension.NONE, null).value()).isEqualTo(2);
        assertThat(byLabel(run(echo, "test_auto_submits", Dimension.REASON, null))).containsEntry("TAB_SWITCH", 1.0).containsEntry("TIME_UP", 1.0);
        assertThat(run(echo, "attempts_with_extra_time", Dimension.NONE, null).value()).isEqualTo(1);
        assertThat(run(echo, "test_reviews_pending", Dimension.NONE, null).value()).isEqualTo(1);
        assertThat(run(echo, "college_tests", Dimension.NONE, null).value()).isEqualTo(3);
        assertThat(run(echo, "test_results_released_rate", Dimension.NONE, null).value()).isEqualTo(50.0);
        assertThat(run(echo, "test_participation_rate", Dimension.NONE, null).value()).isEqualTo(33.3);
        assertThat(run(echo, "code_practice_days", Dimension.NONE, null).value()).isEqualTo(3);
        assertThat(byLabel(run(echo, "placement_rate", Dimension.ENGAGEMENT, null))).containsEntry("Tests and Code ground", 100.0).containsEntry("Tests only", 0.0)
                .containsEntry("Code ground only", 100.0).containsEntry("Neither", 50.0);
        assertThat(byLabel(run(echo, "students_total", Dimension.DEGREE, null))).containsEntry("B.Tech", 2.0).containsEntry("M.Tech", 1.0).containsEntry("Not given", 3.0);
        assertThat(byLabel(run(echo, "students_total", Dimension.GAP, null))).containsEntry("No gap", 4.0).containsEntry("1 year", 1.0).containsEntry("2+ years", 1.0); // the rest default to no gap
        assertThat(run(echo, "at_risk_students", Dimension.NONE, null).value()).isEqualTo(1);                // e6 only: unplaced, no application, no test
        // AI interviews
        assertThat(run(echo, "ai_interview_completion_rate", Dimension.NONE, null).value()).isEqualTo(50.0);
        assertThat(byLabel(run(echo, "ai_readiness", Dimension.READINESS, null))).containsEntry("Ready", 1.0).containsEntry("Needs practice", 1.0);
        assertThat(byLabel(run(echo, "ai_interviews", Dimension.SOURCE, null))).containsEntry("FREE", 3.0).containsEntry("PAID", 1.0);
        assertThat(run(echo, "ai_voice_answer_rate", Dimension.NONE, null).value()).isEqualTo(50.0);
        assertThat(run(echo, "ai_speaking_pace", Dimension.NONE, null).value()).isEqualTo(110.0);
        assertThat(run(echo, "interview_purchases", Dimension.NONE, null).value()).isEqualTo(3);
        assertThat(run(echo, "interview_purchase_amount", Dimension.NONE, null).value()).isEqualTo(599.0);
        // NOC
        assertThat(run(echo, "noc_requests", Dimension.NONE, null).value()).isEqualTo(3);
        assertThat(run(echo, "noc_approval_rate", Dimension.NONE, null).value()).isEqualTo(50.0);
        assertThat(run(echo, "noc_decision_days", Dimension.NONE, null).value()).isEqualTo(1.5);
        // team and activity
        assertThat(byLabel(run(echo, "team_members", Dimension.ROLE, null))).containsEntry("Coordinator", 1.0).containsEntry("Viewer", 1.0);
        assertThat(byLabel(run(echo, "team_inactive_members", Dimension.ROLE, null))).containsEntry("Viewer", 1.0).doesNotContainKey("Coordinator");
        assertThat(byLabel(run(echo, "team_invites", Dimension.STATUS, null))).containsEntry("Joined", 1.0).containsEntry("Revoked", 1.0).containsEntry("Expired", 1.0).containsEntry("Waiting", 1.0);
        assertThat(byLabel(run(echo, "audit_events", Dimension.ACTOR, null))).containsEntry("Echo Actor", 3.0);
        assertThat(run(echo, "import_jobs", Dimension.NONE, null).value()).isEqualTo(2);
        assertThat(run(echo, "import_error_rate", Dimension.NONE, null).value()).isEqualTo(5.0);
        assertThat(byLabel(run(echo, "scheduled_reports", Dimension.STATUS, null))).containsEntry("Active", 1.0).containsEntry("Paused", 1.0);
        assertThat(run(echo, "college_storage_mb", Dimension.NONE, null).value()).isEqualTo(2.0);
        assertThat(run(echo, "support_tickets", Dimension.NONE, null).value()).isEqualTo(3);
        assertThat(run(echo, "support_reply_hours", Dimension.NONE, null).value()).isEqualTo(3.0);
        // the students behind eligibility are listed once each
        WidgetSpec w = new WidgetSpec("w", "t", WidgetType.KPI, "drive_eligible_students", Dimension.NONE, null, null, null, null, null, "sm");
        assertThat(engine.drill(w, null, echo, 200).rows()).extracting(r -> r.roll()).containsExactlyInAnyOrder("ECHO-1", "ECHO-2", "ECHO-3");
    }

    /** The extra examination numbers, counted by hand from seedAlphaExam. */
    @Test @Order(1)
    void alphaExamExtrasAreExactlyWhatWeSeeded() {
        assertThat(run(alpha, "exam_proctoring_setup", Dimension.NONE, null).value()).isEqualTo(4);
        assertThat(byLabel(run(alpha, "exam_proctoring_setup", Dimension.PROCTOR, null))).containsEntry("Camera, Tab switch", 1.0).containsEntry("Camera", 1.0).containsEntry("No proctoring", 2.0);
        assertThat(run(alpha, "exam_paper_approval_hours", Dimension.NONE, null).value()).isEqualTo(21.0);  // 30 h and 12 h
        assertThat(run(alpha, "exam_duty_hours", Dimension.NONE, null).value()).isEqualTo(12.0);             // 3 duties of 4 h
        assertThat(byLabel(run(alpha, "exam_duty_hours", Dimension.LAB, null))).containsEntry("ALPHA Lab 1", 8.0).containsEntry("ALPHA Lab 2", 4.0);
        assertThat(run(alpha, "exam_lab_utilisation", Dimension.NONE, null).value()).isEqualTo(6.1);         // (2/30, 1/20, 2/30) averaged
        assertThat(byLabel(run(alpha, "exam_lab_utilisation", Dimension.LAB, null))).containsEntry("ALPHA Lab 1", 6.7).containsEntry("ALPHA Lab 2", 5.0);
        assertThat(run(alpha, "exam_notices_with_files_rate", Dimension.NONE, null).value()).isEqualTo(50.0);
        assertThat(run(alpha, "exam_message_read_hours", Dimension.NONE, null).value()).isEqualTo(1.0);
        assertThat(byLabel(run(alpha, "exam_papers_written", Dimension.SCORE_BAND, null))).containsEntry("80% and above", 1.0).containsEntry("40-60%", 1.0).hasSize(2);
    }

    /** The campus examination numbers (V56-V63), counted by hand from seedAlphaExam. */
    @Test @Order(1)
    void alphaExamNumbersAreExactlyWhatWeSeeded() {
        // rounds and papers: 2 rounds; 4 papers (2 approved, 1 submitted, 1 awaiting)
        assertThat(run(alpha, "exam_cycles", Dimension.NONE, null).value()).isEqualTo(2);
        assertThat(byLabel(run(alpha, "exam_cycles", Dimension.STATUS, null))).containsEntry("PUBLISHED", 1.0).containsEntry("DRAFT", 1.0);
        assertThat(run(alpha, "exam_papers", Dimension.NONE, null).value()).isEqualTo(4);
        assertThat(byLabel(run(alpha, "exam_papers", Dimension.STATUS, null))).containsEntry("APPROVED", 2.0).containsEntry("SUBMITTED", 1.0).containsEntry("AWAITING_PAPER", 1.0);
        assertThat(byLabel(run(alpha, "exam_papers", Dimension.BRANCH, null))).containsEntry("COMP", 2.0).containsEntry("IT", 1.0).containsEntry("Unknown", 1.0); // the common subject has no department
        assertThat(byLabel(run(alpha, "exam_papers", Dimension.TYPE, null))).containsEntry("SESSIONAL_1", 3.0).containsEntry("END_SEMESTER", 1.0);
        assertThat(byLabel(run(alpha, "exam_papers", Dimension.CYCLE, null))).containsEntry("ALPHA Sessional 1 \u00b7 2025-2026", 3.0);
        assertThat(byLabel(run(alpha, "exam_papers", Dimension.YEAR, null))).containsEntry("2025", 1.0).containsEntry("2026", 2.0).containsEntry("2099", 1.0);
        assertThat(engine.run(new WidgetSpec("w", "t", WidgetType.KPI, "exam_papers", Dimension.NONE, null, null, LocalDate.of(2026, 1, 1), LocalDate.of(2026, 12, 31), null, "sm"), alpha).value())
                .isEqualTo(2);                                                                                // a paper is dated: the calendar year (the scope enforcer turns "2026" into these dates)
        assertThat(run(alpha, "exam_paper_approval_rate", Dimension.NONE, null).value()).isEqualTo(50.0);
        assertThat(run(alpha, "exam_marks_locked_rate", Dimension.NONE, null).value()).isEqualTo(33.3);      // 3 papers held, 1 locked (the future one is not held)
        assertThat(run(alpha, "exam_seats_told_rate", Dimension.NONE, null).value()).isEqualTo(50.0);        // 2 papers have seats, 1 sent
        assertThat(run(alpha, "exam_reminders_sent", Dimension.NONE, null).value()).isEqualTo(3);
        // registrations: the deleted student's row never counts
        assertThat(run(alpha, "exam_registrations", Dimension.NONE, null).value()).isEqualTo(9);
        assertThat(run(alpha, "exam_students_examined", Dimension.NONE, null).value()).isEqualTo(4);
        assertThat(byLabel(run(alpha, "exam_registrations", Dimension.BATCH, null))).containsEntry("2025", 6.0).containsEntry("2026", 3.0);
        assertThat(run(alpha, "exam_registrations", Dimension.NONE, 2025).value()).isEqualTo(6);              // a student number: the batch
        assertThat(byLabel(run(alpha, "exam_registrations", Dimension.BRANCH, null))).containsEntry("COMP", 6.0).containsEntry("IT", 3.0);
        assertThat(run(alpha, "exam_registrations", Dimension.NONE, null, com.proveyu.cxo.domain.CxoModel.Filter.of(Dimension.GENDER, "Female")).value()).isEqualTo(5); // s1 (F): papers 1, 2, 4; s3 (Female): papers 1, 2
        assertThat(run(alpha, "exam_appearance_rate", Dimension.NONE, null).value()).isEqualTo(66.7);        // paper 1 only (it has a test): 2 of 3 submitted
        // results: best submitted attempt per student and paper (80% and 50%)
        assertThat(run(alpha, "exam_papers_written", Dimension.NONE, null).value()).isEqualTo(2);
        assertThat(run(alpha, "exam_avg_score", Dimension.NONE, null).value()).isEqualTo(65.0);
        assertThat(byLabel(run(alpha, "exam_avg_score", Dimension.BRANCH, null))).containsEntry("COMP", 65.0);
        // roll call, labs, seats, duties
        assertThat(byLabel(run(alpha, "exam_rollcall", Dimension.STATUS, null))).containsEntry("PRESENT", 3.0).containsEntry("ABSENT", 2.0);
        assertThat(run(alpha, "exam_attendance_rate", Dimension.NONE, null).value()).isEqualTo(60.0);
        assertThat(run(alpha, "exam_seats_allotted", Dimension.NONE, null).value()).isEqualTo(5);
        assertThat(byLabel(run(alpha, "exam_seats_allotted", Dimension.LAB, null))).containsEntry("ALPHA Lab 1", 4.0).containsEntry("ALPHA Lab 2", 1.0);
        assertThat(run(alpha, "exam_labs", Dimension.NONE, null).value()).isEqualTo(2);
        assertThat(run(alpha, "exam_lab_capacity", Dimension.NONE, null).value()).isEqualTo(50);
        assertThat(byLabel(run(alpha, "exam_lab_capacity", Dimension.LAB, null))).containsEntry("ALPHA Lab 1", 30.0).containsEntry("ALPHA Lab 2", 20.0);
        assertThat(run(alpha, "exam_duties", Dimension.NONE, null).value()).isEqualTo(3);
        assertThat(run(alpha, "exam_invigilators", Dimension.NONE, null).value()).isEqualTo(2);
        assertThat(byLabel(run(alpha, "exam_duties", Dimension.ROLE, null))).containsEntry("EXAM_HEAD", 2.0).containsEntry("HOD", 1.0);
        // notices and messages
        assertThat(run(alpha, "exam_notices", Dimension.NONE, null).value()).isEqualTo(2);
        assertThat(byLabel(run(alpha, "exam_notices", Dimension.TYPE, null))).containsEntry("ALL", 1.0).containsEntry("CYCLE", 1.0);
        assertThat(run(alpha, "exam_notice_read_rate", Dimension.NONE, null).value()).isEqualTo(50.0);
        assertThat(byLabel(run(alpha, "exam_notice_read_rate", Dimension.BRANCH, null))).containsEntry("COMP", 33.3).containsEntry("IT", 100.0);
        assertThat(run(alpha, "exam_messages", Dimension.NONE, null).value()).isEqualTo(3);
        assertThat(byLabel(run(alpha, "exam_messages", Dimension.TYPE, null))).containsEntry("MESSAGE", 1.0).containsEntry("HELP", 2.0);
        assertThat(run(alpha, "exam_message_read_rate", Dimension.NONE, null).value()).isEqualTo(50.0);
        // staff, subjects, sections, class teachers, electives
        assertThat(run(alpha, "exam_staff", Dimension.NONE, null).value()).isEqualTo(3);                      // the revoked account is not staff any more
        assertThat(byLabel(run(alpha, "exam_staff", Dimension.ROLE, null))).containsEntry("EXAM_HEAD", 1.0).containsEntry("HOD", 1.0).containsEntry("TEACHER", 1.0);
        assertThat(run(alpha, "exam_subjects", Dimension.NONE, null).value()).isEqualTo(3);                   // the inactive subject is not counted
        assertThat(byLabel(run(alpha, "exam_subjects", Dimension.TYPE, null))).containsEntry("Core", 2.0).containsEntry("Elective", 1.0);
        assertThat(byLabel(run(alpha, "exam_subjects", Dimension.BRANCH, null))).containsEntry("COMP", 1.0).containsEntry("IT", 1.0).containsEntry("Common", 1.0);
        assertThat(run(alpha, "exam_sections", Dimension.NONE, null).value()).isEqualTo(3);
        assertThat(run(alpha, "exam_sections", Dimension.NONE, 2025).value()).isEqualTo(2);
        assertThat(run(alpha, "exam_class_teacher_coverage", Dimension.NONE, null).value()).isEqualTo(66.7);
        assertThat(byLabel(run(alpha, "exam_class_teacher_coverage", Dimension.BRANCH, null))).containsEntry("COMP", 50.0).containsEntry("IT", 100.0);
        assertThat(run(alpha, "exam_students_in_sections", Dimension.NONE, null).value()).isEqualTo(4);       // s5 has no section, s6 is deleted
        assertThat(byLabel(run(alpha, "exam_students_in_sections", Dimension.SEMESTER, null))).containsEntry("Semester 1", 2.0).containsEntry("Semester 3", 2.0);
        assertThat(run(alpha, "exam_elective_registrations", Dimension.NONE, null).value()).isEqualTo(2);     // s3, s4 (the deleted student's row is not counted)
        assertThat(run(alpha, "exam_registration_changes", Dimension.NONE, null).value()).isEqualTo(3);
        assertThat(byLabel(run(alpha, "exam_registration_changes", Dimension.TYPE, null))).containsEntry("ADDED", 2.0).containsEntry("REMOVED", 1.0);
        // programmes
        assertThat(run(alpha, "programmes", Dimension.NONE, null).value()).isEqualTo(2);
        assertThat(run(alpha, "programme_course_years", Dimension.NONE, null).value()).isEqualTo(4);
        assertThat(byLabel(run(alpha, "programme_course_years", Dimension.PROGRAMME, null))).containsEntry("B.Tech", 4.0).containsEntry("MBA", 2.0);
        assertThat(byLabel(run(alpha, "students_by_programme", Dimension.PROGRAMME, null))).containsEntry("B.Tech", 3.0).containsEntry("Not in the list", 2.0); // "btech" is B.Tech
    }

    @Test @Order(2)
    void alphaIsTheSameBeforeAndAfterOtherCollegesExist() throws Exception {
        alphaBefore = snapshot(alpha);
        assertThat(alphaBefore.size()).isGreaterThan(2000);
        bravo = newCollege();
        seedRandom(bravo, "BRAVO", 60, 42L, false);
        charlie = newCollege();
        seedRandom(charlie, "CHARLIE", 25, 7L, true);
        delta = newCollege(); // nothing at all
        Map<String, String> after = snapshot(alpha);
        assertThat(after.keySet()).isEqualTo(alphaBefore.keySet());
        List<String> changed = new ArrayList<>();
        for (var e : alphaBefore.entrySet()) if (!e.getValue().equals(after.get(e.getKey()))) changed.add(e.getKey() + " : " + e.getValue() + " -> " + after.get(e.getKey()));
        assertThat(changed).as("ALPHA's numbers or student lists changed when other colleges were added").isEmpty();
        // and nothing of the others is in any of ALPHA's labels or lists
        assertThat(after.values().stream().filter(v -> v.contains("BRAVO") || v.contains("CHARLIE")).toList()).isEmpty();
        // the others are really there (so the check above could have failed)
        assertThat(run(bravo, "students_total", Dimension.NONE, null).value()).isGreaterThan(30);
        assertThat(run(bravo, "offers", Dimension.NONE, null).value()).isGreaterThan(20);
        assertThat(run(bravo, "code_submissions", Dimension.NONE, null).value()).isGreaterThan(20);
    }

    @Test @Order(3)
    void bravoIsTheSameBeforeAndAfterMoreDataIsAddedToAlpha() {
        bravoBefore = snapshot(bravo);
        assertThat(bravoBefore.values().stream().filter(v -> v.contains("ALPHA") || v.contains("CHARLIE")).toList()).isEmpty();
        seedRandom(alpha, "ALPHAX", 40, 99L, false); // a lot more ALPHA data, with the same branch codes
        Map<String, String> after = snapshot(bravo);
        List<String> changed = new ArrayList<>();
        for (var e : bravoBefore.entrySet()) if (!e.getValue().equals(after.get(e.getKey()))) changed.add(e.getKey());
        assertThat(changed).as("BRAVO's numbers changed when ALPHA got more data").isEmpty();
    }

    @Test @Order(4)
    void oddAndEmptyCollegesNeverFailAndShowNothingInvented() {
        Map<String, String> empty = snapshot(delta);
        for (var e : empty.entrySet()) {
            String v = e.getValue();
            // registering a college legitimately leaves its first admin (team) and the "college registered" audit entry
            if (e.getKey().startsWith("audit_events|") || e.getKey().startsWith("team_members|") || e.getKey().startsWith("team_inactive_members|")) continue;
            if (e.getKey().startsWith("drill|")) { assertThat(v).as(e.getKey()).isEqualTo("[]"); continue; }
            if (e.getKey().endsWith("|years")) { assertThat(v).as(e.getKey()).matches("\\[.*\\]\\|\\[.*\\]"); continue; }
            String[] p = v.split("\\|", 3);
            assertThat(p[0]).as(e.getKey()).isIn("null", "0.0");
            assertThat(p[2].replaceAll("[\\[\\], ]|null|0\\.0", "")).as(e.getKey()).isEmpty(); // every value in the list is 0 or null
        }
        Map<String, String> odd = snapshot(charlie); // no branches, no genders, no CGPA, offers without a package, a deleted company
        assertThat(odd).isNotEmpty();
        assertThat(odd.values().stream().filter(v -> v.contains("ALPHA") || v.contains("BRAVO")).toList()).isEmpty();
        assertThat(run(charlie, "median_ctc", Dimension.NONE, null).value()).isNotNull(); // some offers have a package
        assertThat(byLabel(run(charlie, "students_total", Dimension.GENDER, null))).containsOnlyKeys("Not given");
        assertThat(byLabel(run(charlie, "students_total", Dimension.CGPA_BAND, null))).containsOnlyKeys("No CGPA");
        assertThat(byLabel(run(charlie, "students_total", Dimension.BRANCH, null))).containsOnlyKeys("Unknown");
    }
}
