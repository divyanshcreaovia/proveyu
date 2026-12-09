package com.proveyu.cxo.application;

import com.proveyu.cxo.domain.CxoModel.Dimension;
import com.proveyu.cxo.domain.CxoModel.Filter;
import com.proveyu.cxo.domain.CxoModel.MetricInfo;
import com.proveyu.cxo.domain.CxoModel.Unit;
import com.proveyu.cxo.domain.CxoModel.WidgetSpec;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static com.proveyu.cxo.domain.CxoModel.Dimension.*;

/**
 * The semantic layer of the CXO portal: every number a dashboard can show, written once as fixed SQL.
 * <p>
 * The AI only picks a metric key, a dimension from that metric's list and optional filters. {@link #build} turns that into SQL from
 * the fragments below; filter values are always bind parameters and the college id is always the first parameters, taken from the
 * signed-in account. Nothing the model writes is ever concatenated into SQL.
 */
@Component
public class MetricCatalog {

    /** Offers that count as an offer (not declined or revoked). */
    private static final String ACTIVE_OFFER = "('OFFERED','ACCEPTED','JOINED')";
    /** Offers that make a student placed. */
    private static final String PLACED_OFFER = "('ACCEPTED','JOINED')";

    /**
     * Gender as typed by each college ("M", "male", "Female", "F", "girl"...) read as one of Male / Female / Other / Not given, so the
     * same people are never split over "M" and "Male".
     */
    static final String GENDER_SQL = "case when upper(trim(s.gender)) in ('M','MALE','BOY','MAN') then 'Male'"
            + " when upper(trim(s.gender)) in ('F','FEMALE','GIRL','WOMAN') then 'Female'"
            + " when s.gender is null or trim(s.gender) = '' then 'Not given' else 'Other' end";

    /** Splits a widget can also be filtered by ("only TCS", "only girls", "hard problems", "CGPA 8 and above"). */
    public static final Set<Dimension> FILTERABLE = EnumSet.of(COMPANY, GENDER, DIFFICULTY, TOPIC, TIER, LANGUAGE, CGPA_BAND, CTC_BAND, TYPE, BACKLOG,
            TENTH_BAND, TWELFTH_BAND, BRANCH);

    /**
     * Splits that list every group of the college (all its branches, statuses, tiers...): shown whole unless a "top N" was asked, so a
     * university with 25 branches sees all 25. Rankings (companies, tests, students, jobs, announcements) show the top N instead.
     */
    public static final Set<Dimension> COMPLETE = EnumSet.of(BRANCH, TOPIC, DIFFICULTY, GENDER, CGPA_BAND, LANGUAGE, TYPE, STATUS, TIER,
            CTC_BAND, ROUND, STAGE, BACKLOG, TENTH_BAND, TWELFTH_BAND, CYCLE, LAB, SECTION, SEMESTER, ROLE, PROGRAMME,
            DEGREE, GAP, MODE, SOURCE, REASON, READINESS, ACTION, SCORE_BAND, PROCTOR, ENGAGEMENT);

    /** The most groups a split returns: every group of a complete split (within reason), else the top N asked (10 by default, at most 20). */
    public static int groupLimit(Dimension dim, Integer asked) {
        if (dim == MONTH) return 36;
        if (dim == BATCH || dim == YEAR) return 12;
        if (dim == STUDENT) return clamp(asked, 3, 50, 50);
        if (COMPLETE.contains(dim)) return asked == null ? 500 : clamp(asked, 3, 500, 500);
        return clamp(asked, 3, 20, 10);
    }

    private static final String CGPA_BAND_SQL = """
            case when s.cgpa is null then 'No CGPA' when s.cgpa < 6 then 'Below 6' when s.cgpa < 7 then '6-7' when s.cgpa < 8 then '7-8'
                 when s.cgpa < 9 then '8-9' else '9 and above' end""";

    private static final String DEGREE_SQL = "coalesce(nullif(trim(s.degree), ''), 'Not given')";
    private static final String GAP_SQL = "case when s.gap_years is null then 'Not given' when s.gap_years = 0 then 'No gap' when s.gap_years = 1 then '1 year' else '2+ years' end";
    /** What a student did to prepare: submitted a test, solved on Code ground, both or neither. */
    private static final String ENGAGEMENT_SQL = "case when exists(select 1 from prep_attempts xa where xa.user_id = s.user_id and xa.submitted_at is not null)"
            + " and exists(select 1 from code_ground_submissions xc where xc.user_id = s.user_id) then 'Tests and Code ground'"
            + " when exists(select 1 from prep_attempts xa where xa.user_id = s.user_id and xa.submitted_at is not null) then 'Tests only'"
            + " when exists(select 1 from code_ground_submissions xc where xc.user_id = s.user_id) then 'Code ground only' else 'Neither' end";
    private static final String DRIVE_LABEL_SQL = "concat(coalesce(%1$s.title, 'Direct offer'), ' \u00b7 ', coalesce(c.name, '-'))";

    private static final String BACKLOG_SQL = "case when s.active_backlogs is null then 'Not given' when s.active_backlogs > 0 then 'With backlogs' else 'No backlogs' end";

    private static String percentBand(String col) {
        return "case when " + col + " is null then 'Not given' when " + col + " < 60 then 'Below 60%' when " + col + " < 70 then '60-70%' when "
                + col + " < 80 then '70-80%' when " + col + " < 90 then '80-90%' else '90% and above' end";
    }

    private static final String TENTH_BAND_SQL = percentBand("s.tenth_percent"), TWELFTH_BAND_SQL = percentBand("s.twelfth_percent");

    /** The type of the drive an offer came from (ON_CAMPUS, OFF_CAMPUS, POOL, INTERNSHIP, PPO), DIRECT for an offer recorded without a drive. */
    private static final String INTERVIEW_MODE_SQL = "case when nullif(trim(i.meeting_link), '') is not null then 'Online' when nullif(trim(i.room), '') is not null then 'In person' else 'Not set' end";

    private static final String OFFER_TYPE_SQL = "coalesce(dr.drive_type, 'DIRECT')";

    /** The column a range filter compares, per split. */
    private static final Map<Dimension, String> RANGE_COL = Map.of(CGPA_BAND, "s.cgpa", CTC_BAND, "o.ctc_lpa", TENTH_BAND, "s.tenth_percent",
            TWELFTH_BAND, "s.twelfth_percent");

    /** Student filters (on the students table itself): applied the same way to any metric counted over students, and to the funnel. */
    private static final Map<Dimension, String> STUDENT_SPLITS = Map.of(GENDER, GENDER_SQL, CGPA_BAND, CGPA_BAND_SQL, BACKLOG, BACKLOG_SQL,
            TENTH_BAND, TENTH_BAND_SQL, TWELFTH_BAND, TWELFTH_BAND_SQL);

    private static final String CTC_BAND_SQL = """
            case when o.ctc_lpa < 3 then 'Below 3 LPA' when o.ctc_lpa < 5 then '3-5 LPA' when o.ctc_lpa < 8 then '5-8 LPA'
                 when o.ctc_lpa < 12 then '8-12 LPA' when o.ctc_lpa < 20 then '12-20 LPA' else '20+ LPA' end""";

    /** A metric: FROM ... WHERE with {@code collegeParams} placeholders for the college id, the value, and label SQL per dimension. */
    record Def(String key, String label, String description, Unit unit, String from, int collegeParams, String value,
               Map<Dimension, String> dims, String dateCol, String batchCol, String branchCol, Map<Dimension, String> sortBy) {}

    /** A ready query: SQL and its bind parameters. */
    public record Query(String sql, List<Object> args, boolean single) {}

    private final Map<String, Def> defs = new LinkedHashMap<>();

