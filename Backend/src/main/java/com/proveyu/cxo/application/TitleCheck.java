package com.proveyu.cxo.application;

import com.proveyu.cxo.domain.CxoModel.Dimension;
import com.proveyu.cxo.domain.CxoModel.Unit;

import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

import static com.proveyu.cxo.domain.CxoModel.Dimension.*;

/**
 * Whether a widget title (usually written by the model) says what the widget really shows. A title fails when it:
 * <ul>
 *   <li>names something only other metrics measure ("Flagged attempts" on an average score, "Average CTC" on the highest CTC),</li>
 *   <li>compares two things ("X vs Y"): a widget shows one metric,</li>
 *   <li>calls a count a rate or percentage,</li>
 *   <li>names a split the widget does not have ("... by branch" on a monthly chart, "Monthly ..." on a ranking).</li>
 * </ul>
 * A failing title is replaced with one built from the metric and its split, so the label never contradicts the numbers.
 */
final class TitleCheck {

    private TitleCheck() {}

    private static Pattern whole(String regex) {
        return Pattern.compile("\\b(" + regex + ")\\b", Pattern.CASE_INSENSITIVE);
    }

    private static Pattern words(String regex) {
        return Pattern.compile("\\b(" + regex + ")", Pattern.CASE_INSENSITIVE);
    }

    /** Words that only some metrics may use, with those metrics. */
    private static final Map<Pattern, Set<String>> OWNED = Map.ofEntries(
            Map.entry(words("flag|proctor|cheat|integrity|malpractice|violation"), Set.of("proctoring_flags", "flagged_attempts", "exam_proctoring_setup", "test_auto_submits")),
            Map.entry(words("ctc|package|salary|lpa|compensation"), Set.of("avg_ctc", "highest_ctc", "lowest_ctc", "median_ctc", "offers_by_ctc", "avg_drive_ctc")),
            Map.entry(words("score|marks"), Set.of("mock_test_avg_score", "ai_interview_score", "exam_avg_score", "exam_marks_locked_rate")),
            Map.entry(words("unplaced|not placed|yet to be placed"), Set.of("unplaced_students", "unplaced_list")),
            Map.entry(words("funnel"), Set.of("placement_funnel")),
            Map.entry(words("round"), Set.of("round_results", "round_pass_rate")),
            Map.entry(words("announcement|circular"), Set.of("announcements", "announcement_read_rate")),
            Map.entry(words("notice"), Set.of("announcements", "announcement_read_rate", "exam_notices", "exam_notice_read_rate", "exam_notices_with_files_rate")),
            Map.entry(words("off[- ]?campus"), Set.of("offcampus_applications")),
            Map.entry(words("accept|declin"), Set.of("offer_acceptance_rate", "offers", "offer_decisions")),
            Map.entry(words("mou|partner"), Set.of("companies", "mou_expiring_soon")),
            Map.entry(words("offers? count|number of offers|offers? made|offers? given"), Set.of("offers", "offer_decisions", "offers_by_ctc")),
            Map.entry(words("ai interview|ai mock|mock interview"), Set.of("ai_interviews", "ai_interview_score", "ai_interview_completion_rate", "ai_readiness")),
            Map.entry(words("highest|maximum|max\\b|peak"), Set.of("highest_ctc", "unplaced_list")),
            Map.entry(words("average|avg\\b|mean"), Set.of("avg_ctc", "avg_drive_ctc", "avg_cgpa", "mock_test_avg_score", "ai_interview_score", "exam_avg_score", "avg_drive_stipend", "avg_bond_months")),
            Map.entry(words("selection rate|conversion"), Set.of("selection_rate", "placement_funnel")),
            Map.entry(words("lowest|minimum|min\\b|least"), Set.of("lowest_ctc")),
            Map.entry(words("median|middle"), Set.of("median_ctc")),
            Map.entry(words("cgpa|gpa"), Set.of("avg_cgpa", "unplaced_list")),
            Map.entry(words("more than one offer|multiple offers?|multi[- ]offer"), Set.of("multi_offer_students")),
            Map.entry(words("never applied|no applications?|not applied|zero applications?"), Set.of("zero_application_students")),
            Map.entry(words("documents?"), Set.of("student_documents", "documents_verify_days", "documents_pending_over_week")),
            Map.entry(words("code ground|coding|coders?|submissions?|solved"), Set.of("code_submissions", "code_accept_rate", "code_active_coders", "code_problems_solved", "code_guides_read", "code_guide_readers")),
            Map.entry(words("guides?"), Set.of("code_guides_read", "code_guide_readers")),
            Map.entry(words("read rate|opened|read by"), Set.of("announcement_read_rate", "exam_notice_read_rate", "exam_message_read_rate")),
            Map.entry(words("attendance|present|absent|roll call"), Set.of("exam_attendance_rate", "exam_rollcall")),
            Map.entry(words("approval|approved"), Set.of("exam_paper_approval_rate", "exam_papers")),
            Map.entry(words("elective"), Set.of("exam_elective_registrations", "exam_registration_changes", "exam_subjects")),
            Map.entry(words("programmes?|course length"), Set.of("programmes", "programme_course_years", "students_by_programme")),
            Map.entry(words("duty|duties|invigilat"), Set.of("exam_duties", "exam_invigilators", "exam_duty_hours")),
            Map.entry(words("seats?|seating"), Set.of("exam_seats_allotted", "exam_seats_told_rate", "exam_lab_capacity", "drive_eligible_students", "exam_lab_utilisation")),
            Map.entry(words("class teachers?"), Set.of("exam_class_teacher_coverage")),
            Map.entry(words("reminders?"), Set.of("exam_reminders_sent", "interview_reminder_rate")),
            Map.entry(words("rating"), Set.of("company_rating", "interview_technical_rating", "interview_communication_rating", "interview_attitude_rating")),
            Map.entry(words("noc"), Set.of("noc_requests", "noc_approval_rate", "noc_decision_days")),
            Map.entry(words("interview credit|credit purchase"), Set.of("interview_purchases", "interview_purchase_amount")),
            Map.entry(words("audit"), Set.of("audit_events")),
            Map.entry(words("support ticket|ticket"), Set.of("support_tickets", "support_reply_hours")));

