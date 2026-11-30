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
            Map.entry(words("flag|proctor|cheat|integrity|malpractice|violation"), Set.of("proctoring_flags", "flagged_attempts")),
            Map.entry(words("ctc|package|salary|lpa|compensation"), Set.of("avg_ctc", "highest_ctc", "lowest_ctc", "median_ctc", "offers_by_ctc", "avg_drive_ctc")),
            Map.entry(words("score|marks"), Set.of("mock_test_avg_score", "ai_interview_score")),
            Map.entry(words("unplaced|not placed|yet to be placed"), Set.of("unplaced_students", "unplaced_list")),
            Map.entry(words("funnel"), Set.of("placement_funnel")),
            Map.entry(words("round"), Set.of("round_results", "round_pass_rate")),
            Map.entry(words("announcement|notice|circular"), Set.of("announcements", "announcement_read_rate")),
            Map.entry(words("off[- ]?campus"), Set.of("offcampus_applications")),
            Map.entry(words("accept|declin"), Set.of("offer_acceptance_rate", "offers", "offer_decisions")),
            Map.entry(words("mou|partner"), Set.of("companies")),
            Map.entry(words("offers? count|number of offers|offers? made|offers? given"), Set.of("offers", "offer_decisions", "offers_by_ctc")),
            Map.entry(words("ai interview|ai mock|mock interview"), Set.of("ai_interviews", "ai_interview_score")),
            Map.entry(words("highest|maximum|max\\b|peak"), Set.of("highest_ctc", "unplaced_list")),
            Map.entry(words("average|avg\\b|mean"), Set.of("avg_ctc", "avg_drive_ctc", "avg_cgpa", "mock_test_avg_score", "ai_interview_score")),
            Map.entry(words("selection rate|conversion"), Set.of("selection_rate", "placement_funnel")),
            Map.entry(words("lowest|minimum|min\\b|least"), Set.of("lowest_ctc")),
            Map.entry(words("median|middle"), Set.of("median_ctc")),
            Map.entry(words("cgpa|gpa"), Set.of("avg_cgpa", "unplaced_list")),
            Map.entry(words("more than one offer|multiple offers?|multi[- ]offer"), Set.of("multi_offer_students")),
            Map.entry(words("never applied|no applications?|not applied|zero applications?"), Set.of("zero_application_students")),
            Map.entry(words("documents?"), Set.of("student_documents")),
            Map.entry(words("code ground|coding|coders?|submissions?|solved"), Set.of("code_submissions", "code_accept_rate", "code_active_coders", "code_problems_solved", "code_guides_read", "code_guide_readers")),
            Map.entry(words("guides?"), Set.of("code_guides_read", "code_guide_readers")),
            Map.entry(words("read rate|opened|read by"), Set.of("announcement_read_rate")));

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
            Map.entry(ANNOUNCEMENT, split("announcements?|notices?")));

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