    public MetricCatalog() {
        String student = "college_students s left join college_branches b on b.id = s.branch_id";
        String placedSet = "(select distinct student_id from college_offers where college_id = ? and status in " + PLACED_OFFER + ")";
        String offersAll = """
                from college_offers o
                join college_students s on s.id = o.student_id and s.deleted_at is null
                left join college_branches b on b.id = s.branch_id
                left join college_companies c on c.id = o.company_id
                left join college_tiers t on t.college_id = o.college_id and t.tier_rank = o.tier_rank
                left join college_drives dr on dr.id = o.drive_id
                where o.college_id = ?""";
        String offers = offersAll + " and o.status in " + ACTIVE_OFFER;
        String apps = """
                from college_applications a
                join college_students s on s.id = a.student_id and s.deleted_at is null
                left join college_branches b on b.id = s.branch_id
                left join college_drives d on d.id = a.drive_id
                left join college_companies c on c.id = d.company_id
                where a.college_id = ?""";
        String attempts = """
                from prep_attempts pa
                join college_students s on s.user_id = pa.user_id and s.college_id = ? and s.deleted_at is null
                left join college_branches b on b.id = s.branch_id
                left join prep_tests pt on pt.id = pa.test_id
                where pa.submitted_at is not null""";
        String sessions = """
                from ai_interview_sessions x
                join college_students s on s.id = x.student_id and s.deleted_at is null
                left join college_branches b on b.id = s.branch_id
                where x.college_id = ?""";

        Map<Dimension, String> studentDims = dims(BRANCH, "b.code", BATCH, "cast(s.batch_year as char)", GENDER, GENDER_SQL, CGPA_BAND, CGPA_BAND_SQL,
                BACKLOG, BACKLOG_SQL, TENTH_BAND, TENTH_BAND_SQL, TWELFTH_BAND, TWELFTH_BAND_SQL, DEGREE, DEGREE_SQL, GAP, GAP_SQL, ENGAGEMENT, ENGAGEMENT_SQL);

        add(new Def("students_total", "Students", "Students on the college roll (all statuses)", Unit.COUNT,
                "from " + student + " where s.college_id = ? and s.deleted_at is null", 1, "count(*)",
                with(studentDims, STATUS, "s.status"), null, "s.batch_year", "b.code", Map.of()));
        add(new Def("placed_students", "Placed students", "Students with an accepted or joined offer", Unit.COUNT,
                "from " + student + " join " + placedSet + " p on p.student_id = s.id where s.college_id = ? and s.deleted_at is null", 2,
                "count(*)", studentDims, null, "s.batch_year", "b.code", Map.of()));
        add(new Def("placement_rate", "Placement rate", "Placed students as a % of eligible students (not debarred or opted out)", Unit.PERCENT,
                "from " + student + " left join " + placedSet + " p on p.student_id = s.id"
                        + " where s.college_id = ? and s.deleted_at is null and s.status not in ('DEBARRED','OPTED_OUT')", 2,
                "round(100 * count(p.student_id) / nullif(count(*), 0), 1)", studentDims, null, "s.batch_year", "b.code", Map.of()));
        add(new Def("unplaced_students", "Unplaced students", "Eligible students without an accepted offer yet", Unit.COUNT,
                "from " + student + " left join " + placedSet + " p on p.student_id = s.id"
                        + " where s.college_id = ? and s.deleted_at is null and s.status not in ('DEBARRED','OPTED_OUT') and p.student_id is null", 2,
                "count(*)", studentDims, null, "s.batch_year", "b.code", Map.of()));

        String multiSet = "(select student_id from college_offers where college_id = ? and status in " + ACTIVE_OFFER + " group by student_id having count(*) >= 2)";
        add(new Def("new_placements", "New placements", "Students whose first accepted offer was made in the period (use for \"placed this month\")", Unit.COUNT,
                "from " + student + " join (select student_id, min(offer_date) d from college_offers where college_id = ? and status in " + PLACED_OFFER
                        + " group by student_id) fp on fp.student_id = s.id where s.college_id = ? and s.deleted_at is null", 2, "count(*)",
                with(studentDims, MONTH, "date_format(fp.d, '%Y-%m')"), "fp.d", "s.batch_year", "b.code", Map.of()));
        add(new Def("multi_offer_students", "Students with several offers", "Students holding two or more offers (offered, accepted or joined)", Unit.COUNT,
                "from " + student + " join " + multiSet + " p on p.student_id = s.id where s.college_id = ? and s.deleted_at is null", 2,
                "count(*)", studentDims, null, "s.batch_year", "b.code", Map.of()));
        add(new Def("zero_application_students", "Students who never applied", "Eligible students who have not applied to any drive", Unit.COUNT,
                "from " + student + " left join (select distinct student_id from college_applications where college_id = ?) ap on ap.student_id = s.id"
                        + " where s.college_id = ? and s.deleted_at is null and s.status not in ('DEBARRED','OPTED_OUT') and ap.student_id is null", 2,
                "count(*)", studentDims, null, "s.batch_year", "b.code", Map.of()));
        add(new Def("student_documents", "Student documents", "Documents students uploaded to the document locker, by verification status", Unit.COUNT,
                "from college_student_documents sd join college_students s on s.id = sd.student_id and s.deleted_at is null"
                        + " left join college_branches b on b.id = s.branch_id where sd.college_id = ?", 1, "count(*)",
                dims(STATUS, "sd.verification_status", TYPE, "sd.doc_type", BRANCH, "b.code", BATCH, "cast(s.batch_year as char)"),
                null, "s.batch_year", "b.code", Map.of()));

        add(new Def("unplaced_list", "Unplaced students list", "Names of eligible students without an accepted offer, with roll number, "
                + "branch and batch, highest CGPA first (value: CGPA). Use with TABLE", Unit.CGPA,
                "from " + student + " left join " + placedSet + " p on p.student_id = s.id"
                        + " where s.college_id = ? and s.deleted_at is null and s.status not in ('DEBARRED','OPTED_OUT') and p.student_id is null", 2,
                "max(s.cgpa)", dims(STUDENT, "concat(trim(concat(coalesce(s.first_name, ''), ' ', coalesce(s.last_name, ''))), ' (', "
                        + "coalesce(s.roll_number, '-'), ') · ', coalesce(b.code, '-'), ' · ', coalesce(cast(s.batch_year as char), '-'))"),
                null, "s.batch_year", "b.code", Map.of()));

        Map<Dimension, String> offerDims = dims(MONTH, "date_format(o.offer_date, '%Y-%m')", COMPANY, "c.name", BRANCH, "b.code",
                BATCH, "cast(s.batch_year as char)", TIER, "t.name", STATUS, "o.status", GENDER, GENDER_SQL, CGPA_BAND, CGPA_BAND_SQL, TYPE, OFFER_TYPE_SQL,
                BACKLOG, BACKLOG_SQL, DRIVE, DRIVE_LABEL_SQL.formatted("dr"));
        add(new Def("offers", "Offers", "Offers made (offered, accepted or joined)", Unit.COUNT, offers, 1, "count(*)",
                offerDims, "o.offer_date", "s.batch_year", "b.code", Map.of()));
        add(new Def("avg_ctc", "Average CTC", "Average CTC of offers, in LPA", Unit.LPA, offers + " and o.ctc_lpa is not null", 1,
                "round(avg(o.ctc_lpa), 2)", without(offerDims, STATUS), "o.offer_date", "s.batch_year", "b.code", Map.of()));
        add(new Def("highest_ctc", "Highest CTC", "Highest CTC offered, in LPA", Unit.LPA, offers + " and o.ctc_lpa is not null", 1,
                "max(o.ctc_lpa)", without(offerDims, STATUS), "o.offer_date", "s.batch_year", "b.code", Map.of()));
        add(new Def("offer_decisions", "Offer decisions", "Every offer by what the student did with it: still open (offered), accepted, joined "
                + "or declined. Use with STATUS for \"how many offers were accepted or declined\"", Unit.COUNT, offersAll, 1, "count(*)",
                offerDims, "o.offer_date", "s.batch_year", "b.code", Map.of()));
        add(new Def("offer_acceptance_rate", "Offer acceptance rate", "Accepted or joined offers as a % of offers students decided on "
                + "(accepted, joined or declined; offers still open are not counted)", Unit.PERCENT,
                offersAll + " and o.status in ('ACCEPTED','JOINED','DECLINED')", 1,
                "round(100 * sum(o.status in ('ACCEPTED','JOINED')) / nullif(count(*), 0), 1)", without(offerDims, STATUS), "o.offer_date",
                "s.batch_year", "b.code", Map.of()));
        add(new Def("offers_by_ctc", "Offers by package", "Offers grouped into CTC bands", Unit.COUNT, offers + " and o.ctc_lpa is not null", 1,
                "count(*)", dims(CTC_BAND, CTC_BAND_SQL), "o.offer_date", "s.batch_year", "b.code", Map.of(CTC_BAND, "min(o.ctc_lpa)")));

        add(new Def("lowest_ctc", "Lowest CTC", "Lowest CTC offered, in LPA", Unit.LPA, offers + " and o.ctc_lpa is not null", 1,
                "min(o.ctc_lpa)", without(offerDims, STATUS), "o.offer_date", "s.batch_year", "b.code", Map.of()));
        add(new Def("median_ctc", "Median CTC", "Median (middle) CTC of offers, in LPA: half the offers are above it, half below", Unit.LPA,
                offers + " and o.ctc_lpa is not null", 1, "o.ctc_lpa", without(offerDims, STATUS), "o.offer_date", "s.batch_year", "b.code", Map.of()));
        add(new Def("companies_hired", "Companies that hired", "Different companies that made at least one offer", Unit.COUNT, offers, 1,
                "count(distinct o.company_id)", without(without(offerDims, COMPANY), STATUS), "o.offer_date", "s.batch_year", "b.code", Map.of()));
        add(new Def("avg_cgpa", "Average CGPA", "Average CGPA of students on the roll (out of 10)", Unit.SCORE,
                "from " + student + " where s.college_id = ? and s.deleted_at is null and s.cgpa is not null", 1, "round(avg(s.cgpa), 2)",
                with(studentDims, STATUS, "s.status"), null, "s.batch_year", "b.code", Map.of()));

        String drives = "from college_drives d left join college_companies c on c.id = d.company_id where d.college_id = ? and d.deleted_at is null";
        Map<Dimension, String> driveDims = dims(STATUS, "d.status", TYPE, "d.drive_type", MONTH, "date_format(d.drive_date, '%Y-%m')", COMPANY, "c.name",
                MODE, "d.mode", LOCATION, "nullif(trim(d.location), '')");
        add(new Def("drives", "Placement drives", "Placement drives (not deleted)", Unit.COUNT, drives, 1, "count(*)",
                driveDims, "d.drive_date", null, null, Map.of()));
        add(new Def("avg_drive_ctc", "Average package on offer", "Average CTC advertised by drives, in LPA", Unit.LPA, drives + " and d.ctc_lpa is not null", 1,
                "round(avg(d.ctc_lpa), 2)", without(driveDims, STATUS), "d.drive_date", null, null, Map.of()));

        Map<Dimension, String> appDims = dims(STATUS, "a.status", MONTH, "date_format(a.created_at, '%Y-%m')", COMPANY, "c.name", BRANCH, "b.code",
                BATCH, "cast(s.batch_year as char)", GENDER, GENDER_SQL, TYPE, "d.drive_type", DRIVE, DRIVE_LABEL_SQL.formatted("d"), SOURCE, "a.source");
        add(new Def("applications", "Applications", "Applications to campus drives", Unit.COUNT, apps, 1, "count(*)",
                appDims, "a.created_at", "s.batch_year", "b.code", Map.of()));
        add(new Def("selection_rate", "Selection rate", "Selected applications as a % of decided ones (selected or rejected)", Unit.PERCENT,
                apps + " and a.status in ('SELECTED','REJECTED')", 1, "round(100 * sum(a.status = 'SELECTED') / nullif(count(*), 0), 1)",
                without(appDims, STATUS), "a.created_at", "s.batch_year", "b.code", Map.of()));
        add(new Def("placement_funnel", "Placement funnel", "Students at each stage: eligible, applied, shortlisted, selected, placed", Unit.COUNT,
                null, 0, null, dims(STAGE, "stage"), null, "s.batch_year", "b.code", Map.of()));

        String rounds = """
                from college_round_results rr
                join college_drive_rounds r on r.id = rr.round_id
                join college_applications a on a.id = rr.application_id
                join college_students s on s.id = a.student_id and s.deleted_at is null
                left join college_branches b on b.id = s.branch_id
                left join college_drives d on d.id = r.drive_id
                left join college_companies c on c.id = d.company_id
                where rr.college_id = ?""";
        Map<Dimension, String> roundDims = dims(ROUND, "r.round_type", COMPANY, "c.name", BRANCH, "b.code", BATCH, "cast(s.batch_year as char)",
                MONTH, "date_format(r.scheduled_at, '%Y-%m')");
        add(new Def("round_results", "Round results", "Students' results in drive selection rounds (aptitude, coding, GD, technical, HR)",
                Unit.COUNT, rounds, 1, "count(*)", with(roundDims, STATUS, "rr.result"), "r.scheduled_at", "s.batch_year", "b.code",
                Map.of(ROUND, "min(r.seq)")));
        add(new Def("round_pass_rate", "Round pass rate", "Passed as a % of decided results (pass or fail) in drive selection rounds; "
                + "by ROUND shows where students drop off", Unit.PERCENT, rounds + " and rr.result in ('PASS','FAIL')", 1,
                "round(100 * sum(rr.result = 'PASS') / nullif(count(*), 0), 1)", roundDims, "r.scheduled_at", "s.batch_year", "b.code",
                Map.of(ROUND, "min(r.seq)")));

        add(new Def("interviews", "Interviews", "Interview slots scheduled by the placement cell", Unit.COUNT,
                "from college_interview_slots i left join college_drives d on d.id = i.drive_id left join college_companies c on c.id = d.company_id"
                        + " where i.college_id = ?", 1, "count(*)",
                dims(STATUS, "i.status", MONTH, "date_format(i.starts_at, '%Y-%m')", COMPANY, "c.name", MODE, INTERVIEW_MODE_SQL, PANEL, "nullif(trim(i.panel_name), '')"),
                "i.starts_at", null, null, Map.of()));
        add(new Def("companies", "Recruiting companies", "Companies in the college's recruiter list", Unit.COUNT,
                "from college_companies c where c.college_id = ? and c.deleted_at is null", 1, "count(*)",
                dims(STATUS, "c.mou_status", INDUSTRY, "nullif(trim(c.industry), '')", LOCATION, "nullif(trim(c.hq_location), '')"), null, null, null, Map.of()));

        Map<Dimension, String> testDims = dims(MONTH, "date_format(pa.submitted_at, '%Y-%m')", TEST, "pt.title", BRANCH, "b.code",
                BATCH, "cast(s.batch_year as char)", GENDER, GENDER_SQL, MODE, "pt.mode");
        add(new Def("mock_test_attempts", "Mock test attempts", "Submitted mock test and college test attempts", Unit.COUNT, attempts, 1,
                "count(*)", testDims, "pa.submitted_at", "s.batch_year", "b.code", Map.of()));
        add(new Def("mock_test_avg_score", "Average test score", "Average score of submitted attempts, in %", Unit.PERCENT,
                attempts + " and pa.score is not null and pa.max_score > 0", 1, "round(avg(100 * pa.score / pa.max_score), 1)",
                testDims, "pa.submitted_at", "s.batch_year", "b.code", Map.of()));

        Map<Dimension, String> aiDims = dims(MONTH, "date_format(x.started_at, '%Y-%m')", TYPE, "x.interview_type", DIFFICULTY, "case upper(trim(x.difficulty)) when 'EASY' then 'Easy' when 'MEDIUM' then 'Medium' when 'HARD' then 'Hard' end",
                BRANCH, "b.code", BATCH, "cast(s.batch_year as char)", GENDER, GENDER_SQL, SOURCE, "x.credit_source");
        add(new Def("ai_interviews", "AI mock interviews", "AI mock interviews taken by students", Unit.COUNT, sessions, 1, "count(*)",
                with(aiDims, STATUS, "x.status"), "x.started_at", "s.batch_year", "b.code", Map.of()));
        add(new Def("ai_interview_score", "AI interview score", "Average overall score of finished AI interviews (0-100)", Unit.SCORE,
                sessions.replace("where x.college_id = ?", "join ai_interview_reports r on r.session_id = x.id where x.college_id = ?"), 1,
                "round(avg(r.overall_score), 1)", aiDims, "x.started_at", "s.batch_year", "b.code", Map.of()));

        add(new Def("offcampus_applications", "Off-campus applications", "Applications students made to off-campus jobs", Unit.COUNT,
                "from off_campus_applications oc join college_students s on s.id = oc.student_id and s.deleted_at is null"
                        + " left join college_branches b on b.id = s.branch_id left join off_campus_jobs j on j.id = oc.job_id"
                        + " where oc.college_id = ? and oc.applied_at is not null", 1,
                "count(*)", dims(STATUS, "oc.status", MONTH, "date_format(oc.applied_at, '%Y-%m')", BRANCH, "b.code", BATCH, "cast(s.batch_year as char)",
                        COMPANY, "j.company_name", JOB, "concat(j.role_title, ' \u00b7 ', j.company_name)", TYPE, "j.job_type", MODE, "j.work_mode"),
                "oc.applied_at", "s.batch_year", "b.code", Map.of()));

        String reach = """
                from college_announcement_recipients ar
                join college_announcements an on an.id = ar.announcement_id
                join college_students s on s.id = ar.student_id and s.deleted_at is null
                left join college_branches b on b.id = s.branch_id
                where ar.college_id = ?""";
        add(new Def("announcements", "Announcements sent", "Announcements the placement cell sent to students", Unit.COUNT,
                "from college_announcements an where an.college_id = ?", 1, "count(*)", dims(MONTH, "date_format(an.created_at, '%Y-%m')"),
                "an.created_at", null, null, Map.of()));
        add(new Def("announcement_read_rate", "Announcement read rate", "Share of students who opened announcements sent to them, in %",
                Unit.PERCENT, reach, 1, "round(100 * sum(ar.read_at is not null) / nullif(count(*), 0), 1)",
                dims(ANNOUNCEMENT, "an.title", MONTH, "date_format(an.created_at, '%Y-%m')", BRANCH, "b.code", BATCH, "cast(s.batch_year as char)"),
                "an.created_at", "s.batch_year", "b.code", Map.of()));

        // Code ground. A problem's topic comes from the problem bank in the database (code_ground_problems.topic_key, titles from
        // code_ground_topics), its difficulty from the problem's spec (JSON); a problem that is no longer there shows as "Unknown".
        String problemJoin = """
                left join code_ground_problems gp on gp.problem_key = %1$s
                left join code_ground_topics gt on gt.topic_key = gp.topic_key""";
        String difficulty = "case upper(json_unquote(json_extract(gp.spec, '$.difficulty'))) when 'EASY' then 'Easy' when 'MEDIUM' then 'Medium'"
                + " when 'HARD' then 'Hard' end";
        String difficultyOrder = "min(case upper(json_unquote(json_extract(gp.spec, '$.difficulty'))) when 'EASY' then 1 when 'MEDIUM' then 2 when 'HARD' then 3 else 4 end)";
        String coder = """
                from code_ground_submissions cs
                join college_students s on s.user_id = cs.user_id and s.college_id = ? and s.deleted_at is null
                left join college_branches b on b.id = s.branch_id
                """ + problemJoin.formatted("cs.problem_key") + """

                where 1 = 1""";
        String studentLabel = "concat(trim(concat(coalesce(s.first_name, ''), ' ', coalesce(s.last_name, ''))), ' (', "
                + "coalesce(s.roll_number, '-'), ') · ', coalesce(b.code, '-'), ' · ', coalesce(cast(s.batch_year as char), '-'))";
        Map<Dimension, String> coderDims = dims(MONTH, "date_format(date_add(cs.created_at, interval 330 minute), '%Y-%m')", LANGUAGE, "cs.language",
                TOPIC, "gt.title", DIFFICULTY, difficulty, BRANCH, "b.code", BATCH, "cast(s.batch_year as char)", GENDER, GENDER_SQL);
        Map<Dimension, String> coderSort = Map.of(DIFFICULTY, difficultyOrder);
        add(new Def("code_submissions", "Code ground submissions", "Solutions students submitted on Code ground (the coding practice area)", Unit.COUNT,
                coder, 1, "count(*)", with(coderDims, STATUS, "cs.verdict"), "cs.created_at", "s.batch_year", "b.code", coderSort));
        add(new Def("code_accept_rate", "Code ground accepted rate", "Submissions on Code ground that passed every test, as a % of all submissions"
                + " (by TOPIC: which coding topics students find hard)", Unit.PERCENT, coder, 1,
                "round(100 * sum(cs.verdict = 'ACCEPTED') / nullif(count(*), 0), 1)", coderDims, "cs.created_at", "s.batch_year", "b.code", coderSort));
        add(new Def("code_active_coders", "Students practising code", "Different students who submitted at least one solution on Code ground", Unit.COUNT,
                coder, 1, "count(distinct cs.user_id)", without(without(coderDims, TOPIC), DIFFICULTY), "cs.created_at", "s.batch_year", "b.code", Map.of()));
        add(new Def("code_problems_solved", "Code problems solved", "Problems solved on Code ground (each student counts a problem once); by STUDENT:"
                + " the students who solved the most (top coders), by DIFFICULTY: easy / medium / hard, by TOPIC: per coding topic", Unit.COUNT,
                """
                from code_ground_progress cp
                join college_students s on s.user_id = cp.user_id and s.college_id = ? and s.deleted_at is null
                left join college_branches b on b.id = s.branch_id
                """ + problemJoin.formatted("cp.item_key") + """

                where cp.item_type = 'PROBLEM' and cp.done_at is not null""", 1, "count(*)",
                dims(MONTH, "date_format(date_add(cp.done_at, interval 330 minute), '%Y-%m')", TOPIC, "gt.title", DIFFICULTY, difficulty,
                        BRANCH, "b.code", BATCH, "cast(s.batch_year as char)", GENDER, GENDER_SQL, STUDENT, studentLabel),
                "cp.done_at", "s.batch_year", "b.code", coderSort));
        add(new Def("code_guides_read", "Code ground guides read", "Learning guides (one per coding topic) that students read to the end on Code ground",
                Unit.COUNT, """
                from code_ground_progress cp
                join college_students s on s.user_id = cp.user_id and s.college_id = ? and s.deleted_at is null
                left join college_branches b on b.id = s.branch_id
                left join code_ground_topics gt on gt.topic_key = cp.item_key
                where cp.item_type = 'GUIDE' and cp.done_at is not null""", 1, "count(*)",
                dims(TOPIC, "gt.title", MONTH, "date_format(date_add(cp.done_at, interval 330 minute), '%Y-%m')", BRANCH, "b.code",
                        BATCH, "cast(s.batch_year as char)"),
                "cp.done_at", "s.batch_year", "b.code", Map.of()));
        add(new Def("code_guide_readers", "Students reading guides", "Students who read at least one Code ground learning guide to the end (use for \"how many students read the guides\")",
                Unit.COUNT, """
                from code_ground_progress cp
                join college_students s on s.user_id = cp.user_id and s.college_id = ? and s.deleted_at is null
                left join college_branches b on b.id = s.branch_id
                left join code_ground_topics gt on gt.topic_key = cp.item_key
                where cp.item_type = 'GUIDE' and cp.done_at is not null""", 1, "count(distinct s.id)",
                dims(TOPIC, "gt.title", MONTH, "date_format(date_add(cp.done_at, interval 330 minute), '%Y-%m')", BRANCH, "b.code",
                        BATCH, "cast(s.batch_year as char)"),
                "cp.done_at", "s.batch_year", "b.code", Map.of()));

        String proctor = """
                from prep_proctor_events e
                join prep_attempts pa on pa.id = e.attempt_id
                join college_students s on s.user_id = pa.user_id and s.college_id = ? and s.deleted_at is null
                left join college_branches b on b.id = s.branch_id
                left join prep_tests pt on pt.id = pa.test_id
                where e.kind is not null""";
        Map<Dimension, String> proctorDims = dims(TYPE, "e.kind", TEST, "pt.title", BRANCH, "b.code", BATCH, "cast(s.batch_year as char)",
                MONTH, "date_format(e.occurred_at, '%Y-%m')");
        add(new Def("proctoring_flags", "Proctoring flags", "Integrity flags raised during tests (tab switch, window blur, screen share stopped, "
                + "no face, several faces, looking away, camera blocked, voice)", Unit.COUNT, proctor, 1, "count(*)", proctorDims,
                "e.occurred_at", "s.batch_year", "b.code", Map.of()));
        add(new Def("flagged_attempts", "Flagged test attempts", "Test attempts with at least one proctoring flag", Unit.COUNT, proctor, 1,
                "count(distinct e.attempt_id)", without(proctorDims, TYPE), "e.occurred_at", "s.batch_year", "b.code", Map.of()));

        examMetrics();
        examExtras();
        moreMetrics(student, offersAll, offers, apps, attempts, sessions, studentDims, offerDims, appDims, driveDims, drives, aiDims);
    }