    private static final Pattern COMPARISON = words("vs\\.?|versus|compared (to|with)");
    private static final Pattern RATE = words("rate|percent|percentage|ratio|share")
            ;
    private static final Pattern PERCENT_SIGN = Pattern.compile("%");

    /** Phrases that announce a split ("by branch", "branch-wise", "per month", "top recruiters"). */
    private static final Map<Dimension, Pattern> SPLIT = Map.ofEntries(
            Map.entry(BRANCH, split("branch(es)?|department(s)?|stream(s)?")),
            Map.entry(COMPANY, Pattern.compile("\\b((by|per|across|each)\\s+(compan(y|ies)|recruiters?|employers?)|(compan(y|ies)|recruiter)[- ]?wise|top\\s+(compan|recruit|employer|hirer))", Pattern.CASE_INSENSITIVE)),
            Map.entry(BATCH, split("batch(es)?|year(s)?")),
            Map.entry(MONTH, Pattern.compile("\\b(month|monthly|trend|over time|per month|timeline|month[- ]?on[- ]?month)\\b", Pattern.CASE_INSENSITIVE)),
            Map.entry(STATUS, split("status(es)?")),
            Map.entry(TEST, split("tests?")),
            Map.entry(ROUND, split("rounds?|stages? of selection")),
            Map.entry(JOB, split("jobs?|roles?")),
            Map.entry(TIER, split("tiers?")),
            Map.entry(DIFFICULTY, split("difficulty|levels?")),
            Map.entry(TYPE, split("types?|kinds?")),
            Map.entry(YEAR, split("years?|calendar years?")),
            Map.entry(LANGUAGE, split("languages?")),
            Map.entry(TOPIC, split("topics?")),
            Map.entry(GENDER, split("gender|sex")),
            Map.entry(CGPA_BAND, split("cgpa( bands?| ranges?)?|grades?")),
            Map.entry(ANNOUNCEMENT, split("announcements?")),
            Map.entry(NOTICE, split("notices?")),
            Map.entry(CYCLE, split("cycles?|exam rounds?")),
            Map.entry(SUBJECT, split("subjects?|courses?")),
            Map.entry(LAB, split("labs?")),
            Map.entry(SECTION, split("sections?|divisions?")),
            Map.entry(SEMESTER, split("semesters?|sems?")),
            Map.entry(ROLE, split("roles?|designations?")),
            Map.entry(PROGRAMME, split("programmes?|degrees?")),
            Map.entry(GAP, split("gap( years?)?")),
            Map.entry(DRIVE, split("drives?")),
            Map.entry(MODE, split("modes?")),
            Map.entry(LOCATION, split("locations?|cit(y|ies)")),
            Map.entry(SOURCE, split("sources?")),
            Map.entry(PANEL, split("panels?")),
            Map.entry(INDUSTRY, split("industr(y|ies)|sectors?")),
            Map.entry(REASON, split("reasons?")),
            Map.entry(ACTION, split("actions?")),
            Map.entry(ACTOR, split("users?|actors?|persons?")),
            Map.entry(SCORE_BAND, split("score bands?|marks bands?")),
            Map.entry(PROCTOR, split("proctoring( settings?)?")),
            Map.entry(ENGAGEMENT, split("engagement|practice habits?")));