    /**
     * The campus examination portal (V56-V63): exam rounds and papers, who is registered, seated, present and how they scored, labs and
     * duties, notices and messages, staff, subjects, sections and class teachers, electives, and the college's programmes. Same rules as
     * the placement numbers: a number counted over students takes the batch of the year asked for, a number tied only to a date takes
     * the calendar year, a number kept for the whole college (staff, labs, programmes) cannot be limited to a year.
     * An exam paper's marks are the best submitted attempt of the student in the paper's test (as in the result sheet); the data has
     * no pass mark, so there is no pass rate.
     */
    private void examExtras() {
        String cycleLabel = "concat(cy.name, ' \u00b7 ', cy.academic_year)", subjectLabel = "concat(sj.code, ' \u00b7 ', sj.name)";
        String paperJoins = " join campus_exam_cycles cy on cy.id = p.cycle_id join campus_exam_subjects sj on sj.id = p.subject_id left join college_branches sb on sb.id = sj.branch_id";
        String month = "date_format(p.starts_at, '%Y-%m')";
        Map<Dimension, String> paperDims = dims(CYCLE, cycleLabel, SUBJECT, subjectLabel, TYPE, "cy.kind", MONTH, month, BRANCH, "sb.code");
        String papers = "from campus_exam_papers p" + paperJoins + " where p.college_id = ?";
        add(new Def("exam_proctoring_setup", "Exam proctoring setup", "Exam papers by the proctoring switched on (camera, voice, tab switch, screen share, full screen)", Unit.COUNT, papers, 1, "count(*)",
                with(paperDims, PROCTOR, "coalesce(nullif(concat_ws(', ', if(p.proctor_camera = 1, 'Camera', null), if(p.proctor_voice = 1, 'Voice', null), if(p.proctor_tab_switch = 1, 'Tab switch', null),"
                        + " if(p.proctor_screen = 1, 'Screen', null), if(p.proctor_fullscreen = 1, 'Full screen', null)), ''), 'No proctoring')"), "p.starts_at", null, "sb.code", Map.of()));
        add(new Def("exam_paper_approval_hours", "Hours to approve a paper", "Average hours from a teacher submitting the question paper to its approval", Unit.SCORE,
                papers + " and p.approved_at is not null and p.uploaded_at is not null", 1, "round(avg(timestampdiff(minute, p.uploaded_at, p.approved_at)) / 60, 1)", paperDims, "p.starts_at", null, "sb.code", Map.of()));
        String duties = "from campus_exam_duties du join campus_exam_labs l on l.id = du.lab_id join campus_exam_members m on m.id = du.member_id where du.college_id = ?";
        add(new Def("exam_duty_hours", "Invigilation hours", "Total hours of invigilation duty given to staff", Unit.SCORE, duties, 1, "round(coalesce(sum(timestampdiff(minute, du.starts_at, du.ends_at)), 0) / 60, 1)",
                dims(LAB, "l.name", ROLE, "m.role", MONTH, "date_format(du.starts_at, '%Y-%m')"), "du.starts_at", null, null, Map.of()));
        add(new Def("exam_lab_utilisation", "Lab seat utilisation", "How full the exam labs were: seats allotted as a % of the lab's capacity, per exam and lab", Unit.PERCENT,
                "from (select st.paper_id, st.lab_id, count(*) n from campus_exam_seats st join campus_exam_papers px on px.id = st.paper_id where px.college_id = ? group by st.paper_id, st.lab_id) u"
                        + " join campus_exam_papers p on p.id = u.paper_id" + paperJoins + " join campus_exam_labs l on l.id = u.lab_id where p.college_id = ? and l.capacity > 0", 2,
                "round(avg(100 * u.n / l.capacity), 1)", with(paperDims, LAB, "l.name"), "p.starts_at", null, "sb.code", Map.of()));
        add(new Def("exam_notices_with_files_rate", "Notices with attachments", "Exam notices that carry an attached file, as a % of notices", Unit.PERCENT,
                "from campus_exam_notices n where n.college_id = ?", 1, "round(100 * sum(exists(select 1 from campus_exam_notice_files nf where nf.notice_id = n.id)) / nullif(count(*), 0), 1)",
                dims(TYPE, "n.scope", MONTH, "date_format(n.created_at, '%Y-%m')"), "n.created_at", null, null, Map.of()));
        add(new Def("exam_message_read_hours", "Hours to read a staff message", "Average hours from a staff message being sent to the recipient opening it (opened ones)", Unit.SCORE,
                "from campus_exam_message_recipients mr join campus_exam_messages mg on mg.id = mr.message_id where mg.college_id = ? and mr.read_at is not null", 1,
                "round(avg(timestampdiff(minute, mg.created_at, mr.read_at)) / 60, 1)", dims(TYPE, "mg.kind", MONTH, "date_format(mg.created_at, '%Y-%m')"), "mg.created_at", null, null, Map.of()));
    }

    private void examMetrics() {
        String cycleLabel = "concat(cy.name, ' \u00b7 ', cy.academic_year)", subjectLabel = "concat(sj.code, ' \u00b7 ', sj.name)";
        String paperJoins = " join campus_exam_cycles cy on cy.id = p.cycle_id join campus_exam_subjects sj on sj.id = p.subject_id"
                + " left join college_branches sb on sb.id = sj.branch_id";
        String studentJoins = " join college_students s on s.id = %s and s.deleted_at is null left join college_branches b on b.id = s.branch_id";
        String month = "date_format(p.starts_at, '%Y-%m')";

        // ---- rounds and papers (whole college; dated by the paper's start). A paper's department is its subject's (a common subject has none).
        Map<Dimension, String> paperDims = dims(CYCLE, cycleLabel, SUBJECT, subjectLabel, TYPE, "cy.kind", MONTH, month, BRANCH, "sb.code");
        String papers = "from campus_exam_papers p" + paperJoins + " where p.college_id = ?";
        add(new Def("exam_cycles", "Exam cycles", "Exam cycles / rounds (sessionals, mid and end semester...) created in the examination portal", Unit.COUNT,
                "from campus_exam_cycles cy where cy.college_id = ?", 1, "count(*)",
                dims(STATUS, "cy.status", TYPE, "cy.kind", MONTH, "date_format(cy.created_at, '%Y-%m')"), "cy.created_at", null, null, Map.of()));
        add(new Def("exam_papers", "Exam papers", "Exams (one per subject in an exam round); by STATUS: awaiting the paper, submitted by the teacher, approved",
                Unit.COUNT, papers, 1, "count(*)", with(paperDims, STATUS, "p.status"), "p.starts_at", null, "sb.code", Map.of()));
        add(new Def("exam_paper_approval_rate", "Paper approval rate", "Exam papers approved by the head or coordinator, as a % of all exam papers",
                Unit.PERCENT, papers, 1, "round(100 * sum(p.status = 'APPROVED') / nullif(count(*), 0), 1)", paperDims, "p.starts_at", null, "sb.code", Map.of()));
        add(new Def("exam_marks_locked_rate", "Marks locked rate", "Exams already held (ended) whose marks the head or coordinator locked, as a % of exams held",
                Unit.PERCENT, papers + " and p.ends_at < current_timestamp", 1, "round(100 * sum(p.marks_locked_at is not null) / nullif(count(*), 0), 1)",
                paperDims, "p.starts_at", null, "sb.code", Map.of()));
        add(new Def("exam_seats_told_rate", "Seat lists sent rate", "Exams with seats allotted whose seat list was sent to the students, as a % of such exams",
                Unit.PERCENT, papers + " and exists(select 1 from campus_exam_seats xs where xs.paper_id = p.id)", 1,
                "round(100 * sum(p.seats_sent_at is not null) / nullif(count(*), 0), 1)", paperDims, "p.starts_at", null, "sb.code", Map.of()));
        add(new Def("exam_reminders_sent", "Exam reminders sent", "Reminders sent to students before exams (a day before and shortly before, each once per exam)",
                Unit.COUNT, papers, 1, "coalesce(sum((p.reminded_day_at is not null) + (p.reminded_soon_at is not null)), 0)", paperDims, "p.starts_at", null, "sb.code", Map.of()));

        // ---- students and exams (a row per student and paper): the batch of the student, the date of the paper
        Map<Dimension, String> studentExamDims = dims(CYCLE, cycleLabel, SUBJECT, subjectLabel, TYPE, "cy.kind", MONTH, month, BRANCH, "b.code", GENDER, GENDER_SQL);
        String registered = "from campus_exam_paper_students ps join campus_exam_papers p on p.id = ps.paper_id" + paperJoins + String.format(studentJoins, "ps.student_id")
                + " where p.college_id = ?";
        add(new Def("exam_registrations", "Exam registrations", "Students published to an exam (one per student and paper)", Unit.COUNT, registered, 1,
                "count(*)", studentExamDims, "p.starts_at", "s.batch_year", "b.code", Map.of()));
        add(new Def("exam_students_examined", "Students with exams", "Different students who have at least one exam published to them", Unit.COUNT, registered, 1,
                "count(distinct s.id)", studentExamDims, "p.starts_at", "s.batch_year", "b.code", Map.of()));
        add(new Def("exam_appearance_rate", "Exam appearance rate",
                "Students who submitted the exam, as a % of the students it was published to; only exams already held (ended) that have their question paper (a test)", Unit.PERCENT,
                "from campus_exam_paper_students ps join campus_exam_papers p on p.id = ps.paper_id" + paperJoins + String.format(studentJoins, "ps.student_id")
                        + " left join (select distinct pa.test_id, pa.user_id from prep_attempts pa join campus_exam_papers px on px.test_id = pa.test_id and px.college_id = ?"
                        + " where pa.submitted_at is not null) w on w.test_id = p.test_id and w.user_id = s.user_id"
                        + " where p.college_id = ? and p.test_id is not null and p.ends_at < current_timestamp", 2,
                "round(100 * sum(w.user_id is not null) / nullif(count(*), 0), 1)", studentExamDims, "p.starts_at", "s.batch_year", "b.code", Map.of()));
        String written = "from (select pa.test_id, pa.user_id, max(100 * pa.score / pa.max_score) as pct from prep_attempts pa"
                + " join campus_exam_papers px on px.test_id = pa.test_id and px.college_id = ?"
                + " where pa.submitted_at is not null and pa.score is not null and pa.max_score > 0 group by pa.test_id, pa.user_id) r"
                + " join campus_exam_papers p on p.test_id = r.test_id" + paperJoins + " join college_students s on s.user_id = r.user_id and s.college_id = p.college_id and s.deleted_at is null left join college_branches b on b.id = s.branch_id"
                + " where p.college_id = ?";
        add(new Def("exam_papers_written", "Exam papers written", "Exam papers students submitted (one per student and paper, best attempt)", Unit.COUNT, written, 2,
                "count(*)", with(studentExamDims, SCORE_BAND, "case when r.pct < 40 then 'Below 40%' when r.pct < 60 then '40-60%' when r.pct < 80 then '60-80%' else '80% and above' end"),
                "p.starts_at", "s.batch_year", "b.code", Map.of(SCORE_BAND, "min(r.pct)")));
        add(new Def("exam_avg_score", "Average exam score", "Average score of submitted exam papers, in % (each student's best attempt per paper)", Unit.PERCENT, written, 2,
                "round(avg(r.pct), 1)", studentExamDims, "p.starts_at", "s.batch_year", "b.code", Map.of()));

        // ---- roll call
        String rolls = "from campus_exam_rollcall rc join campus_exam_papers p on p.id = rc.paper_id" + paperJoins + String.format(studentJoins, "rc.student_id")
                + " where p.college_id = ?";
        add(new Def("exam_rollcall", "Roll call marks", "Students the invigilators marked present or absent at roll call (one per student and exam)", Unit.COUNT,
                rolls, 1, "count(*)", with(studentExamDims, STATUS, "rc.status"), "p.starts_at", "s.batch_year", "b.code", Map.of()));
        add(new Def("exam_attendance_rate", "Exam attendance rate", "Students marked present at roll call, as a % of students marked", Unit.PERCENT, rolls, 1,
                "round(100 * sum(rc.status = 'PRESENT') / nullif(count(*), 0), 1)", studentExamDims, "p.starts_at", "s.batch_year", "b.code", Map.of()));

        // ---- labs, seats and duties
        String seats = "from campus_exam_seats st join campus_exam_papers p on p.id = st.paper_id" + paperJoins + " join campus_exam_labs l on l.id = st.lab_id"
                + String.format(studentJoins, "st.student_id") + " where p.college_id = ?";
        add(new Def("exam_seats_allotted", "Exam seats allotted", "Seats allotted to students in the labs (one per student and exam)", Unit.COUNT, seats, 1,
                "count(*)", with(studentExamDims, LAB, "l.name"), "p.starts_at", "s.batch_year", "b.code", Map.of()));
        add(new Def("exam_labs", "Exam labs", "Labs (rooms) set up for online exams", Unit.COUNT, "from campus_exam_labs l where l.college_id = ?", 1, "count(*)",
                dims(), null, null, null, Map.of()));
        add(new Def("exam_lab_capacity", "Exam lab seats", "Seats the exam labs can hold (their capacity)", Unit.COUNT, "from campus_exam_labs l where l.college_id = ?", 1,
                "coalesce(sum(l.capacity), 0)", dims(LAB, "l.name"), null, null, null, Map.of()));
        String duties = "from campus_exam_duties du join campus_exam_labs l on l.id = du.lab_id join campus_exam_members m on m.id = du.member_id where du.college_id = ?";
        Map<Dimension, String> dutyDims = dims(LAB, "l.name", ROLE, "m.role", MONTH, "date_format(du.starts_at, '%Y-%m')");
        add(new Def("exam_duties", "Invigilation duties", "Duty shifts given to staff in the exam labs", Unit.COUNT, duties, 1, "count(*)", dutyDims, "du.starts_at", null, null, Map.of()));
        add(new Def("exam_invigilators", "Staff on duty", "Different staff members given at least one invigilation duty", Unit.COUNT, duties, 1, "count(distinct du.member_id)",
                dutyDims, "du.starts_at", null, null, Map.of()));

        // ---- notices and messages
        add(new Def("exam_notices", "Exam notices", "Notices the examination department sent to students; TYPE = who it went to (all, an exam round, a paper, rules)", Unit.COUNT,
                "from campus_exam_notices n where n.college_id = ?", 1, "count(*)", dims(TYPE, "n.scope", MONTH, "date_format(n.created_at, '%Y-%m')"),
                "n.created_at", null, null, Map.of()));
        add(new Def("exam_notice_read_rate", "Exam notice read rate", "Share of students who opened exam notices sent to them, in %", Unit.PERCENT,
                "from campus_exam_notice_recipients nr join campus_exam_notices n on n.id = nr.notice_id" + String.format(studentJoins, "nr.student_id") + " where n.college_id = ?", 1,
                "round(100 * sum(nr.read_at is not null) / nullif(count(*), 0), 1)",
                dims(NOTICE, "n.title", TYPE, "n.scope", MONTH, "date_format(n.created_at, '%Y-%m')", BRANCH, "b.code"), "n.created_at", "s.batch_year", "b.code", Map.of()));
        add(new Def("exam_messages", "Staff messages", "Messages between examination staff; TYPE = message, help request, check request or alert", Unit.COUNT,
                "from campus_exam_messages mg where mg.college_id = ?", 1, "count(*)", dims(TYPE, "mg.kind", MONTH, "date_format(mg.created_at, '%Y-%m')"),
                "mg.created_at", null, null, Map.of()));
        add(new Def("exam_message_read_rate", "Staff message read rate", "Share of staff messages that the recipients opened, in %", Unit.PERCENT,
                "from campus_exam_message_recipients mr join campus_exam_messages mg on mg.id = mr.message_id where mg.college_id = ?", 1,
                "round(100 * sum(mr.read_at is not null) / nullif(count(*), 0), 1)", dims(TYPE, "mg.kind", MONTH, "date_format(mg.created_at, '%Y-%m')"),
                "mg.created_at", null, null, Map.of()));

        // ---- staff, subjects, sections and class teachers (kept for the whole college)
        add(new Def("exam_staff", "Examination staff", "Active examination staff accounts; by ROLE: head, coordinator, dean, HOD, teacher", Unit.COUNT,
                "from campus_exam_members m where m.college_id = ? and m.status = 'ACTIVE'", 1, "count(*)", dims(ROLE, "m.role"), null, null, null, Map.of()));
        add(new Def("exam_subjects", "Exam subjects", "Active subjects (courses) set up; TYPE = core or elective; BRANCH 'Common' = shared by all departments", Unit.COUNT,
                "from campus_exam_subjects sj left join college_branches sb on sb.id = sj.branch_id where sj.college_id = ? and sj.active = 1", 1, "count(*)",
                dims(BRANCH, "coalesce(sb.code, 'Common')", SEMESTER, "concat('Semester ', sj.semester)", TYPE, "case when sj.elective = 1 then 'Elective' else 'Core' end"),
                null, null, "sb.code", Map.of(SEMESTER, "min(coalesce(sj.semester, 99))")));
        String sections = "from campus_exam_sections sec join college_branches b on b.id = sec.branch_id left join campus_exam_class_teachers ct on ct.section_id = sec.id where sec.college_id = ?";
        Map<Dimension, String> sectionDims = dims(BRANCH, "b.code");
        add(new Def("exam_sections", "Class sections", "Sections (divisions) of a department and batch", Unit.COUNT, sections, 1, "count(*)", sectionDims, null, "sec.batch_year", "b.code", Map.of()));
        add(new Def("exam_class_teacher_coverage", "Class teacher coverage", "Sections that have a class teacher, as a % of all sections", Unit.PERCENT, sections, 1,
                "round(100 * sum(ct.section_id is not null) / nullif(count(*), 0), 1)", sectionDims, null, "sec.batch_year", "b.code", Map.of()));
        add(new Def("exam_students_in_sections", "Students in sections", "Students the examination office put in a section; by SECTION and SEMESTER", Unit.COUNT,
                "from campus_exam_student_profile sp join college_students s on s.id = sp.student_id and s.deleted_at is null left join college_branches b on b.id = s.branch_id"
                        + " left join campus_exam_sections sec on sec.id = sp.section_id where sp.college_id = ? and sp.section_id is not null", 1, "count(*)",
                dims(BRANCH, "b.code", SECTION, "concat(coalesce(b.code, '?'), ' \u00b7 ', sec.batch_year, ' \u00b7 ', sec.name)", SEMESTER, "concat('Semester ', sp.semester)",
                        GENDER, GENDER_SQL), null, "s.batch_year", "b.code", Map.of(SEMESTER, "min(coalesce(sp.semester, 99))")));

        // ---- electives
        Map<Dimension, String> electiveDims = dims(SUBJECT, subjectLabel, BRANCH, "b.code", GENDER, GENDER_SQL);
        add(new Def("exam_elective_registrations", "Elective registrations", "Students registered for an elective subject (one per student and subject)", Unit.COUNT,
                "from campus_exam_subject_students es join campus_exam_subjects sj on sj.id = es.subject_id" + String.format(studentJoins, "es.student_id") + " where es.college_id = ?", 1,
                "count(*)", electiveDims, "es.created_at", "s.batch_year", "b.code", Map.of()));
        add(new Def("exam_registration_changes", "Elective list changes", "Students added to or removed from elective lists (the registration log); TYPE = added or removed", Unit.COUNT,
                "from campus_exam_registration_log rl left join campus_exam_subjects sj on sj.id = rl.subject_id where rl.college_id = ?", 1, "count(*)",
                dims(TYPE, "rl.action", SUBJECT, subjectLabel, MONTH, "date_format(rl.created_at, '%Y-%m')"), "rl.created_at", null, null, Map.of()));

        // ---- programmes (degrees) and their length
        add(new Def("programmes", "Programmes", "Programmes (degrees) the college listed with their course length", Unit.COUNT, "from college_programmes pr where pr.college_id = ?", 1,
                "count(*)", dims(), null, null, null, Map.of()));
        add(new Def("programme_course_years", "Course length", "Course length in years of each listed programme (one number: the longest course)", Unit.COUNT,
                "from college_programmes pr where pr.college_id = ?", 1, "coalesce(max(pr.course_years), 0)", dims(PROGRAMME, "pr.name"), null, null, null,
                Map.of(PROGRAMME, "min(pr.course_years)")));
        add(new Def("students_by_programme", "Students by programme", "Students on the roll by their degree, matched to the college's programme list ('Not in the list' when the degree is not listed)",
                Unit.COUNT, "from " + "college_students s left join college_branches b on b.id = s.branch_id"
                + " left join college_programmes pr on pr.college_id = s.college_id and pr.name_key = lower(regexp_replace(coalesce(s.degree, ''), '[^A-Za-z0-9]', ''))"
                + " where s.college_id = ? and s.deleted_at is null", 1, "count(*)",
                dims(PROGRAMME, "coalesce(pr.name, 'Not in the list')", BRANCH, "b.code", GENDER, GENDER_SQL), null, "s.batch_year", "b.code", Map.of()));
    }