    private static Pattern split(String noun) {
        return Pattern.compile("\\b((by|per|across|each|every)\\s+(" + noun + ")\\b|(" + noun + ")[- ]?wise\\b)", Pattern.CASE_INSENSITIVE);
    }

    /**
     * One group of a split named in a title the widget is not split by: "Hard problems solved" over all problems, "Female placed"
     * over everyone, "Accepted offers" over every offer. The catalog cannot filter by these, so the number would be the total.
     */
    private static final Map<Dimension, Pattern> ONE_GROUP = Map.of(
            DIFFICULTY, whole("easy|medium|hard"),
            GENDER, whole("male|female|girls?|boys?|women|men"));
    private static final Pattern OFFER_STATUS = whole("accepted|declined|joined|open|pending|rejected");

    static boolean fits(String title, String metric, Unit unit, Dimension dim) {
        return fits(title, metric, unit, dim, Set.of());
    }

    /** As {@link #fits(String, String, Unit, Dimension)}, for a widget filtered on {@code filtered} (it may name those groups). */
    static boolean fits(String title, String metric, Unit unit, Dimension dim, Set<Dimension> filtered) {
        if (COMPARISON.matcher(title).find()) return false;
        for (Map.Entry<Dimension, Pattern> e : ONE_GROUP.entrySet()) {
            if (dim != e.getKey() && !filtered.contains(e.getKey()) && e.getValue().matcher(title).find()) return false;
        }
        if ((metric.equals("offers") || metric.equals("offer_decisions")) && dim != STATUS && OFFER_STATUS.matcher(title).find()) return false;
        for (Map.Entry<Pattern, Set<String>> e : OWNED.entrySet()) {
            if (!e.getValue().contains(metric) && e.getKey().matcher(title).find()) return false;
        }
        if (unit == Unit.COUNT && (RATE.matcher(title).find() || PERCENT_SIGN.matcher(title).find())) return false;
        for (Map.Entry<Dimension, Pattern> e : SPLIT.entrySet()) {
            if ((dim == BATCH && e.getKey() == YEAR) || (dim == YEAR && e.getKey() == BATCH)) continue; // "by year" and "by batch" mean the same here
            if (e.getKey() != dim && e.getValue().matcher(title).find()) {
                // a CTC band chart may say "package"; a funnel shows stages; a list of students may say "branch" in its scope
                if (dim == STUDENT || dim == STAGE) continue;
                return false;
            }
        }
        return true;
    }
}