    // ------------------------------------------------------------------ catalog

    public List<MetricInfo> infos() {
        return defs.values().stream().map(d -> new MetricInfo(d.key(), d.label(), d.description(), d.unit(), dimensions(d), drillable(d))).toList();
    }

    List<Def> all() {
        return new ArrayList<>(defs.values());
    }

    public Optional<Def> find(String key) {
        return Optional.ofNullable(key == null ? null : defs.get(key.trim().toLowerCase()));
    }

    /** Dimensions a metric supports; NONE (a single number) first when allowed. */
    public List<Dimension> dimensions(Def d) {
        List<Dimension> out = new ArrayList<>();
        if (d.from() != null && d.unit() != Unit.CGPA) out.add(NONE); // a list (CGPA per student) has no meaningful single number
        out.addAll(d.dims().keySet());
        boolean list = d.unit() == Unit.CGPA || isFunnel(d);
        if (d.batchCol() != null && !list && !d.dims().containsKey(BATCH)) out.add(BATCH); // any student-based number can be split by batch
        else if (d.dateCol() != null && !d.dims().containsKey(BATCH) && d.batchCol() == null) out.add(YEAR);
        if (false) out.add(YEAR); // calendar years side by side, for metrics tied to a date only
        return out;
    }

    /** Whether the metric's rows are students (or rows of one student each), so student filters (gender, CGPA) can apply. */
    private static boolean studentRows(Def d) {
        return d.from() != null && d.from().contains("college_students s");
    }

    /** Whether the metric's rows are offers (so a package cut-off and the offer's drive type can apply). */
    private static boolean offerRows(Def d) {
        return d.from() != null && d.from().contains("from college_offers o");
    }

    /** The column a value filter on this split compares, or null when the metric cannot be filtered by it. */
    private String valueSql(Def d, Dimension dim) {
        if (!FILTERABLE.contains(dim)) return null;
        if (dim == TYPE) { // only the type of a drive (or of the drive an offer came from): interview or document types are other things
            if (offerRows(d)) return OFFER_TYPE_SQL;
            String col = d.dims().get(TYPE);
            return col != null && col.endsWith("drive_type") ? col : null;
        }
        if (dim == CTC_BAND) return offerRows(d) ? CTC_BAND_SQL : null;
        if (dim == BRANCH) return d.branchCol(); // several branches compared ("CSE vs MECH"); null for numbers kept for the whole college
        if (d.dims().containsKey(dim)) return d.dims().get(dim);
        if (STUDENT_SPLITS.containsKey(dim) && studentRows(d)) return STUDENT_SPLITS.get(dim);
        return null;
    }

    /** Whether the metric can apply the filter. A widget is never run with a filter it cannot apply (its number would be a total). */
    public boolean filterable(Def d, Filter f) {
        if (f == null || !FILTERABLE.contains(f.dimension())) return false;
        if (isFunnel(d)) return STUDENT_SPLITS.containsKey(f.dimension()) || f.dimension() == BRANCH; // the funnel counts students
        if (f.isRange()) {
            if (!Filter.RANGES.contains(f.dimension())) return false;
            return f.dimension() == CTC_BAND ? offerRows(d) : studentRows(d);
        }
        return valueSql(d, f.dimension()) != null;
    }

    /** The filters a metric can apply, for the model's catalog. */
    public List<Dimension> filterDimensions(Def d) {
        return FILTERABLE.stream().filter(x -> filterable(d, Filter.RANGES.contains(x) ? Filter.range(x, 0.0, null) : Filter.of(x, "x"))).toList();
    }

    public boolean isFunnel(Def d) {
        return "placement_funnel".equals(d.key());
    }

    // ------------------------------------------------------------------ query building

    /** SQL for one widget. The spec must already be validated against this catalog. */
    /** The WHERE additions and bind values of a widget's filters (batch, years, branch, dates), shared by the numbers and the drill-down. */
    private record Filters(StringBuilder where, List<Object> args) {}

    private Filters filters(Def d, WidgetSpec w, UUID collegeId) {
        Dimension dim = w.dimension() == null ? NONE : w.dimension();
        List<Object> args = new ArrayList<>(Collections.nCopies(d.collegeParams(), collegeId.toString()));
        StringBuilder where = new StringBuilder();
        List<Integer> years = w.batches() == null || w.batches().isEmpty() ? null : w.batches();
        if (d.batchCol() != null && dim == BATCH && years != null) {
            where.append(" and ").append(d.batchCol()).append(" in (").append(String.join(",", Collections.nCopies(years.size(), "?"))).append(")");
            args.addAll(years);
        } else if (w.batchYear() != null && d.batchCol() != null) { where.append(" and ").append(d.batchCol()).append(" = ?"); args.add(w.batchYear()); }
        if (d.dateCol() != null && dim == YEAR && years != null) {
            where.append(" and year(").append(d.dateCol()).append(") in (").append(String.join(",", Collections.nCopies(years.size(), "?"))).append(")");
            args.addAll(years);
        }
        if (w.branchCode() != null) {
            if (d.branchCol() == null) throw new IllegalStateException(d.key() + " cannot be counted per branch"); // never a silent total
            where.append(" and ").append(d.branchCol()).append(" = ?");
            args.add(w.branchCode());
        }
        LocalDate from = w.from(), to = w.to();
        if (dim == MONTH) { LocalDate[] win = monthWindow(w); from = win[0]; to = win[1]; }
        if (d.dateCol() != null && from != null) { where.append(" and ").append(d.dateCol()).append(" >= ?"); args.add(from); }
        if (d.dateCol() != null && to != null) { where.append(" and ").append(d.dateCol()).append(" < ?"); args.add(to.plusDays(1)); }
        for (Filter f : w.filters()) {
            if (!filterable(d, f)) throw new IllegalStateException("Filter " + f.dimension() + " does not apply to " + d.key()); // never a silent total
            if (f.isRange()) {
                String col = RANGE_COL.get(f.dimension());
                if (f.min() != null) { where.append(" and ").append(col).append(" >= ?"); args.add(f.min()); }
                if (f.max() != null) { where.append(" and ").append(col).append(" <= ?"); args.add(f.max()); }
            } else if (!f.values().isEmpty()) {
                where.append(" and coalesce(").append(valueSql(d, f.dimension())).append(", 'Unknown') in (")
                        .append(String.join(",", Collections.nCopies(f.values().size(), "?"))).append(")");
                args.addAll(f.values());
            }
        }
        return new Filters(where, args);
    }

    private String labelSql(Def d, Dimension dim) {
        String sql = dim == YEAR ? "cast(year(" + d.dateCol() + ") as char)"
                : dim == BATCH && !d.dims().containsKey(BATCH) ? "cast(" + d.batchCol() + " as char)" : d.dims().get(dim);
        return "coalesce(" + sql + ", 'Unknown')";
    }

    /** How many groups a split has in all (to say "top 10 of 34" when a ranking shows only the top ones). */
    public Query groupCount(Def d, WidgetSpec w, UUID collegeId) {
        Dimension dim = w.dimension() == null ? NONE : w.dimension();
        Filters f = filters(d, w, collegeId);
        return new Query("select count(distinct " + labelSql(d, dim) + ") " + d.from() + f.where(), f.args(), true);
    }

    /** The median is not a SQL aggregate here: its rows (label, value) come back and the engine takes the middle. */
    public boolean isMedian(Def d) {
        return "median_ctc".equals(d.key());
    }

    public Query build(Def d, WidgetSpec w, UUID collegeId) {
        Dimension dim = w.dimension() == null ? NONE : w.dimension();
        Filters f = filters(d, w, collegeId);
        StringBuilder where = f.where();
        List<Object> args = f.args();
        if (dim == NONE) return new Query("select " + d.value() + " " + d.from() + where, args, true);

        String label = labelSql(d, dim);
        if (dim == MONTH || dim == YEAR) where.append(" and ").append(d.dateCol()).append(" is not null");
        if (isMedian(d)) { // every offer's value with its label; no limit (the engine groups and ranks)
            return new Query("select " + label + " as label, " + d.value() + " as v " + d.from() + where, args, false);
        }
        String order = dim == CGPA_BAND ? "min(coalesce(s.cgpa, -1)) asc" : dim == TENTH_BAND ? "min(coalesce(s.tenth_percent, -1)) asc"
                : dim == TWELFTH_BAND ? "min(coalesce(s.twelfth_percent, -1)) asc" : dim == MONTH || dim == BATCH || dim == YEAR ? "1 asc" : d.sortBy().containsKey(dim) ? d.sortBy().get(dim) + " asc" : "v desc, 1 asc";
        args.add(groupLimit(dim, w.limit()));
        return new Query("select " + label + " as label, " + d.value() + " as v " + d.from() + where + " group by 1 order by " + order + " limit ?",
                args, false);
    }

    /** Whether the students behind a number can be listed: it is counted over students (not drives, companies, interviews...). */
    public boolean drillable(Def d) {
        return d.from() != null && d.batchCol() != null && d.from().contains("college_students") && !isFunnel(d);
    }

    /**
     * The students behind one bar (or a whole KPI when the label is null): the same FROM and filters as the number, one row per
     * student. One more row than {@code max} is asked for, so the caller can tell the list was cut.
     */
    public Query drill(Def d, WidgetSpec w, String label, UUID collegeId, int max) {
        Dimension dim = w.dimension() == null ? NONE : w.dimension();
        Filters f = filters(d, w, collegeId);
        StringBuilder where = f.where();
        List<Object> args = f.args();
        if (dim != NONE && label != null) {
            where.append(" and ").append(labelSql(d, dim)).append(" = ?");
            args.add(label);
        }
        if (dim == MONTH || dim == YEAR) where.append(" and ").append(d.dateCol()).append(" is not null");
        args.add(max + 1);
        return new Query("select distinct s.id as sid, trim(concat(coalesce(s.first_name, ''), ' ', coalesce(s.last_name, ''))) as name, s.roll_number as roll,"
                + " b.code as branch, s.batch_year as batch, s.cgpa as cgpa, s.status as status,"
                + " exists(select 1 from college_offers po where po.student_id = s.id and po.status in " + PLACED_OFFER + ") as placed "
                + d.from() + where + " order by name asc limit ?", args, false);
    }

    /**
     * The months a trend covers, as [first day, last day or null for open]. Dates asked for win; else a batch's own two years
     * (the year before it graduates and its graduation year, up to today) so a past batch's trend is not an empty last-12-months
     * chart; else the last 12 months.
     */
    public static LocalDate[] monthWindow(WidgetSpec w) {
        LocalDate today = LocalDate.now();
        LocalDate from = w.from(), to = w.to();
        if (from == null && w.batchYear() != null) {
            from = LocalDate.of(w.batchYear() - 1, 1, 1);
            if (to == null) to = LocalDate.of(w.batchYear(), 12, 31);
        }
        if (from == null) from = today.withDayOfMonth(1).minusMonths(11);
        if (to != null && to.isAfter(today.plusMonths(1))) to = today.withDayOfMonth(today.lengthOfMonth()); // no empty months in the future
        if (to != null && to.isBefore(from)) to = from;
        return new LocalDate[]{from, to};
    }

    /** The placement funnel: one query per stage over the same student filter. */
    public List<Map.Entry<String, Query>> funnel(WidgetSpec w, UUID collegeId) {
        StringBuilder f = new StringBuilder(" and s.college_id = ? and s.deleted_at is null and s.status not in ('DEBARRED','OPTED_OUT')");
        List<Object> filter = new ArrayList<>(List.of(collegeId.toString()));
        if (w.batchYear() != null) { f.append(" and s.batch_year = ?"); filter.add(w.batchYear()); }
        if (w.branchCode() != null) { f.append(" and b.code = ?"); filter.add(w.branchCode()); }
        for (Filter x : w.filters()) { // student filters (gender, CGPA, backlogs, 10th / 12th): the funnel counts students
            if (x.isRange() && RANGE_COL.containsKey(x.dimension()) && x.dimension() != CTC_BAND) {
                String col = RANGE_COL.get(x.dimension());
                if (x.min() != null) { f.append(" and ").append(col).append(" >= ?"); filter.add(x.min()); }
                if (x.max() != null) { f.append(" and ").append(col).append(" <= ?"); filter.add(x.max()); }
            } else if (x.dimension() == BRANCH && !x.values().isEmpty()) {
                f.append(" and b.code in (").append(String.join(",", Collections.nCopies(x.values().size(), "?"))).append(")");
                filter.addAll(x.values());
            } else if (!x.isRange() && STUDENT_SPLITS.containsKey(x.dimension())) {
                f.append(" and coalesce(").append(STUDENT_SPLITS.get(x.dimension())).append(", 'Unknown') in (")
                        .append(String.join(",", Collections.nCopies(x.values().size(), "?"))).append(")");
                filter.addAll(x.values());
            } else {
                throw new IllegalStateException("Filter " + x.dimension() + " does not apply to the placement funnel");
            }
        }
        String base = " from college_students s left join college_branches b on b.id = s.branch_id";
        String apps = " join college_applications a on a.student_id = s.id";
        String c = collegeId.toString();
        List<Map.Entry<String, Query>> out = new ArrayList<>();
        out.add(Map.entry("Eligible", new Query("select count(*)" + base + " where 1 = 1" + f, new ArrayList<>(filter), true)));
        out.add(Map.entry("Applied", new Query("select count(distinct s.id)" + base + apps + " where a.status <> 'WITHDRAWN'" + f, new ArrayList<>(filter), true)));
        out.add(Map.entry("Shortlisted", new Query("select count(distinct s.id)" + base + apps
                + " where a.status in ('SHORTLISTED','IN_PROCESS','SELECTED')" + f, new ArrayList<>(filter), true)));
        out.add(Map.entry("Selected", new Query("select count(distinct s.id)" + base + apps + " where a.status = 'SELECTED'" + f, new ArrayList<>(filter), true)));
        List<Object> placed = new ArrayList<>(List.of(c));
        placed.addAll(filter);
        out.add(Map.entry("Placed", new Query("select count(distinct s.id)" + base
                + " join college_offers o on o.student_id = s.id and o.college_id = ? and o.status in " + PLACED_OFFER + " where 1 = 1" + f, placed, true)));
        return out;
    }

    // ------------------------------------------------------------------ helpers

    private void add(Def d) {
        defs.put(d.key(), d);
    }

    static int clamp(Integer v, int min, int max, int fallback) {
        return v == null ? fallback : Math.max(min, Math.min(max, v));
    }

    /** The wider set of CXO numbers: outcomes, eligibility, interviews, companies, tests, AI practice, NOC, team and audit. */
    private void moreMetrics(String student, String offersAll, String offers, String apps, String attempts, String sessions,
                             Map<Dimension, String> studentDims, Map<Dimension, String> offerDims, Map<Dimension, String> appDims,
                             Map<Dimension, String> driveDims, String drives, Map<Dimension, String> aiDims) {
        Map<Dimension, String> offerNoStatus = without(offerDims, STATUS);
        String placedSet = "(select distinct student_id from college_offers where college_id = ? and status in " + PLACED_OFFER + ")";
        String bt = "s.batch_year", br = "b.code";

        // ---- offers after they are made
        add(new Def("offer_joining_rate", "Offer joining rate", "Joined as a % of accepted or joined offers (students who took an offer and then actually joined)",
                Unit.PERCENT, offersAll + " and o.status in ('ACCEPTED','JOINED')", 1,
                "round(100 * sum(o.status = 'JOINED') / nullif(count(*), 0), 1)", offerNoStatus, "o.offer_date", bt, br, Map.of()));
        add(new Def("offer_joining_days", "Days from offer to joining", "Average days between the offer date and the joining date (offers that have both)",
                Unit.SCORE, offers + " and o.joining_date is not null and o.offer_date is not null", 1,
                "round(avg(datediff(o.joining_date, o.offer_date)), 1)", offerNoStatus, "o.offer_date", bt, br, Map.of()));
        add(new Def("offer_letter_rate", "Offers with a letter on file", "Share of offers whose offer letter was uploaded, in %", Unit.PERCENT, offers, 1,
                "round(100 * sum(o.offer_letter_file_id is not null) / nullif(count(*), 0), 1)", offerNoStatus, "o.offer_date", bt, br, Map.of()));
        add(new Def("linkedin_github_rate", "Students with a LinkedIn or GitHub link", "Share of students who gave a LinkedIn or GitHub profile, in %", Unit.PERCENT,
                "from " + student + " where s.college_id = ? and s.deleted_at is null", 1,
                "round(100 * sum(nullif(trim(s.linkedin_url), '') is not null or nullif(trim(s.github_url), '') is not null) / nullif(count(*), 0), 1)",
                studentDims, null, bt, br, Map.of()));
        add(new Def("avg_drive_stipend", "Average monthly stipend on offer", "Average monthly stipend (INR) advertised by drives that pay one", Unit.SCORE,
                drives + " and d.stipend_monthly is not null and d.stipend_monthly > 0", 1, "round(avg(d.stipend_monthly), 0)",
                without(driveDims, STATUS), "d.drive_date", null, null, Map.of()));
        add(new Def("drives_with_bond", "Drives with a service bond", "Drives that ask for a service bond (a bond of at least one month)", Unit.COUNT,
                drives + " and d.bond_months > 0", 1, "count(*)", driveDims, "d.drive_date", null, null, Map.of()));
        add(new Def("avg_bond_months", "Average service bond", "Average bond length in months, over drives that have a bond", Unit.SCORE,
                drives + " and d.bond_months > 0", 1, "round(avg(d.bond_months), 1)", without(driveDims, STATUS), "d.drive_date", null, null, Map.of()));

        // ---- who could apply to which drive (academic rules of the drive and the placement cell's overrides; placement policy and skills are not applied)
        String elig = """
                from college_drives d
                join college_students s on s.college_id = d.college_id and s.deleted_at is null and s.status not in ('DEBARRED','OPTED_OUT')
                left join college_branches b on b.id = s.branch_id
                left join college_companies c on c.id = d.company_id
                left join college_eligibility_overrides eo on eo.drive_id = d.id and eo.student_id = s.id
                left join college_applications a on a.drive_id = d.id and a.student_id = s.id and a.status <> 'WITHDRAWN'
                where d.college_id = ? and d.deleted_at is null and d.status in ('PUBLISHED','ONGOING','COMPLETED')
                and (eo.action = 'INCLUDE' or (eo.action is null
                  and (d.min_cgpa is null or s.cgpa >= d.min_cgpa)
                  and (d.min_tenth is null or s.tenth_percent >= d.min_tenth)
                  and (d.min_twelfth is null or s.twelfth_percent >= d.min_twelfth)
                  and (d.max_active_backlogs is null or coalesce(s.active_backlogs, 0) <= d.max_active_backlogs)
                  and (d.max_gap_years is null or coalesce(s.gap_years, 0) <= d.max_gap_years)
                  and (nullif(trim(d.branch_ids), '') is null or find_in_set(lower(s.branch_id), lower(replace(replace(d.branch_ids, ' ', ''), ';', ','))) > 0)
                  and (nullif(trim(d.batch_years), '') is null or find_in_set(cast(s.batch_year as char), replace(replace(d.batch_years, ' ', ''), ';', ',')) > 0)))""";
        Map<Dimension, String> eligDims = dims(COMPANY, "c.name", DRIVE, DRIVE_LABEL_SQL.formatted("d"), BRANCH, "b.code", BATCH, "cast(s.batch_year as char)",
                MONTH, "date_format(d.drive_date, '%Y-%m')", TYPE, "d.drive_type", GENDER, GENDER_SQL);
        add(new Def("drive_eligible_students", "Eligible seats in drives", "Student-and-drive pairs where the student is eligible (the drive's CGPA, 10th, 12th, backlog, gap, branch and batch rules, "
                + "or included by the placement cell). A student eligible for 3 drives counts 3 times; split by DRIVE to see one drive", Unit.COUNT,
                elig, 1, "count(*)", eligDims, "d.drive_date", bt, br, Map.of()));
        add(new Def("drive_apply_rate", "Drive apply rate", "Eligible student-and-drive pairs where the student applied (and did not withdraw), in %", Unit.PERCENT,
                elig, 1, "round(100 * sum(a.id is not null) / nullif(count(*), 0), 1)", eligDims, "d.drive_date", bt, br, Map.of()));
        add(new Def("drive_not_applied", "Eligible but not applied", "Eligible student-and-drive pairs where the student has not applied", Unit.COUNT,
                elig + " and a.id is null", 1, "count(*)", eligDims, "d.drive_date", bt, br, Map.of()));
        add(new Def("eligibility_overrides", "Eligibility overrides", "Students the placement cell included in or excluded from a drive by hand", Unit.COUNT,
                "from college_eligibility_overrides eo join college_drives d on d.id = eo.drive_id join college_students s on s.id = eo.student_id and s.deleted_at is null"
                        + " left join college_branches b on b.id = s.branch_id left join college_companies c on c.id = d.company_id where eo.college_id = ?", 1, "count(*)",
                dims(ACTION, "case eo.action when 'INCLUDE' then 'Included' else 'Excluded' end", COMPANY, "c.name", BRANCH, "b.code", MONTH, "date_format(eo.created_at, '%Y-%m')"),
                "eo.created_at", bt, br, Map.of()));
        add(new Def("application_withdrawal_rate", "Application withdrawal rate", "Withdrawn applications as a % of all applications", Unit.PERCENT, apps, 1,
                "round(100 * sum(a.status = 'WITHDRAWN') / nullif(count(*), 0), 1)", without(appDims, STATUS), "a.created_at", bt, br, Map.of()));
        add(new Def("apply_days_before_deadline", "Days applied before the deadline", "Average days between a student's application and the drive's registration deadline", Unit.SCORE,
                apps + " and d.registration_deadline is not null and a.status <> 'WITHDRAWN'", 1,
                "round(avg(timestampdiff(hour, a.created_at, d.registration_deadline)) / 24, 1)", without(appDims, STATUS), "a.created_at", bt, br, Map.of()));

        // ---- interviews
        String slots = "from college_interview_slots i left join college_drives d on d.id = i.drive_id left join college_companies c on c.id = d.company_id where i.college_id = ?";
        Map<Dimension, String> slotDims = dims(MONTH, "date_format(i.starts_at, '%Y-%m')", COMPANY, "c.name", MODE, INTERVIEW_MODE_SQL, PANEL, "nullif(trim(i.panel_name), '')");
        add(new Def("interview_reschedule_rate", "Interview reschedule rate", "Interview slots that were rescheduled at least once, as a % of slots", Unit.PERCENT, slots, 1,
                "round(100 * sum(i.reschedule_count > 0) / nullif(count(*), 0), 1)", slotDims, "i.starts_at", null, null, Map.of()));
        add(new Def("interview_no_show_rate", "Interview no-show rate", "Slots marked no-show as a % of held slots (completed or no-show)", Unit.PERCENT,
                slots + " and i.status in ('COMPLETED','NO_SHOW')", 1, "round(100 * sum(i.status = 'NO_SHOW') / nullif(count(*), 0), 1)", slotDims, "i.starts_at", null, null, Map.of()));
        add(new Def("interview_reminder_rate", "Interview reminder rate", "Slots that were sent a reminder, as a % of scheduled or completed slots", Unit.PERCENT,
                slots + " and i.status in ('SCHEDULED','COMPLETED')", 1, "round(100 * sum(i.reminder_sent_at is not null) / nullif(count(*), 0), 1)", slotDims, "i.starts_at", null, null, Map.of()));
        String cards = """
                from college_round_scorecards sc
                join college_applications a on a.id = sc.application_id
                join college_students s on s.id = a.student_id and s.deleted_at is null
                left join college_branches b on b.id = s.branch_id
                left join college_drive_rounds r on r.id = sc.round_id
                left join college_drives d on d.id = a.drive_id
                left join college_companies c on c.id = d.company_id
                where sc.college_id = ?""";
        Map<Dimension, String> cardDims = dims(COMPANY, "c.name", BRANCH, "b.code", BATCH, "cast(s.batch_year as char)", ROUND, "r.round_type", MONTH, "date_format(sc.created_at, '%Y-%m')");
        for (String[] k : new String[][]{{"technical", "Technical rating", "technical skill"}, {"communication", "Communication rating", "communication"}, {"attitude", "Attitude rating", "attitude"}})
            add(new Def("interview_" + k[0] + "_rating", k[1] + " from interviews", "Average interviewer rating of " + k[2] + " on scorecards (1-5)", Unit.SCORE,
                    cards + " and sc." + k[0] + " is not null", 1, "round(avg(sc." + k[0] + "), 2)", cardDims, "sc.created_at", bt, br, Map.of(ROUND, "min(r.seq)")));

        // ---- companies
        String comp = "from college_companies c where c.college_id = ? and c.deleted_at is null";
        Map<Dimension, String> compDims = dims(STATUS, "c.mou_status", INDUSTRY, "nullif(trim(c.industry), '')", LOCATION, "nullif(trim(c.hq_location), '')");
        add(new Def("new_companies", "Companies added", "Companies added to the recruiter list in the period", Unit.COUNT, comp, 1, "count(*)",
                with(compDims, MONTH, "date_format(c.created_at, '%Y-%m')"), "c.created_at", null, null, Map.of()));
        add(new Def("mou_expiring_soon", "MoUs expiring soon", "Companies whose MoU ends in the next 90 days", Unit.COUNT,
                comp + " and c.mou_expiry between curdate() and date_add(curdate(), interval 90 day)", 1, "count(*)", compDims, null, null, null, Map.of()));
        add(new Def("follow_ups_overdue", "Company follow-ups overdue", "Companies whose next follow-up date has passed", Unit.COUNT,
                comp + " and c.next_follow_up is not null and c.next_follow_up < curdate()", 1, "count(*)", compDims, null, null, null, Map.of()));
        add(new Def("company_contact_coverage", "Companies with a contact person", "Share of companies that have at least one contact person saved, in %", Unit.PERCENT, comp, 1,
                "round(100 * sum(exists(select 1 from college_company_contacts k where k.company_id = c.id)) / nullif(count(*), 0), 1)", compDims, null, null, null, Map.of()));
        add(new Def("repeat_companies", "Repeat recruiters", "Companies that hired in two or more different batches", Unit.COUNT,
                "from college_companies c join (select o.company_id from college_offers o join college_students s on s.id = o.student_id and s.deleted_at is null"
                        + " where o.college_id = ? and o.status in " + ACTIVE_OFFER + " group by o.company_id having count(distinct s.batch_year) >= 2) rc on rc.company_id = c.id"
                        + " where c.college_id = ? and c.deleted_at is null", 2, "count(*)", compDims, null, null, null, Map.of()));
        String fb = "from college_company_feedback f left join college_companies c on c.id = f.company_id where f.college_id = ?";
        Map<Dimension, String> fbDims = dims(COMPANY, "c.name", MONTH, "date_format(f.created_at, '%Y-%m')");
        add(new Def("company_rating", "Company rating", "Average rating (1-5) the placement cell gave companies after drives", Unit.SCORE, fb + " and f.rating is not null", 1,
                "round(avg(f.rating), 2)", fbDims, "f.created_at", null, null, Map.of()));
        add(new Def("company_feedback_count", "Company feedback entries", "Feedback entries recorded about companies", Unit.COUNT, fb, 1, "count(*)", fbDims, "f.created_at", null, null, Map.of()));

        // ---- documents
        String docs = "from college_student_documents sd join college_students s on s.id = sd.student_id and s.deleted_at is null left join college_branches b on b.id = s.branch_id where sd.college_id = ?";
        Map<Dimension, String> docDims = dims(TYPE, "sd.doc_type", BRANCH, "b.code", BATCH, "cast(s.batch_year as char)");
        add(new Def("documents_verify_days", "Days to verify a document", "Average days between a document's upload and its verification (verified or rejected ones)", Unit.SCORE,
                docs + " and sd.verified_at is not null", 1, "round(avg(timestampdiff(hour, sd.created_at, sd.verified_at)) / 24, 1)", docDims, null, bt, br, Map.of()));
        add(new Def("documents_pending_over_week", "Documents waiting over a week", "Documents still pending verification more than 7 days after upload", Unit.COUNT,
                docs + " and sd.verification_status = 'PENDING' and sd.created_at < date_sub(now(), interval 7 day)", 1, "count(*)", docDims, null, bt, br, Map.of()));

        // ---- tests and Code ground
        add(new Def("test_auto_submits", "Auto-submitted attempts", "Test attempts the system submitted for the student, by the reason (time up, tab switch...)", Unit.COUNT,
                attempts + " and pa.auto_submit_reason is not null", 1, "count(*)", with(dimsOfTests(), REASON, "pa.auto_submit_reason"), "pa.submitted_at", bt, br, Map.of()));
        add(new Def("attempts_with_extra_time", "Attempts given extra time", "Test attempts where the student was given extra minutes", Unit.COUNT,
                attempts + " and coalesce(pa.extra_minutes, 0) > 0", 1, "count(*)", dimsOfTests(), "pa.submitted_at", bt, br, Map.of()));
        add(new Def("test_reviews_pending", "Test reviews pending", "Submitted attempts still waiting for a coding or manual review", Unit.COUNT,
                attempts + " and pa.review_status = 'PENDING'", 1, "count(*)", dimsOfTests(), "pa.submitted_at", bt, br, Map.of()));
        add(new Def("college_tests", "Tests created", "Tests the placement cell created", Unit.COUNT, "from prep_tests pt where pt.college_id = ?", 1, "count(*)",
                dims(MODE, "pt.mode", MONTH, "date_format(pt.created_at, '%Y-%m')", STATUS, "case when pt.published = 1 then 'Published' else 'Draft' end"), "pt.created_at", null, null, Map.of()));
        add(new Def("test_results_released_rate", "Test results released", "Published tests whose results were released to students, in %", Unit.PERCENT,
                "from prep_tests pt where pt.college_id = ? and pt.published = 1", 1, "round(100 * sum(pt.results_released = 1) / nullif(count(*), 0), 1)",
                dims(MODE, "pt.mode", MONTH, "date_format(pt.created_at, '%Y-%m')"), "pt.created_at", null, null, Map.of()));
        add(new Def("test_participation_rate", "Students who took a test", "Students who submitted at least one test attempt, as a % of students", Unit.PERCENT,
                "from " + student + " where s.college_id = ? and s.deleted_at is null", 1,
                "round(100 * sum(exists(select 1 from prep_attempts xa where xa.user_id = s.user_id and xa.submitted_at is not null)) / nullif(count(*), 0), 1)",
                studentDims, null, bt, br, Map.of()));
        add(new Def("code_practice_days", "Code practice days", "Days on which a student submitted code on Code ground (one count per student per day)", Unit.COUNT,
                "from code_ground_submissions cs join college_students s on s.user_id = cs.user_id and s.college_id = ? and s.deleted_at is null left join college_branches b on b.id = s.branch_id where 1 = 1", 1,
                "count(distinct concat(cs.user_id, date(date_add(cs.created_at, interval 330 minute))))",
                dims(BRANCH, "b.code", BATCH, "cast(s.batch_year as char)", GENDER, GENDER_SQL, MONTH, "date_format(date_add(cs.created_at, interval 330 minute), '%Y-%m')"),
                "date_add(cs.created_at, interval 330 minute)", bt, br, Map.of()));

        // ---- AI interviews
        add(new Def("ai_interview_completion_rate", "AI interview completion rate", "AI interviews that finished with a report, as a % of those started", Unit.PERCENT, sessions, 1,
                "round(100 * sum(x.status = 'COMPLETED') / nullif(count(*), 0), 1)", aiDims, "x.started_at", bt, br, Map.of()));
        add(new Def("ai_readiness", "AI interview readiness", "Finished AI interviews by the verdict: ready, almost ready, needs practice", Unit.COUNT,
                sessions.replace("where x.college_id = ?", "join ai_interview_reports r on r.session_id = x.id where x.college_id = ?"), 1, "count(*)",
                with(aiDims, READINESS, "case r.recommendation when 'READY' then 'Ready' when 'ALMOST_READY' then 'Almost ready' else 'Needs practice' end"),
                "x.started_at", bt, br, Map.of(READINESS, "min(case r.recommendation when 'READY' then 1 when 'ALMOST_READY' then 2 else 3 end)")));
        String ans = "from ai_interview_answers aa join ai_interview_sessions x on x.id = aa.session_id join college_students s on s.id = x.student_id and s.deleted_at is null"
                + " left join college_branches b on b.id = s.branch_id where x.college_id = ?";
        Map<Dimension, String> ansDims = dims(BRANCH, "b.code", BATCH, "cast(s.batch_year as char)", TYPE, "x.interview_type", MONTH, "date_format(aa.answered_at, '%Y-%m')",
                MODE, "case aa.input_mode when 'VOICE' then 'Voice' else 'Text' end");
        add(new Def("ai_voice_answer_rate", "Voice answer rate", "AI interview answers given by voice (not typed), in %", Unit.PERCENT, ans, 1,
                "round(100 * sum(aa.input_mode = 'VOICE') / nullif(count(*), 0), 1)", without(ansDims, MODE), "aa.answered_at", bt, br, Map.of()));
        add(new Def("ai_speaking_pace", "Speaking pace", "Average words per minute of spoken AI interview answers", Unit.SCORE, ans + " and aa.words_per_minute > 0", 1,
                "round(avg(aa.words_per_minute), 0)", without(ansDims, MODE), "aa.answered_at", bt, br, Map.of()));
        add(new Def("interview_purchases", "Interview credit purchases", "Purchases of extra AI interview credits by students", Unit.COUNT,
                "from interview_purchases ip where ip.college_id = ?", 1, "count(*)", dims(STATUS, "ip.status", MONTH, "date_format(ip.created_at, '%Y-%m')"), "ip.created_at", null, null, Map.of()));
        add(new Def("interview_purchase_amount", "Interview purchase amount", "Rupees paid for AI interview credits (paid purchases only)", Unit.SCORE,
                "from interview_purchases ip where ip.college_id = ? and ip.status = 'PAID'", 1, "round(sum(ip.amount_paise) / 100, 0)",
                dims(MONTH, "date_format(ip.created_at, '%Y-%m')"), "ip.created_at", null, null, Map.of()));

        // ---- off-campus NOC
        String noc = "from off_campus_noc_requests n join college_students s on s.id = n.student_id and s.deleted_at is null left join college_branches b on b.id = s.branch_id where n.college_id = ?";
        Map<Dimension, String> nocDims = dims(STATUS, "n.status", BRANCH, "b.code", BATCH, "cast(s.batch_year as char)", MONTH, "date_format(n.created_at, '%Y-%m')");
        add(new Def("noc_requests", "NOC requests", "Students' requests for a no-objection certificate for an off-campus offer", Unit.COUNT, noc, 1, "count(*)", nocDims, "n.created_at", bt, br, Map.of()));
        add(new Def("noc_approval_rate", "NOC approval rate", "Approved as a % of decided NOC requests (approved or rejected)", Unit.PERCENT, noc + " and n.status in ('APPROVED','REJECTED')", 1,
                "round(100 * sum(n.status = 'APPROVED') / nullif(count(*), 0), 1)", without(nocDims, STATUS), "n.created_at", bt, br, Map.of()));
        add(new Def("noc_decision_days", "Days to decide a NOC", "Average days from a NOC request to the decision", Unit.SCORE, noc + " and n.decided_at is not null", 1,
                "round(avg(timestampdiff(hour, n.created_at, n.decided_at)) / 24, 1)", without(nocDims, STATUS), "n.created_at", bt, br, Map.of()));

        // ---- the placement cell's team and its activity
        add(new Def("team_members", "Placement team members", "People with access to the college portal", Unit.COUNT, "from college_members m where m.college_id = ?", 1, "count(*)",
                dims(ROLE, "case m.role when 'COLLEGE_ADMIN' then 'Admin' when 'COLLEGE_COORDINATOR' then 'Coordinator' else 'Viewer' end", STATUS, "m.status"), null, null, null, Map.of()));
        add(new Def("team_inactive_members", "Inactive team members", "Active team members who have not logged in for 30 days", Unit.COUNT,
                "from college_members m where m.college_id = ? and m.status = 'ACTIVE' and (m.last_login_at is null or m.last_login_at < date_sub(now(), interval 30 day))", 1, "count(*)",
                dims(ROLE, "case m.role when 'COLLEGE_ADMIN' then 'Admin' when 'COLLEGE_COORDINATOR' then 'Coordinator' else 'Viewer' end"), null, null, null, Map.of()));
        add(new Def("team_invites", "Team invites", "Invitations sent to join the placement team", Unit.COUNT, "from college_invites v where v.college_id = ?", 1, "count(*)",
                dims(STATUS, "case when v.accepted_at is not null then 'Joined' when v.revoked_at is not null then 'Revoked' when v.expires_at < now() then 'Expired' else 'Waiting' end",
                        MONTH, "date_format(v.created_at, '%Y-%m')"), "v.created_at", null, null, Map.of()));
        add(new Def("audit_events", "Audit log events", "Actions recorded in the college's audit log", Unit.COUNT, "from college_audit_logs l where l.college_id = ?", 1, "count(*)",
                dims(TYPE, "l.entity_type", ACTION, "l.action", ACTOR, "l.actor_name", MONTH, "date_format(l.created_at, '%Y-%m')"), "l.created_at", null, null, Map.of()));
        add(new Def("import_jobs", "Data imports", "Student or data file imports run (not previews)", Unit.COUNT, "from college_import_jobs j where j.college_id = ? and j.dry_run = 0", 1, "count(*)",
                dims(MONTH, "date_format(j.created_at, '%Y-%m')"), "j.created_at", null, null, Map.of()));
        add(new Def("import_error_rate", "Import error rate", "Rows that failed as a % of rows in imports (not previews)", Unit.PERCENT,
                "from college_import_jobs j where j.college_id = ? and j.dry_run = 0", 1, "round(100 * sum(j.error_rows) / nullif(sum(j.total_rows), 0), 1)",
                dims(MONTH, "date_format(j.created_at, '%Y-%m')"), "j.created_at", null, null, Map.of()));
        add(new Def("scheduled_reports", "Scheduled reports", "Reports set up to be emailed on a schedule", Unit.COUNT, "from college_scheduled_reports r where r.college_id = ?", 1, "count(*)",
                dims(TYPE, "r.report_type", STATUS, "case when r.active = 1 then 'Active' else 'Paused' end", MODE, "r.frequency"), null, null, null, Map.of()));
        add(new Def("college_storage_mb", "Storage used", "Space used by the college's uploaded files, in MB", Unit.SCORE, "from college_files f where f.college_id = ?", 1,
                "round(sum(f.size_bytes) / 1048576, 1)", dims(TYPE, "f.category", MONTH, "date_format(f.created_at, '%Y-%m')"), "f.created_at", null, null, Map.of()));
        add(new Def("support_tickets", "Support tickets", "Support tickets raised by the college's users", Unit.COUNT, "from support_tickets t where t.college_id = ?", 1, "count(*)",
                dims(STATUS, "t.status", TYPE, "t.category", MONTH, "date_format(t.created_at, '%Y-%m')"), "t.created_at", null, null, Map.of()));
        add(new Def("support_reply_hours", "Hours to answer a support ticket", "Average hours from a ticket being raised to the reply", Unit.SCORE,
                "from support_tickets t where t.college_id = ? and t.replied_at is not null", 1, "round(avg(timestampdiff(minute, t.created_at, t.replied_at)) / 60, 1)",
                dims(TYPE, "t.category", MONTH, "date_format(t.created_at, '%Y-%m')"), "t.created_at", null, null, Map.of()));

        // ---- students needing attention
        add(new Def("at_risk_students", "Students at risk", "Eligible students with no placed offer who have not applied to any drive and not taken any test", Unit.COUNT,
                "from " + student + " left join " + placedSet + " p on p.student_id = s.id where s.college_id = ? and s.deleted_at is null and s.status not in ('DEBARRED','OPTED_OUT')"
                        + " and p.student_id is null and not exists(select 1 from college_applications xa where xa.student_id = s.id)"
                        + " and not exists(select 1 from prep_attempts xp where xp.user_id = s.user_id and xp.submitted_at is not null)", 2,
                "count(*)", studentDims, null, bt, br, Map.of()));
    }

    private static Map<Dimension, String> dimsOfTests() {
        return dims(MONTH, "date_format(pa.submitted_at, '%Y-%m')", TEST, "pt.title", BRANCH, "b.code", BATCH, "cast(s.batch_year as char)", GENDER, GENDER_SQL, MODE, "pt.mode");
    }

    private static Map<Dimension, String> dims(Object... kv) {
        Map<Dimension, String> m = new LinkedHashMap<>();
        for (int i = 0; i < kv.length; i += 2) m.put((Dimension) kv[i], (String) kv[i + 1]);
        return m;
    }

    private static Map<Dimension, String> with(Map<Dimension, String> base, Dimension d, String sql) {
        Map<Dimension, String> m = new LinkedHashMap<>(base);
        m.put(d, sql);
        return m;
    }

    private static Map<Dimension, String> without(Map<Dimension, String> base, Dimension d) {
        Map<Dimension, String> m = new LinkedHashMap<>(base);
        m.remove(d);
        return m;
    }
}
