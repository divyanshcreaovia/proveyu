package com.proveyu.cxo.application;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.proveyu.cxo.application.SpecSanitizer.CollegeRef;
import com.proveyu.cxo.domain.CxoModel.DashboardSpec;
import com.proveyu.cxo.domain.CxoModel.Dimension;
import com.proveyu.cxo.domain.CxoModel.Filter;
import com.proveyu.cxo.domain.CxoModel.MetricInfo;
import com.proveyu.cxo.domain.CxoModel.WidgetSpec;
import com.proveyu.cxo.domain.CxoModel.WidgetType;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static com.proveyu.cxo.domain.CxoModel.Dimension.*;
import static com.proveyu.cxo.domain.CxoModel.WidgetType.*;

/**
 * Turns a question into a dashboard spec. With an AI key the model plans it from the metric catalog; without one (or when the model
 * fails) a keyword planner answers. Either way the result goes through {@link SpecSanitizer}.
 */
@Component
@RequiredArgsConstructor
public class DashboardPlanner {

    /** @param cached true when the plan came from the AI answer cache (no model call) */
    public record Plan(DashboardSpec spec, String source, boolean cached) {}

    private final CxoAiClient ai;
    private final MetricCatalog catalog;
    private final SpecSanitizer sanitizer;
    private final ObjectMapper json;
    private final CxoAiCache cache;
    private final ScopeEnforcer scope;

    /**
     * The plan for a question: from the AI answer cache when the same question (on the same dashboard) was asked before, else from the
     * model (and cached), else from the keyword planner.
     */
    public Plan plan(UUID collegeId, String prompt, DashboardSpec current, CollegeRef ref) {
        Plan p = planned(collegeId, prompt, current, ref);
        // the years named in the question are applied here, to every plan whoever made it (model, cache or keywords)
        DashboardSpec spec = scope.apply(p.spec(), prompt, ref);
        DateRanges.Range r = DateRanges.find(prompt);
        if (r != null && !spec.widgets().isEmpty()) { // the title says the period too ("Offers · batch 2027 · 1 Jan 2026 – 31 Oct 2026")
            String label = DateRanges.label(r.from(), r.to());
            String title = spec.title() == null || spec.title().isBlank() ? "Placement overview" : spec.title();
            if (!title.contains(label)) spec = new DashboardSpec(title + " · " + label, spec.summary(), spec.widgets());
        }
        return new Plan(spec, p.source(), p.cached());
    }

    private Plan planned(UUID collegeId, String prompt, DashboardSpec current, CollegeRef ref) {
        boolean refining = current != null && current.widgets() != null && !current.widgets().isEmpty();
        // a branch the college does not have: say so, never answer with the whole college's numbers under its name
        String missing = BranchNames.missing(prompt, ref);
        if (missing != null) return new Plan(new DashboardSpec("", noSuchBranch(missing, ref), List.of()), "RULES", false);
        String unknown = unknownBranch(prompt, ref);
        if (unknown != null) return new Plan(new DashboardSpec("", noSuchBranch(unknown, ref), List.of()), "RULES", false);
        // something the portal does not record (a student's home city, product vs service companies, fees): say so, never a nearby total
        String untracked = untracked(prompt);
        if (untracked != null) return new Plan(new DashboardSpec("", untrackedReply(untracked), List.of()), "RULES", false);
        String key = CxoAiCache.key("plan-v12", CxoAiCache.normalize(prompt), refining ? write(current) : "");
        Optional<DashboardSpec> hit = cache.get(collegeId, CxoAiCache.Kind.PLAN, key).flatMap(this::read).map(s -> sanitizer.clean(s, ref));
        if (hit.isPresent() && !hit.get().widgets().isEmpty()) return new Plan(filled(hit.get(), prompt, refining, ref), "AI", true);

        Optional<JsonNode> reply = ai.json(systemPrompt(ref), userPrompt(prompt, current), 0.2);
        if (reply.isPresent()) {
            if (refining) newFirst(reply.get(), current);
            DashboardSpec spec = sanitizer.fromJson(reply.get(), ref);
            if (refining) spec = sanitizer.clean(trusted(spec, prompt, ref, current), ref);
            if (!spec.widgets().isEmpty()) {
                cache.put(collegeId, CxoAiCache.Kind.PLAN, key, write(spec));
                return new Plan(filled(spec, prompt, refining, ref), "AI", false);
            }
        }
        DashboardSpec rules = sanitizer.clean(refining ? refine(prompt, sanitizer.clean(current, ref), ref) : rules(prompt, ref), ref);
        if (rules.widgets().isEmpty()) return new Plan(rules, "RULES", false); // not a question these numbers answer: a reply, no dashboard
        return new Plan(timeCompare(prompt) ? comparable(rules, ref) : rules, "RULES", false);
    }

    static final int MIN_WIDGETS = 6;

    /**
     * The model's filters held to the question: a filter stays only when the question (or the dashboard being changed) names it, so
     * the model can never narrow numbers nobody asked to narrow; and every filter the question names is on every widget (a widget
     * whose metric cannot take it leaves, rather than showing a total).
     */
    DashboardSpec trusted(DashboardSpec spec, String prompt, CollegeRef ref, DashboardSpec current) {
        String lower = prompt.toLowerCase(Locale.ROOT);
        // a Code ground topic or a language named ("graphs", "python") makes it a coding question, whatever the model picked
        boolean coding = spec.widgets().stream().anyMatch(w -> w.metric().startsWith("code_")) || code(" " + lower + " ")
                || FilterValues.inQuestion(prompt, ref, true).stream().anyMatch(f -> f.dimension() == TOPIC || f.dimension() == LANGUAGE);
        List<Filter> asked = FilterValues.inQuestion(prompt, ref, coding);
        List<Filter> before = current == null ? List.of() : current.widgets().stream().flatMap(w -> w.filters().stream()).toList();
        List<WidgetSpec> out = new ArrayList<>();
        for (WidgetSpec w : spec.widgets()) {
            List<Filter> keep = new ArrayList<>();
            for (Filter f : w.filters()) {
                if (f.isRange()) {
                    if (before.contains(f)) keep.add(f);
                    continue;
                }
                List<String> named = f.values().stream().filter(v -> lower.contains(v.toLowerCase(Locale.ROOT))
                        || before.stream().anyMatch(b -> b.dimension() == f.dimension() && b.values().contains(v))).toList();
                if (!named.isEmpty()) keep.add(new Filter(f.dimension(), named, null, null));
            }
            WidgetSpec n = withFilters(w.withFilters(keep), asked);
            if (n != null && !oneSlice(n)) out.add(n);
        }
        if (out.isEmpty() && !asked.isEmpty()) return cannotNarrow(asked);
        return new DashboardSpec(spec.title(), spec.summary(), out);
    }

    /** The summary of a keyword plan that answers an exact question (not a subject's full dashboard). */
    static final String EXACT = "Built from your question.";

    /** Splits that list every group (all branches, all topics...): a "top 5" nobody asked for would cut off the weakest ones. */
    private static final Set<Dimension> COMPLETE = MetricCatalog.COMPLETE;

    /**
     * The model's plan held to the question: the period asked for ("this week" is Monday to Sunday, whatever dates the model picked),
     * no "top N" cut on a complete split unless one was asked, and never less than the exact keyword answer: a split or a list the
     * question asks for ("by difficulty", "CGPA above 8", "which companies") that the model left out is added.
     */
    private DashboardSpec guarded(DashboardSpec spec, String prompt, CollegeRef ref) {
        String p = lowered(prompt);
        spec = toBranch(trusted(spec, prompt, ref, null), BranchNames.one(prompt, ref)); // the branch asked for, never one the model made up
        if (spec.widgets().isEmpty()) {
            // nothing the model picked fits the question (another subject, or numbers that cannot be narrowed): the keyword answer
            DashboardSpec rules = sanitizer.clean(rules(prompt, ref), ref);
            return rules.widgets().isEmpty() ? spec : rules;
        }
        LocalDate[] period = periodOf(prompt);
        if (period != null) spec = withPeriod(spec, period);
        if (spec.widgets().isEmpty()) return spec; // a period none of the chosen numbers is kept by
        Integer top = topN(p);
        List<WidgetSpec> out = new ArrayList<>();
        for (WidgetSpec w : spec.widgets()) {
            boolean cut = top == null && w.limit() != null && COMPLETE.contains(w.dimension());
            out.add(cut ? w.withLimit(null) : w);
        }
        if (!timeCompare(prompt) && !broad(p)) {
            DashboardSpec exact = rules(prompt, ref);
            if (EXACT.equals(exact.summary())) {
                boolean first = true;
                for (WidgetSpec w : exact.widgets()) {
                    boolean main = first && w.dimension() == NONE; // the number the question asks for
                    first = false;
                    boolean have = w.dimension() == NONE ? out.stream().anyMatch(x -> x.metric().equals(w.metric()))
                            : out.stream().anyMatch(x -> x.dimension() == w.dimension());
                    if (have || (w.dimension() == NONE && !main) || out.size() >= SpecSanitizer.MAX_WIDGETS) continue;
                    if (main) out.add(0, w); else out.add(w);
                }
            }
        }
        return sanitizer.clean(new DashboardSpec(spec.title(), spec.summary(), out), ref);
    }

    /**
     * In a refinement the widgets the user just asked for go first, so that when the dashboard is full (at most
     * {@link SpecSanitizer#MAX_WIDGETS}) the oldest charts make room, not the new request. Order is otherwise kept.
     */
    static void newFirst(JsonNode reply, DashboardSpec current) {
        if (!(reply.path("widgets") instanceof com.fasterxml.jackson.databind.node.ArrayNode arr)) return;
        Set<String> had = new java.util.HashSet<>();
        for (WidgetSpec w : current.widgets()) had.add(w.metric() + "|" + w.dimension());
        List<JsonNode> fresh = new ArrayList<>(), old = new ArrayList<>();
        for (JsonNode w : arr) {
            String k = w.path("metric").asText("").trim().toLowerCase(Locale.ROOT) + "|" + w.path("dimension").asText("").trim().toUpperCase(Locale.ROOT);
            (had.contains(k) ? old : fresh).add(w);
        }
        arr.removeAll();
        fresh.forEach(arr::add);
        old.forEach(arr::add);
    }

    /**
     * A model answer that came out thin (it repeated a chart, or picked very few) is topped up with the keyword planner's widgets for
     * the same question: KPI tiles up to four, then charts it does not already have. A refinement is left exactly as the model made it.
     */
    private DashboardSpec filled(DashboardSpec spec, String prompt, boolean refining, CollegeRef ref) {
        if (!refining && !PERIOD.matcher(prompt).find()) spec = withoutDates(spec); // no period asked: the model must not invent one
        if (timeCompare(prompt)) spec = comparable(spec, ref);
        if (!refining) spec = guarded(spec, prompt, ref);
        else if (DateRanges.find(prompt) != null) spec = sanitizer.clean(withPeriod(spec, periodOf(prompt)), ref); // a follow-up naming dates: exactly those
        if (spec.widgets().isEmpty()) return spec;
        if (refining || spec.widgets().size() >= MIN_WIDGETS || !broad(" " + prompt.toLowerCase(Locale.ROOT) + " ")) return spec;
        List<WidgetSpec> out = new ArrayList<>(spec.widgets());
        long kpis = out.stream().filter(w -> w.type() == KPI).count();
        for (WidgetSpec w : sanitizer.clean(rules(prompt, ref), ref).widgets()) {
            if (out.size() >= SpecSanitizer.MAX_WIDGETS) break;
            boolean dup = out.stream().anyMatch(x -> x.metric().equals(w.metric()) && x.dimension() == w.dimension());
            if (dup || (w.type() == KPI && kpis >= 4)) continue;
            if (w.type() == KPI) kpis++;
            out.add(w);
        }
        return sanitizer.clean(new DashboardSpec(spec.title(), spec.summary(), out), ref);
    }

    /** Words that name a time period, in English and Hinglish. */
    static final Pattern PERIOD = Pattern.compile("\\b(20\\d{2}|years?|yearly|annual|months?|monthly|quarters?|q[1-4]|weeks?|weekly|days?|today|yesterday|"
            + "since|last|past|recent|recently|season|semester|ytd|trend|trends|over time|timeline|jan|feb|mar|apr|may|jun|jul|aug|sep|sept|oct|nov|dec|"
            + "january|february|march|april|june|july|august|september|october|november|december|saal|mahina|mahine|hafta|hafte|aaj|kal|pichhle|pichle)\\b",
            Pattern.CASE_INSENSITIVE);

    /** "vs", "compare" with a time word: "male vs female" is a comparison of groups, not of years. */
    static boolean timeCompare(String prompt) {
        String t = DateRanges.strip(prompt); // "offers between 1 Jan 2026 and 31 Oct 2026" names a period, not two years to compare
        return COMPARE.matcher(t).find() && TIME_WORDS.matcher(t).find();
    }

    private static final Pattern TIME_WORDS = Pattern.compile("\\b(20\\d{2}|years?|yearly|batch(es)?|saal|sal|growth|grew|improve\\w*|badha|ghata|month(s|ly)?|quarter\\w*|season|yoy)\\b",
            Pattern.CASE_INSENSITIVE);

    /** Questions that compare years ("vs last year", "pichhle saal se", "growth"). */
    static final Pattern COMPARE = Pattern.compile("\\b(vs\\.?|versus|compare|compared|comparison|last year|previous year|year on year|"
            + "year-on-year|yoy|growth|grew|improve|improved|pichhle saal|pichle saal|pichhla saal|pichla saal|se compare|badha|ghata)\\b",
            Pattern.CASE_INSENSITIVE);

    /**
     * For a comparison question, KPI tiles without a batch or a period get one, so each tile can show its change: this year's
     * graduating batch (compared with the one before) for student-based numbers, else this calendar year so far (compared with the same months last year).
     */
    private DashboardSpec comparable(DashboardSpec spec, CollegeRef ref) {
        // "this year" in placements is the batch graduating this year (or the last one that already graduated), not a batch still
        // being placed; it is compared only when the batch before it exists
        int year = LocalDate.now().getYear();
        Integer latest = ref.batches().stream().filter(b -> b <= year).max(Integer::compare).filter(b -> ref.batches().contains(b - 1)).orElse(null);
        LocalDate yearStart = LocalDate.now().withDayOfYear(1);
        List<WidgetSpec> kpis = new ArrayList<>(), charts = new ArrayList<>();
        for (WidgetSpec w : spec.widgets()) {
            if (w.type() != KPI) { charts.add(w); continue; }
            MetricCatalog.Def d = catalog.find(w.metric()).orElse(null);
            Integer b = w.batchYear();
            if (b != null && !ref.batches().contains(b - 1) && ref.batches().contains(b + 1)) {
                // "2026 vs 2027" with no 2025: show 2027 so the tile can be compared with 2026
                kpis.add(w.withBatch(b + 1));
            } else if (b != null || w.from() != null) {
                kpis.add(w);
            } else if (d != null && d.dateCol() != null) {
                kpis.add(w.withBatch(null).withDates(yearStart, null));
            } else if (d != null && d.batchCol() != null && latest != null) {
                kpis.add(w.withBatch(latest).withDates(null, null));
            } else {
                kpis.add(w);
            }
        }
        // side by side: when no chart compares batches yet, add one for each of the first KPI metrics that can be split by batch,
        // right after the tiles so a full dashboard keeps them
        List<WidgetSpec> sideBySide = new ArrayList<>();
        boolean hasBatchChart = charts.stream().anyMatch(w -> w.dimension() == BATCH);
        if (!hasBatchChart && ref.batches().size() >= 2) {
            for (WidgetSpec k : kpis) {
                if (sideBySide.size() >= 3) break;
                MetricCatalog.Def d = catalog.find(k.metric()).orElse(null);
                if (d == null || !catalog.dimensions(d).contains(BATCH) || sideBySide.stream().anyMatch(x -> x.metric().equals(k.metric()))) continue;
                sideBySide.add(new WidgetSpec(null, d.label() + " by batch", BAR, d.key(), BATCH, null, k.branchCode(), null, null, null, "md")
                        .withFilters(k.filters()));
            }
        }
        List<WidgetSpec> out = new ArrayList<>(kpis);
        out.addAll(sideBySide);
        out.addAll(charts);
        return sanitizer.clean(new DashboardSpec(spec.title(), spec.summary(), out), ref);
    }

    private static DashboardSpec withoutDates(DashboardSpec spec) {
        return new DashboardSpec(spec.title(), spec.summary(), spec.widgets().stream().map(w -> w.withDates(null, null)).toList());
    }

    private String write(DashboardSpec s) {
        try {
            return json.writeValueAsString(s);
        } catch (Exception e) {
            return "";
        }
    }

    private Optional<DashboardSpec> read(String s) {
        try {
            return Optional.of(json.readValue(s, DashboardSpec.class));
        } catch (Exception e) {
            return Optional.empty();
        }
    }

    // ------------------------------------------------------------------ AI prompt

    private String systemPrompt(CollegeRef ref) {
        StringBuilder metrics = new StringBuilder();
        for (MetricInfo m : catalog.infos()) {
            List<Dimension> filters = catalog.find(m.key()).map(catalog::filterDimensions).orElse(List.of());
            metrics.append("- ").append(m.key()).append(" (").append(m.unit().name().toLowerCase(Locale.ROOT)).append("): ").append(m.description())
                    .append(". dimensions: ").append(m.dimensions()).append(filters.isEmpty() ? "" : ". filters: " + filters).append('\n');
        }
        StringBuilder branches = new StringBuilder();
        for (String code : ref.branches()) {
            String name = ref.branchNames().getOrDefault(code, "");
            branches.append(branches.length() == 0 ? "" : ", ").append(code).append(name.isBlank() || name.equalsIgnoreCase(code) ? "" : " (" + name + ")");
        }
        List<String> companies = ref.companies().size() > 80 ? ref.companies().subList(0, 80) : ref.companies();
        return """
                You design dashboards for the leadership (principal, director, management) of an Indian college, on the
                ProveYu campus placement platform. Answer with ONE JSON object only, no prose:
                {"title": string, "summary": string,
                 "widgets": [{"title": string, "type": "KPI|BAR|COLUMN|LINE|AREA|DONUT|TABLE", "metric": string, "dimension": string,
                              "batchYear": number|null, "branchCode": string|null, "from": "YYYY-MM-DD"|null, "to": "YYYY-MM-DD"|null,
                              "limit": number|null, "size": "sm|md|lg",
                              "filters": [{"dimension": "COMPANY|GENDER|DIFFICULTY|TOPIC|TIER|LANGUAGE|TYPE|BACKLOG|BRANCH", "values": [string]}
                                          | {"dimension": "CGPA_BAND|CTC_BAND|TENTH_BAND|TWELFTH_BAND", "min": number|null, "max": number|null}] | null}]}

                Metrics you may use (use the key exactly; use only a dimension listed for that metric):
                %s
                Rules:
                - Answer exactly what is asked: no more, no less.
                  * A direct question (one number, "how many", "which", "highest", "top N", one split such as "branch wise") gets 1 to 3
                    widgets: the KPI that answers it (dimension NONE, size sm), plus the split or ranking only when the question asks for
                    one, plus at most one KPI that gives the answer its context (e.g. placement rate next to placed students).
                  * A broad question ("overview", "summary", "report", "how is placement going", "tell me about the 2026 batch") gets
                    4 KPIs that answer it at a glance (the most important first) and 3 to 6 charts on that same subject.
                  * Never add metrics about another subject (no placement charts for a question about tests, coding or interviews).
                - "top N" / "top five": limit N on the ranking chart. "which company / branch / topic ..." is a ranking chart by that dimension.
                - LINE or AREA only with dimension MONTH (trends). DONUT only for count metrics over a few categories (STATUS, TYPE, CTC_BAND, DIFFICULTY, TIER, LANGUAGE),
                  never for rates, averages or the funnel.
                  BAR for rankings (COMPANY, BRANCH, TEST, JOB, ANNOUNCEMENT, TOPIC); size lg for wide charts, md otherwise. TABLE when the user asks
                  for a list; names of students only with dimension STUDENT (unplaced_list, or code_problems_solved for top coders), type TABLE, and only when asked for names, a list or top students.
                - Campus examination questions (exam cycles, papers, registrations, roll call and attendance, seats and labs, duties, results and
                  scores, exam notices and staff messages, subjects, sections, class teachers, electives, programmes) use the exam_* metrics and
                  programmes / programme_course_years / students_by_programme. Exam metrics counted over students take a batchYear, the others a
                  date range (a calendar year); exam_staff, exam_subjects, exam_labs, exam_lab_capacity and the programmes have no year. There is no pass
                  mark in the data: never invent a pass rate (use exam_avg_score). CYCLE = an exam cycle, SUBJECT, LAB, SECTION, SEMESTER, ROLE
                  (staff role), PROGRAMME, NOTICE are splits: BAR (DONUT for ROLE and SEMESTER counts).
                - A MONTH chart covers at most the last 24 months; leave from/to empty unless the user names a period.
                - Filters only when the user asks: batchYear is the graduating year the user names (use it even when it is not one of %s: the system then shows no data),
                  branchCode one of the college's branches: %s (people say a branch by its name or another college's code: use the code above
                  whose name fits; if the college has no such branch, leave branchCode empty and say so in summary).
                - "filters" narrow a widget to some rows, and only when the question names them: one recruiter or a few ("TCS offers",
                  "Infosys vs Wipro"), one gender ("girls placed"), levels ("hard problems"), coding topics ("graphs"), languages
                  ("python submissions"), tiers ("dream companies"), a CGPA cut-off ("CGPA above 7.5" = CGPA_BAND min 7.5; on a 10-point scale),
                  a package cut-off ("offers above 10 LPA" = CTC_BAND min 10, in LPA), class 10 / 12 marks ("12th above 80%%" = TWELFTH_BAND
                  min 80), backlogs ("students with backlogs" = BACKLOG With backlogs), drive / offer type ("internship offers" = TYPE INTERNSHIP),
                  two or more branches compared ("<branch A> vs <branch B>" = BRANCH [their codes] plus a chart by BRANCH; one branch is branchCode instead).
                  Use a filter only on a metric that lists it. A split asked for ("gender wise", "by difficulty") is a dimension, not a filter.
                  Values as the college stores them: recruiters %s; tiers %s; topics %s; GENDER Male|Female|Other|Not given;
                  DIFFICULTY Easy|Medium|Hard; LANGUAGE cpp|python|java|javascript; BACKLOG With backlogs|No backlogs;
                  TYPE ON_CAMPUS|OFF_CAMPUS|POOL|INTERNSHIP|PPO|DIRECT (DIRECT: an offer recorded without a drive; full-time = every type but INTERNSHIP).
                  A recruiter not on that list: use the name as written.
                  Dates relative to today, %s: "this month" = its first to last day, "last month", "this week", "last 30 days" as from/to on numbers that have dates.
                  Dates the user names ("between 1 Jan 2026 and 31 Oct 2026", "15/09/2026 to 30/11/2026", day first) are from/to; the year
                  inside a date is never a batchYear (batchYear only when the user says the batch, e.g. "batch 2027", "2027 batch").
                - Short business titles (max 6 words), no metric keys in titles. A title must say exactly what the metric and
                  dimension show (e.g. companies by STATUS is "Recruiters by MoU status", not "Top recruiters"). summary: one sentence on what the dashboard shows.
                - Never use the same metric with the same dimension and filters twice. One widget shows one metric: never title it as a
                  comparison of two metrics ("X vs Y").
                - Year on year: a KPI with batchYear (or a date range of up to a year) automatically shows the change against the previous
                  batch (or the same period last year). For "this year vs last year" use such KPIs plus charts by BATCH (side by side).
                - Greetings, questions that are not about this college's placements, students, drives, tests, interviews, Code ground
                  practice or its campus examinations (exam cycles, papers, roll call, seating, results, notices, staff, programmes), questions about one named student, or requests for other colleges' data: {"title": "", "summary": one polite sentence
                  saying what this portal can answer, "widgets": []}.
                - If something cannot be answered with these metrics, build the closest useful widgets and say what is missing in summary.
                - When a current dashboard is given, change it as asked and keep the rest. At most 12 widgets: when adding to a full
                  dashboard, drop the charts least related to the request.
                """.formatted(metrics, ref.batches(), branches.length() == 0 ? "none recorded" : branches, companies.isEmpty() ? "none recorded" : companies,
                ref.tiers().isEmpty() ? "none recorded" : ref.tiers(), ref.topics(), LocalDate.now());
    }

    private String userPrompt(String prompt, DashboardSpec current) {
        if (current == null || current.widgets() == null || current.widgets().isEmpty()) return prompt;
        try {
            return "Current dashboard:\n" + json.writeValueAsString(current) + "\n\nChange request: " + prompt;
        } catch (Exception e) {
            return prompt;
        }
    }

    // ------------------------------------------------------------------ keyword planner (no AI)

    /** What the portal answers, said when a question is about something else. */
    static final String OFF_TOPIC = "I can answer questions about your college's placements, packages, recruiters, drives, students, mock tests, "
            + "AI interviews and Code ground practice. Try one of the suggested questions.";
    static final String ONE_STUDENT = "This portal shows numbers for the whole college. To see one student's record, open the student in the placement "
            + "portal; here you can ask for a list, e.g. \"unplaced students list\" or \"top coders\".";
    static final String NAAC_NOTE = "Placement outcomes of the last batches side by side. The full NIRF / NAAC table (each placed student's best offer, "
            + "median package by branch) is on the Benchmark page.";

    private static final Pattern YEAR = Pattern.compile("\\b(20\\d{2})\\b");

    /** The keyword plan for a question, narrowed to the filters it names ("TCS", "girls", "hard problems", "CGPA above 7.5"). */
    DashboardSpec rules(String prompt, CollegeRef ref) {
        DashboardSpec spec = plainRules(prompt, ref);
        if (spec.widgets().isEmpty()) return spec;
        spec = toBranch(spec, BranchNames.one(prompt, ref));
        if (spec.widgets().isEmpty()) return spec;
        boolean coding = code(" " + prompt.toLowerCase(Locale.ROOT) + " ") || spec.widgets().stream().anyMatch(w -> w.metric().startsWith("code_"));
        return filtered(spec, FilterValues.inQuestion(prompt, ref, coding));
    }

    /**
     * Every widget limited to the branch the question names (or to none when it names none). A number that cannot be counted per
     * branch (drives, recruiters, interviews) leaves a branch question: it would be the whole college's under the branch's name.
     */
    DashboardSpec toBranch(DashboardSpec spec, String branch) {
        List<WidgetSpec> out = new ArrayList<>();
        for (WidgetSpec w : spec.widgets()) {
            MetricCatalog.Def d = catalog.find(w.metric()).orElse(null);
            if (d == null) continue;
            if (branch == null) { out.add(w.withBranch(null)); continue; }
            boolean perBranch = d.branchCol() != null || catalog.isFunnel(d);
            if (perBranch && w.dimension() != BRANCH) out.add(w.withBranch(branch)); // (a chart by branch of one branch is one bar)
        }
        if (out.isEmpty() && branch != null) {
            return new DashboardSpec("", "These numbers are kept for the whole college, not per branch. Ask without the branch, or ask about its "
                    + "placements, offers, applications, tests or coding practice.", List.of());
        }
        return new DashboardSpec(spec.title(), spec.summary(), out);
    }

    /**
     * Every widget narrowed to the filters asked for. A widget whose metric cannot apply one is left out, never shown as a total under
     * a filtered question; when nothing is left, the answer says what cannot be narrowed. Several values of one split ("TCS vs Infosys",
     * "graphs and trees") also get a chart comparing them.
     */
    DashboardSpec filtered(DashboardSpec spec, List<Filter> asked) {
        if (asked.isEmpty()) return spec;
        List<WidgetSpec> out = new ArrayList<>();
        for (WidgetSpec w : spec.widgets()) {
            WidgetSpec n = withFilters(w, asked);
            if (n != null && !oneSlice(n)) out.add(n);
        }
        if (out.isEmpty()) return cannotNarrow(asked);
        String title = SpecSanitizer.withFilterNames(spec.title() == null ? "" : spec.title(), asked); // "Offers · batch 2026 · Tata Consultancy Services"
        for (Filter f : asked) {
            if (f.isRange() || f.values().size() < 2 || out.stream().anyMatch(x -> x.dimension() == f.dimension())) continue;
            WidgetSpec first = out.stream().filter(x -> x.type() == KPI).findFirst().orElse(null);
            MetricCatalog.Def d = first == null ? null : catalog.find(first.metric()).orElse(null);
            if (d != null && catalog.dimensions(d).contains(f.dimension())) {
                out.add(withFilters(rankingChart(d, f.dimension(), first.batchYear(), first.branchCode(), null), asked).withDates(first.from(), first.to()));
            }
        }
        return new DashboardSpec(title, spec.summary(), out);
    }

    /** Things a question may ask to count by that no record in the portal holds, with how to say them. */
    private static final List<Map.Entry<Pattern, String>> UNTRACKED = List.of(
            Map.entry(Pattern.compile("\\b(cit(y|ies)|city[- ]?wise|home ?town|native place|district|state[- ]?wise|each state|which state|from (each|which) (city|state))\\b"),
                    "Students' home city or state"),
            Map.entry(Pattern.compile("\\b(product[- ]?based|service[- ]?based|product compan\\w*|service compan\\w*|product vs\\.? service|mncs? vs|startups? vs|vs\\.? startups?)\\b"),
                    "The kind of company (product, service, MNC or startup)"),
            Map.entry(Pattern.compile("\\battendance\\b"), "Attendance"),
            Map.entry(Pattern.compile("\\b(fees?|fee payment|scholarships?)\\b"), "Fees and scholarships"),
            Map.entry(Pattern.compile("\\b(hostel|faculty|professors?|teachers?)\\b"), "Hostel and faculty data"),
            Map.entry(Pattern.compile("\\b(alumni)\\b"), "Alumni"),
            Map.entry(Pattern.compile("\\b(salary hike|package hike|increment|appraisal)\\b"), "Salary hikes after joining"),
            Map.entry(Pattern.compile("\\b(caste|reservation|obc|sc/st|religion)\\b"), "Caste, category or religion"));

    /** What the question asks to count that the portal does not record, or null. */
    static String untracked(String prompt) {
        String p = prompt == null ? "" : prompt.toLowerCase(Locale.ROOT);
        boolean exam = exams(" " + p + " "); // the examination portal records attendance (roll call) and its staff: those are not "untracked" there
        for (Map.Entry<Pattern, String> e : UNTRACKED) {
            if (exam && (e.getValue().equals("Attendance") || e.getValue().equals("Hostel and faculty data"))) continue;
            if (e.getKey().matcher(p).find()) return e.getValue();
        }
        return null;
    }

    static String untrackedReply(String what) {
        return what + " is not recorded in the portal, so it cannot be counted. You can ask about placements, packages, recruiters, branches, batches, "
                + "CGPA, 10th / 12th marks, backlogs, internships, drives, tests, AI interviews, Code ground practice and campus examinations.";
    }

    /** "ZZZ branch", "branch ZZZ": a capitalised code written next to the word branch that is none of the college's branches (never answered with a total). */
    private static final Pattern BRANCH_CODE = Pattern.compile("\\b([A-Z][A-Z&]{1,5})\\s+(?:branch|department|dept|stream)\\b|\\b(?:branch|department|dept|stream)\\s+(?:of\\s+)?([A-Z][A-Z&]{1,5})\\b");
    private static final Set<String> NOT_BRANCH_CODES = Set.of("AI", "CXO", "TPO", "NOC", "CTC", "LPA", "CGPA", "ALL", "AND", "THE", "FOR", "VS", "MOU", "DB", "NAAC", "NIRF", "NBA");

    static String unknownBranch(String prompt, CollegeRef ref) {
        if (prompt == null) return null;
        Matcher m = BRANCH_CODE.matcher(prompt);
        while (m.find()) {
            String code = m.group(1) != null ? m.group(1) : m.group(2);
            if (NOT_BRANCH_CODES.contains(code) || BranchNames.find(code, ref) != null) continue;
            if (ref.branches().stream().anyMatch(b -> b.equalsIgnoreCase(code))) continue;
            return code;
        }
        return null;
    }

    static String noSuchBranch(String kind, CollegeRef ref) {
        List<String> on = ref.branches().stream().map(c -> {
            String n = ref.branchNames().getOrDefault(c, "");
            return n.isBlank() || n.equalsIgnoreCase(c) ? c : c + " (" + n + ")";
        }).toList();
        return "There is no " + kind + " branch in your college's records. Branches on record: "
                + (on.isEmpty() ? "none yet (add them in the placement portal)" : String.join(", ", on)) + ".";
    }

    /** A chart split by the very thing it is filtered to one value of ("super dream offers by tier"): one bar, nothing to compare. */
    private static boolean oneSlice(WidgetSpec w) {
        Filter f = w.filter(w.dimension());
        return f != null && !f.isRange() && f.values().size() == 1;
    }

    /** A reply (no dashboard) for filters none of the asked numbers can apply ("drives of girls"). */
    private static DashboardSpec cannotNarrow(List<Filter> asked) {
        return new DashboardSpec("", "These numbers cannot be narrowed to " + String.join(", ", asked.stream().map(Filter::describe).toList())
                + ". Ask without it, or ask about placements, offers, applications or students, which can be.", List.of());
    }

    /** The widget with these filters added (on top of its own), or null when its metric cannot apply one of them. */
    WidgetSpec withFilters(WidgetSpec w, List<Filter> add) {
        MetricCatalog.Def d = catalog.find(w.metric()).orElse(null);
        if (d == null) return null;
        Map<Dimension, Filter> all = new java.util.LinkedHashMap<>();
        for (Filter f : w.filters()) all.put(f.dimension(), f);
        for (Filter f : add) {
            if (!catalog.filterable(d, f)) return null;
            all.put(f.dimension(), f); // what was just asked replaces an older filter on the same split
        }
        return w.withFilters(new ArrayList<>(all.values()));
    }

    private DashboardSpec plainRules(String prompt, CollegeRef ref) {
        String p = lowered(prompt);
        if (oneStudent(prompt)) return new DashboardSpec("", ONE_STUDENT, List.of());
        Integer batch = timeCompare(prompt) ? latestBatch(p, ref) : batch(p, ref);
        String branch = BranchNames.one(prompt, ref);
        Integer top = topN(p);
        LocalDate[] period = periodOf(prompt);
        Set<String> topics = topics(p);
        // a Code ground topic named ("graphs", "dynamic programming") makes it a coding question: "accept rate" is then the coding one
        if (!topics.contains("code") && FilterValues.inQuestion(prompt, ref, true).stream().anyMatch(f -> f.dimension() == TOPIC)) {
            topics.add("code");
            topics.removeAll(List.of("acceptance", "selection"));
        }
        String primary = primary(topics);
        // a year, a branch or a comparison is about this college's numbers too: "compare 2025 and 2026", "this year vs last year"
        boolean onTopic = !topics.isEmpty() || more(p) || branchScorecard(p) || batch != null || branch != null || YEAR.matcher(p).find() || timeCompare(prompt)
                || has(p, "placement", "placed", "student", "offer", "college", "batch", "overview", "summary", "dashboard", "performance", "report",
                "kpi", "progress", "status", "naukri", "job", "data", "numbers", "season", "year", "saal", "compare", "comparison", " vs ", "versus",
                "sab kuch", "everything", "show all", "sab dikhao", "pura data", "all data");
        if (!onTopic) return new DashboardSpec("", OFF_TOPIC, List.of());
        if (has(p, "naac", "nirf", " nba ", "accreditation")) return withPeriod(naac(ref, branch), period);

        if (branchScorecard(p)) {
            return withPeriod(new DashboardSpec("Branch scorecard" + scope(batch, null), EXACT, List.of(
                    chart("Placement rate by branch", BAR, "placement_rate", BRANCH, batch, null, "md"),
                    chart("Unplaced students by branch", BAR, "unplaced_students", BRANCH, batch, null, "md"),
                    chart("Offers by branch", BAR, "offers", BRANCH, batch, null, "md"),
                    chart("Average CTC by branch", BAR, "avg_ctc", BRANCH, batch, null, "md"),
                    chart("Average CGPA by branch", BAR, "avg_cgpa", BRANCH, batch, null, "md"),
                    chart("Students at risk by branch", BAR, "at_risk_students", BRANCH, batch, null, "md"))), period);
        }
        List<WidgetSpec> exact = exact(p, topics, batch, branch, top);
        if (!exact.isEmpty() && (!broad(p) || more(p))) {
            return withPeriod(new DashboardSpec(title(topics, exact) + scope(batch, branch), EXACT, exact), period);
        }

        List<WidgetSpec> w = new ArrayList<>();
        // KPIs
        if (topics.contains("newPlaced")) {
            w.add(kpi("Students placed", "new_placements", batch, branch));
            w.add(kpi("Placement rate", "placement_rate", batch, branch));
            w.add(kpi("Offers", "offers", batch, branch));
            w.add(kpi("Unplaced students", "unplaced_students", batch, branch));
        } else if (topics.contains("multiOffer")) {
            w.add(kpi("Students with several offers", "multi_offer_students", batch, branch));
            w.add(kpi("Placed", "placed_students", batch, branch));
            w.add(kpi("Offers", "offers", batch, branch));
            w.add(kpi("Placement rate", "placement_rate", batch, branch));
        } else if (topics.contains("noApply")) {
            w.add(kpi("Students who never applied", "zero_application_students", batch, branch));
            w.add(kpi("Unplaced students", "unplaced_students", batch, branch));
            w.add(kpi("Applications", "applications", batch, branch));
            w.add(kpi("Students", "students_total", batch, branch));
        } else if (topics.contains("documents")) {
            w.add(kpi("Student documents", "student_documents", batch, branch));
            w.add(kpi("Students", "students_total", batch, branch));
        } else if (topics.contains("code")) {
            w.add(kpi("Students practising code", "code_active_coders", batch, branch));
            w.add(kpi("Code submissions", "code_submissions", batch, branch));
            w.add(kpi("Accepted rate", "code_accept_rate", batch, branch));
            w.add(kpi("Code problems solved", "code_problems_solved", batch, branch));
        } else if (topics.contains("cgpa")) {
            w.add(kpi("Average CGPA", "avg_cgpa", batch, branch));
            w.add(kpi("Students", "students_total", batch, branch));
            w.add(kpi("Placed", "placed_students", batch, branch));
            w.add(kpi("Placement rate", "placement_rate", batch, branch));
        } else if (topics.contains("gender")) {
            w.add(kpi("Students", "students_total", batch, branch));
            w.add(kpi("Placed", "placed_students", batch, branch));
            w.add(kpi("Placement rate", "placement_rate", batch, branch));
            w.add(kpi("Average CTC", "avg_ctc", batch, branch));
        } else if (topics.contains("drive") && topics.size() == 1) {
            w.add(kpi("Placement drives", "drives", null, null));
            w.add(kpi("Package on offer", "avg_drive_ctc", null, null));
            w.add(kpi("Applications", "applications", batch, branch));
            w.add(kpi("Selection rate", "selection_rate", batch, branch));
        } else if (topics.contains("exams")) {
            w.add(kpi("Exam papers", "exam_papers", null, null));
            w.add(kpi("Exam registrations", "exam_registrations", batch, branch));
            w.add(kpi("Exam attendance rate", "exam_attendance_rate", batch, branch));
            w.add(kpi("Average exam score", "exam_avg_score", batch, branch));
        } else if (topics.contains("proctoring")) {
            w.add(kpi("Proctoring flags", "proctoring_flags", batch, branch));
            w.add(kpi("Flagged attempts", "flagged_attempts", batch, branch));
            w.add(kpi("Test attempts", "mock_test_attempts", batch, branch));
        } else if (topics.contains("ctc")) {
            w.add(kpi("Average CTC", "avg_ctc", batch, branch));
            w.add(kpi("Highest CTC", "highest_ctc", batch, branch));
            w.add(kpi("Median CTC", "median_ctc", batch, branch));
            w.add(kpi("Lowest CTC", "lowest_ctc", batch, branch));
        } else if (topics.contains("tests")) {
            w.add(kpi("Test attempts", "mock_test_attempts", batch, branch));
            w.add(kpi("Average score", "mock_test_avg_score", batch, branch));
            w.add(kpi("Students", "students_total", batch, branch));
        } else if (topics.contains("ai")) {
            w.add(kpi("AI interviews", "ai_interviews", batch, branch));
            w.add(kpi("Average AI score", "ai_interview_score", batch, branch));
            w.add(kpi("Students", "students_total", batch, branch));
        } else if (topics.contains("rounds")) {
            w.add(kpi("Round pass rate", "round_pass_rate", batch, branch));
            w.add(kpi("Round results", "round_results", batch, branch));
            w.add(kpi("Selection rate", "selection_rate", batch, branch));
            w.add(kpi("Applications", "applications", batch, branch));
        } else if (topics.contains("acceptance")) {
            w.add(kpi("Offer acceptance rate", "offer_acceptance_rate", batch, branch));
            w.add(kpi("Offers", "offers", batch, branch));
            w.add(kpi("Placed", "placed_students", batch, branch));
            w.add(kpi("Placement rate", "placement_rate", batch, branch));
        } else if (topics.contains("announcements")) {
            w.add(kpi("Announcements sent", "announcements", null, null));
            w.add(kpi("Read rate", "announcement_read_rate", batch, branch));
            w.add(kpi("Students", "students_total", batch, branch));
        } else if (topics.contains("unplaced")) {
            w.add(kpi("Unplaced students", "unplaced_students", batch, branch));
            w.add(kpi("Placed", "placed_students", batch, branch));
            w.add(kpi("Placement rate", "placement_rate", batch, branch));
            w.add(kpi("Students", "students_total", batch, branch));
        } else if (topics.contains("selection")) {
            w.add(kpi("Selection rate", "selection_rate", batch, branch));
            w.add(kpi("Applications", "applications", batch, branch));
            w.add(kpi("Offers", "offers", batch, branch));
            w.add(kpi("Placement rate", "placement_rate", batch, branch));
        } else if (topics.contains("company") && topics.size() == 1) {
            w.add(kpi("Offers", "offers", batch, branch));
            w.add(kpi("Companies that hired", "companies_hired", batch, branch));
            w.add(kpi("Placed", "placed_students", batch, branch));
            w.add(kpi("Average CTC", "avg_ctc", batch, branch));
        } else if (topics.contains("partners")) {
            w.add(kpi("Companies", "companies", null, null));
            w.add(kpi("Companies that hired", "companies_hired", batch, branch));
            w.add(kpi("Drives", "drives", null, null));
            w.add(kpi("Offers", "offers", batch, branch));
            w.add(kpi("Average CTC", "avg_ctc", batch, branch));
        } else {
            w.add(kpi("Students", "students_total", batch, branch));
            w.add(kpi("Placed", "placed_students", batch, branch));
            w.add(kpi("Placement rate", "placement_rate", batch, branch));
            w.add(kpi("Average CTC", "avg_ctc", batch, branch));
        }

        // charts
        if (topics.contains("code")) {
            w.add(chart("Code submissions per month", AREA, "code_submissions", MONTH, batch, branch, "lg"));
            w.add(chart("Submissions by language", DONUT, "code_submissions", LANGUAGE, batch, branch, "md"));
            w.add(chart("Students practising by branch", BAR, "code_active_coders", BRANCH, batch, branch, "md"));
            w.add(chart("Problems solved by branch", BAR, "code_problems_solved", BRANCH, batch, branch, "md"));
            w.add(chart("Accepted rate by branch", BAR, "code_accept_rate", BRANCH, batch, branch, "md"));
        }
        if (topics.contains("newPlaced")) {
            w.add(chart("Students placed per month", COLUMN, "new_placements", MONTH, batch, branch, "lg"));
            w.add(chart("Students placed by branch", BAR, "new_placements", BRANCH, batch, branch, "md"));
        }
        if (topics.contains("multiOffer")) w.add(chart("Students with several offers by branch", BAR, "multi_offer_students", BRANCH, batch, branch, "md"));
        if (topics.contains("noApply")) {
            w.add(chart("Never applied by branch", BAR, "zero_application_students", BRANCH, batch, branch, "md"));
            w.add(chart("Never applied by CGPA band", COLUMN, "zero_application_students", CGPA_BAND, batch, branch, "md"));
        }
        if (topics.contains("documents")) {
            w.add(chart("Documents by status", DONUT, "student_documents", STATUS, batch, branch, "md"));
            w.add(chart("Documents by type", BAR, "student_documents", TYPE, batch, branch, "md"));
        }
        if (topics.contains("cgpa")) {
            w.add(chart("Placement rate by CGPA band", COLUMN, "placement_rate", CGPA_BAND, batch, branch, "md"));
            w.add(chart("Average CGPA by branch", BAR, "avg_cgpa", BRANCH, batch, branch, "md"));
            w.add(chart("Average CGPA by batch", COLUMN, "avg_cgpa", BATCH, null, branch, "md"));
        }
        if (topics.contains("gender")) {
            w.add(chart("Students by gender", DONUT, "students_total", GENDER, batch, branch, "md"));
            w.add(chart("Placement rate by gender", BAR, "placement_rate", GENDER, batch, branch, "md"));
            w.add(chart("Average CTC by gender", BAR, "avg_ctc", GENDER, batch, branch, "md"));
        }
        if (topics.contains("ctc")) {
            w.add(chart("Offers by package", DONUT, "offers_by_ctc", CTC_BAND, batch, branch, "md"));
            w.add(chart("Average CTC by branch", BAR, "avg_ctc", BRANCH, batch, branch, "md"));
            w.add(chart("Highest CTC by company", BAR, "highest_ctc", COMPANY, batch, branch, "lg"));
        }
        if (topics.contains("branch") && primary == null) {
            w.add(chart("Placement rate by branch", BAR, "placement_rate", BRANCH, batch, branch, "md"));
            w.add(chart("Unplaced students by branch", BAR, "unplaced_students", BRANCH, batch, branch, "md"));
            w.add(chart("Placed students by branch", BAR, "placed_students", BRANCH, batch, branch, "md"));
            w.add(chart("Average CTC by branch", BAR, "avg_ctc", BRANCH, batch, branch, "md"));
        }
        if (topics.contains("company") && (primary == null || primary.equals("ctc"))) {
            w.add(chart("Top recruiters by offers", BAR, "offers", COMPANY, batch, branch, "lg"));
            w.add(chart("Highest CTC by company", BAR, "highest_ctc", COMPANY, batch, branch, "md"));
            w.add(chart("Selection rate by company", BAR, "selection_rate", COMPANY, batch, branch, "md"));
        }
        if (topics.contains("trend") && primary == null) w.add(chart("Offers per month", AREA, "offers", MONTH, batch, branch, "lg"));
        if (topics.contains("drive")) {
            w.add(chart("Drives by status", DONUT, "drives", STATUS, null, null, "md"));
            w.add(chart("Drives per month", COLUMN, "drives", MONTH, null, null, "md"));
        }
        if (topics.contains("funnel")) {
            w.add(chart("Placement funnel", BAR, "placement_funnel", STAGE, batch, branch, "md"));
            w.add(chart("Applications by status", DONUT, "applications", STATUS, batch, branch, "md"));
        }
        if (topics.contains("tests")) {
            w.add(chart("Test attempts per month", LINE, "mock_test_attempts", MONTH, batch, branch, "md"));
            w.add(chart("Average score by test", BAR, "mock_test_avg_score", TEST, batch, branch, "md"));
            w.add(chart("Average score by branch", BAR, "mock_test_avg_score", BRANCH, batch, branch, "lg"));
        }
        if (topics.contains("ai")) {
            w.add(chart("AI interviews per month", AREA, "ai_interviews", MONTH, batch, branch, "md"));
            w.add(chart("AI score by level", BAR, "ai_interview_score", DIFFICULTY, batch, branch, "md"));
        }
        if (topics.contains("interviews")) w.add(chart("Interviews by status", DONUT, "interviews", STATUS, null, null, "md"));
        if (topics.contains("unplaced")) w.add(chart("Unplaced students by branch", BAR, "unplaced_students", BRANCH, batch, branch, "md"));
        if (topics.contains("unplacedList")) w.add(chart("Unplaced students", TABLE, "unplaced_list", STUDENT, batch, branch, "lg"));
        if (topics.contains("rounds")) {
            w.add(chart("Pass rate by round", BAR, "round_pass_rate", ROUND, batch, branch, "md"));
            w.add(chart("Round results", DONUT, "round_results", STATUS, batch, branch, "md"));
            w.add(chart("Pass rate by company", BAR, "round_pass_rate", COMPANY, batch, branch, "lg"));
        }
        if (topics.contains("acceptance")) {
            w.add(chart("Acceptance rate by company", BAR, "offer_acceptance_rate", COMPANY, batch, branch, "md"));
            w.add(chart("Offers accepted, declined or open", DONUT, "offer_decisions", STATUS, batch, branch, "md"));
        }
        if (topics.contains("announcements")) {
            w.add(chart("Read rate by announcement", BAR, "announcement_read_rate", ANNOUNCEMENT, batch, branch, "lg"));
            w.add(chart("Read rate by branch", BAR, "announcement_read_rate", BRANCH, batch, branch, "md"));
            w.add(chart("Announcements per month", COLUMN, "announcements", MONTH, null, null, "md"));
        }
        if (topics.contains("exams")) {
            w.add(chart("Exam papers by status", DONUT, "exam_papers", STATUS, null, null, "md"));
            w.add(chart("Exam papers by cycle", BAR, "exam_papers", CYCLE, null, null, "md"));
            w.add(chart("Average exam score by subject", BAR, "exam_avg_score", SUBJECT, batch, branch, "lg"));
            w.add(chart("Exam attendance rate by branch", BAR, "exam_attendance_rate", BRANCH, batch, branch, "md"));
            w.add(chart("Exam appearance rate by subject", BAR, "exam_appearance_rate", SUBJECT, batch, branch, "md"));
            w.add(chart("Marks locked rate by cycle", BAR, "exam_marks_locked_rate", CYCLE, null, null, "md"));
        }
        if (topics.contains("proctoring")) {
            w.add(chart("Flags by type", DONUT, "proctoring_flags", TYPE, batch, branch, "md"));
            w.add(chart("Flags by test", BAR, "proctoring_flags", TEST, batch, branch, "md"));
            w.add(chart("Flagged attempts by branch", BAR, "flagged_attempts", BRANCH, batch, branch, "lg"));
        }
        if (topics.contains("selection")) {
            w.add(chart("Selection rate by company", BAR, "selection_rate", COMPANY, batch, branch, "lg"));
            w.add(chart("Selection rate by branch", BAR, "selection_rate", BRANCH, batch, branch, "md"));
        }
        if (topics.contains("partners")) w.add(chart("Recruiters by MoU status", DONUT, "companies", STATUS, null, null, "md"));
        if (topics.contains("offcampus")) {
            w.add(chart("Off-campus applications", DONUT, "offcampus_applications", STATUS, batch, branch, "md"));
            w.add(chart("Applications by job", BAR, "offcampus_applications", JOB, batch, branch, "md"));
        }

        if (w.size() <= 5 && primary == null) { // a general placement question: the full placement overview
            w.add(chart("Offers per month", AREA, "offers", MONTH, batch, branch, "lg"));
            w.add(chart("Placement rate by branch", COLUMN, "placement_rate", BRANCH, batch, branch, "md"));
            w.add(chart("Placement funnel", BAR, "placement_funnel", STAGE, batch, branch, "md"));
            w.add(chart("Top recruiters by offers", BAR, "offers", COMPANY, batch, branch, "lg"));
            w.add(chart("Offers by package", DONUT, "offers_by_ctc", CTC_BAND, batch, branch, "md"));
            w.add(chart("Average CTC by branch", COLUMN, "avg_ctc", BRANCH, batch, branch, "md"));
            w.add(chart("Applications by status", DONUT, "applications", STATUS, batch, branch, "md"));
        }
        String title = title(topics, w);
        // a broad question that also names a split ("how is placement going? show the rate by branch"): the subject's dashboard, with
        // the charts it asked for first among the charts so a full dashboard keeps them
        if (!exact.isEmpty() && !splits(p).isEmpty()) {
            List<WidgetSpec> asked = exact.stream().filter(x -> x.type() != KPI
                    && w.stream().noneMatch(y -> y.metric().equals(x.metric()) && y.dimension() == x.dimension())).toList();
            int firstChart = (int) w.stream().filter(x -> x.type() == KPI).count();
            w.addAll(Math.min(firstChart, w.size()), asked);
        }
        return withPeriod(new DashboardSpec(title + scope(batch, branch), "Built from your question using the standard placement metrics.",
                ranked(w, top)), period);
    }

    private static String scope(Integer batch, String branch) {
        return (batch != null ? " · batch " + batch : "") + (branch != null ? " · " + branch : "");
    }

    /** The subject of a question that is not about placement in general (null = placement itself). */
    private static String primary(Set<String> topics) {
        // the most specific subject first: "flags in tests" is about proctoring, "never applied to a drive" about applications,
        // "unplaced students with CGPA above 8" about the unplaced
        for (String t : List.of("exams", "proctoring", "rounds", "noApply", "multiOffer", "newPlaced", "unplaced", "acceptance", "selection", "partners",
                "documents", "offcampus", "announcements", "code", "ai", "tests", "interviews", "drive", "cgpa", "gender", "ctc", "funnel")) {
            if (topics.contains(t)) return t;
        }
        return null;
    }

    private static Set<String> topics(String p) {
        Set<String> topics = new LinkedHashSet<>();
        if (has(p, "ctc", "package", "salary", "lpa", " pay ", "tankhwah", "kamai", "kitna mila", "median")) topics.add("ctc");
        if (has(p, "branch", "department", "stream", "vibhag")) topics.add("branch");
        if (has(p, "company", "companies", "recruiter", "employer", "kampani", "kampaniyan")) topics.add("company");
        if (has(p, "trend", "month", "over time", "growth", "timeline", "mahine", "mahina")) topics.add("trend");
        if (has(p, "drive")) topics.add("drive");
        if (has(p, "application", "funnel", "pipeline", "shortlist", "selection")) topics.add("funnel");
        if (has(p, " test", "mock", " exam", "assessment") || (has(p, "aptitude") && !has(p, "round"))) topics.add("tests");
        if (has(p, "ai interview", "mock interview", "interview practice", "ai mock")) topics.add("ai");
        else if (has(p, "interview")) topics.add("interviews");
        if (has(p, "off-campus", "off campus", "offcampus")) topics.add("offcampus");
        if (has(p, "selection rate", "conversion", "success rate", "hit rate") && !code(p)) topics.add("selection");
        if (has(p, "unplaced", "not placed", "placed nahi", "nahi hue", "bina offer", "placement nahi", "job nahi", "nahi mili", "not yet placed", "yet to be placed", "without offer", "without an offer", "jobless", "remaining")) topics.add("unplaced");
        if (has(p, "mou", "partner", "tie-up", "tie up", "tieup")) topics.add("partners");
        if (topics.contains("unplaced") && (has(p, "list", "name", "naam", "who ", "kaun", "which students", "students who")
                || has(p, "top ") && has(p, "student"))) topics.add("unplacedList"); // "top 10 unplaced students by cgpa" is a list
        if (has(p, " round", "coding round", "technical round", "hr round", "drop off", "drop-off", "dropoff")) topics.add("rounds");
        if (has(p, "accept", "decline", "declined", "acceptance", "joined", "reneg") && !code(p)) topics.add("acceptance");
        if (has(p, "announcement", "notice", "circular", "broadcast")
                || has(p, " read ", "opened") && !(code(p) || has(p, "guide"))) topics.add("announcements"); // "read the guides" is Code ground
        if (has(p, "proctor", "cheat", "malpractice", "integrity", "flag", "tab switch")) topics.add("proctoring");
        if (code(p)) topics.add("code");
        if (has(p, "cgpa", "academic performance", "grades", " gpa")) topics.add("cgpa");
        if (has(p, "new placement", "newly placed", "recently placed", "placed this month", "placed so far", "placed per month", "placements per month")) topics.add("newPlaced");
        if (has(p, "multiple offer", "more than one offer", "several offers", "multi offer", "multi-offer", "one offer")) topics.add("multiOffer");
        if (has(p, "never applied", "not applied", "no application", "zero application", "haven't applied", "have not applied", "applied nahi", "apply nahi")) topics.add("noApply");
        if (has(p, "document", "verification", "verified")) topics.add("documents");
        if (has(p, "gender") || has(p, "female", "women", "girls") && has(p, " male ", "boys", " men ")) topics.add("gender"); // one gender is a filter
        if (exams(p)) { // the college's own examination portal: its words mean no placement test, notice, round or acceptance
            topics.removeAll(List.of("tests", "announcements", "rounds", "acceptance", "selection", "interviews", "ai", "partners", "funnel", "drive", "ctc"));
            topics.add("exams");
        }
        return topics;
    }

    /**
     * The campus examination portal (V56-V63): exam cycles and papers, roll call, seating, invigilation, results, notices, electives, class
     * teachers, programmes. "mock exam" / "test" alone stay the placement tests.
     */
    static boolean exams(String p) {
        if (has(p, "exam cycle", "exam round", "exam proctoring", "proctoring setup", "sessional", "mid sem", "mid-sem", "midsem", "end sem", "end-sem", "endsem", "semester exam", "question paper",
                "invigilat", "roll call", "rollcall", "hall ticket", "seating", "exam seat", "exam lab", " labs", " lab ", "elective", "class teacher", "marks locked",
                "marks lock", "exam notice", "exam message", "exam staff", "exam duty", "exam duties", " duties", " duty", "examination", "exam portal", "exam head",
                "exam coordinator", "exam paper", "paper approval", "papers approved", "paper approved", "papers awaiting", "paper upload", "papers uploaded", "papers pending", "papers submitted", "exam attendance", "exam registration", "exam result", "exam score", "exam marks", "exam reminder", "papers ",
                "programme", "course length", "course duration", " sections", " section", "by semester", "per semester", "section wise", "semester wise", "subject wise", "by subject", " subjects")) return true;
        if (has(p, "exam") && !has(p, "mock", "aptitude", "assessment") && broad(p)) return true; // "exam dashboard", "exams overview"
        return has(p, "exam") && has(p, "paper", "seat", "attendance", "absent", "present", "appear", "registration", "registered", "schedule", "approval", "approved",
                "locked", "result", "marks", "score", "notice", "staff", "duty", "lab", "reminder", "hall", "teacher", "subject", "section", "semester", "held", "conducted");
    }

    /** Code ground practice (not the coding round of a drive). */
    private static boolean code(String p) {
        if (has(p, "coding round", "coding test round")) return false;
        return has(p, "code ground", "codeground", "coding", " code ", "programming", " dsa ", "coder", "leetcode", "problems solved", "problem solving",
                " guide ", " guides ", "guide read", "guide readers",
                " python", " java ", " javascript", " c++", " cpp ", "submissions",
                "code submission", "code practice", "practising code", "practicing code", "solved problems", "questions solved");
    }

    /** "overview", "report", "how is ... going": a whole dashboard on the subject rather than one exact answer. */
    static boolean broad(String p) {
        return has(p, "overview", "summary", "summarise", "summarize", "report", "dashboard", "how is ", "how are ", "how did ", "how's ", "kaisa", "kaise",
                "kaisi", "status of", "performance", "analysis", "analyse", "analyze", "insight", "tell me about", "everything", "complete",
                "detail", "health", "going on", "batch summary", "show all", "sab kuch", "pura ", "full report", "full picture", "full overview",
                "full dashboard", "full data", "full summary");
    }

    /** The splits a question asks for, in the order they are written. */
    static List<Dimension> splits(String p) {
        List<Dimension> out = new ArrayList<>();
        java.util.function.BiConsumer<Dimension, String[]> add = (d, words) -> { if (has(p, words) && !out.contains(d)) out.add(d); };
        add.accept(BRANCH, new String[]{"branch wise", "branch-wise", "branchwise", "by branch", "per branch", "each branch", "which branch", "kis branch",
                "kaunsi branch", "konsi branch", "department wise", "by department", "which department", "across branches", "all branches", "branches"});
        add.accept(COMPANY, new String[]{"company wise", "company-wise", "by company", "per company", "which compan", "kis compan", "kaunsi compan", "konsi compan",
                "recruiter wise", "by recruiter", "which recruiter", "top recruiter", "top compan", "kampani wise", "companies gave", "company gave"});
        add.accept(MONTH, new String[]{"month wise", "month-wise", "monthly", "per month", "by month", "each month", "trend", "over time", "mahine", "mahina",
                "timeline", "which month"});
        if (has(p, "gender", "male vs", "boys vs", "girls vs", "boys and girls", "girls and boys", "male and female", "female and male")) out.add(GENDER);
        add.accept(CGPA_BAND, new String[]{"cgpa band", "by cgpa", "cgpa wise", "cgpa range", "cgpa-wise"});
        add.accept(LANGUAGE, new String[]{"language wise", "by language", "which language", "languages", "language-wise", "per language"});
        add.accept(TOPIC, new String[]{"topic wise", "topic-wise", "by topic", "which topic", "kis topic", "topics", "per topic"});
        add.accept(DIFFICULTY, new String[]{"difficulty", "level wise", "by level", "level-wise"});
        if (has(p, " easy") && has(p, " medium") && has(p, " hard") && !out.contains(DIFFICULTY)) out.add(DIFFICULTY); // all three: a split
        add.accept(TEST, new String[]{"by test", "test wise", "which test", "each test", "per test"});
        add.accept(ROUND, new String[]{"by round", "round wise", "which round", "kis round", "each round"});
        add.accept(TIER, new String[]{"tier wise", "by tier", "tiers", "super dream", "dream compan"});
        add.accept(BACKLOG, new String[]{"backlog wise", "backlog-wise", "by backlog", "with and without backlog", "with or without backlog", "backlogs vs",
                "backlog vs", "vs backlog"});
        // "placement by 12th percentage", "10th marks wise": a split by band (a cut-off such as "12th above 80" is a filter instead)
        boolean cut = has(p, "above", "below", "over ", "under ", "more than", "less than", "between", "upar", " kam ", "at least", "minimum", "maximum", "+");
        if (!cut && has(p, "12th", "twelfth", "hsc", "class 12") && has(p, "wise", " by ", "band", "range", "percentage", "percent", "marks")) out.add(TWELFTH_BAND);
        if (!cut && has(p, "10th", "tenth", " ssc", "class 10") && has(p, "wise", " by ", "band", "range", "percentage", "percent", "marks")) out.add(TENTH_BAND);
        add.accept(TYPE, new String[]{"offer type", "drive type", "type of offer", "internship vs", "vs internship", "internship and full", "full time and internship",
                "full-time and internship"});
        add.accept(STATUS, new String[]{"by status", "status wise", "status-wise", "status breakdown", "breakdown by status", "status distribution", "statuses"});
        add.accept(JOB, new String[]{"by job", "job wise", "per job"});
        add.accept(TYPE, new String[]{"by type", "type wise", "type-wise", "which type", "what type", "kind of", "kis type"});
        add.accept(ANNOUNCEMENT, new String[]{"by announcement", "each announcement", "which announcement", "per announcement", "announcement wise"});
        add.accept(CYCLE, new String[]{"by cycle", "cycle wise", "cycle-wise", "per cycle", "each cycle", "which cycle", "exam cycle wise", "by exam cycle", "each exam round"});
        add.accept(SUBJECT, new String[]{"by subject", "subject wise", "subject-wise", "per subject", "each subject", "which subject", "subjects"});
        add.accept(LAB, new String[]{"by lab", "lab wise", "lab-wise", "per lab", "each lab", "which lab"});
        add.accept(SECTION, new String[]{"by section", "section wise", "section-wise", "per section", "each section", "which section"});
        add.accept(SEMESTER, new String[]{"by semester", "semester wise", "semester-wise", "per semester", "each semester"});
        add.accept(ROLE, new String[]{"by role", "role wise", "role-wise", "per role", "by designation"});
        add.accept(PROGRAMME, new String[]{"by programme", "programme wise", "programme-wise", "per programme", "each programme", "by degree", "degree wise"});
        add.accept(NOTICE, new String[]{"by notice", "each notice", "which notice", "per notice", "notice wise"});
        add.accept(GAP, new String[]{"by gap", "gap wise", "gap-wise", "gap year", "gap years", "with and without gap"});
        add.accept(DRIVE, new String[]{"by drive", "drive wise", "drive-wise", "per drive", "each drive", "which drive"});
        add.accept(MODE, new String[]{"by mode", "mode wise", "mode-wise", "online vs", "online and offline", "online or offline", "online and in person", "online vs in person", "voice vs text", "voice and text"});
        add.accept(LOCATION, new String[]{"by location", "location wise", "location-wise", "which location", "by hq", "per location"});
        add.accept(SOURCE, new String[]{"by source", "source wise", "source-wise", "which source", "per source"});
        add.accept(PANEL, new String[]{"by panel", "panel wise", "panel-wise", "each panel", "per panel", "which panel"});
        add.accept(INDUSTRY, new String[]{"by industry", "industry wise", "industry-wise", "which industry", "by sector", "sector wise", "sector-wise", "which sector"});
        add.accept(REASON, new String[]{"by reason", "reason wise", "reason-wise", "which reason"});
        add.accept(ACTION, new String[]{"by action", "action wise", "which action", "included or excluded", "included vs excluded"});
        add.accept(ACTOR, new String[]{"by user", "user wise", "who did", "which user", "by actor", "per user", "by person"});
        add.accept(SCORE_BAND, new String[]{"score band", "marks band", "score distribution", "marks distribution", "by score range", "by marks range"});
        add.accept(PROCTOR, new String[]{"by proctoring", "proctoring wise", "proctoring settings"});
        add.accept(ENGAGEMENT, new String[]{"by engagement", "engagement wise", "practice vs", "practised vs", "practicing vs", "who practise", "who practice", "tests and code", "practice habit"});
        add.accept(READINESS, new String[]{"by readiness", "readiness wise", "readiness level"});
        add.accept(STUDENT, new String[]{"list", "names", "naam", "which students", "who are", "who is", "top coders", "best coders", "top students",
                "kaun se students", "kaunse students"});
        return out;
    }

    /**
     * One thing the question can ask for: the metrics that answer it, and the KPI that gives the answer its context. A weak ask
     * ("students", "offers" said in passing) counts only when nothing more specific was asked.
     */
    private record Ask(String[] words, String topic, List<String> metrics, String context, boolean weak) {
        Ask(String[] words, String topic, List<String> metrics, String context) { this(words, topic, metrics, context, false); }
    }

    private static final List<Ask> ASKS = List.of(
            // campus examination portal: the first one that matches answers (see exact)
            new Ask(new String[]{"hours to approve", "approval time", "time to approve", "approval hours", "approve a paper", "approved in"}, "exams", List.of("exam_paper_approval_hours"), null),
            new Ask(new String[]{"proctoring", "camera", "tab switch", "proctor"}, "exams", List.of("exam_proctoring_setup"), null),
            new Ask(new String[]{"duty hours", "invigilation hours", "hours of duty", "hours on duty"}, "exams", List.of("exam_duty_hours"), "exam_duties"),
            new Ask(new String[]{"utilisation", "utilization", "how full", "lab usage", "lab occupancy", "occupancy"}, "exams", List.of("exam_lab_utilisation"), "exam_lab_capacity"),
            new Ask(new String[]{"notices with", "notices carry", "attachment", "attached file", "with files"}, "exams", List.of("exam_notices_with_files_rate"), "exam_notices"),
            new Ask(new String[]{"hours to read", "time to read", "read a message", "message read time"}, "exams", List.of("exam_message_read_hours"), null),
            new Ask(new String[]{"score band", "marks band", "score distribution", "marks distribution", "failed", "below 40"}, "exams", List.of("exam_papers_written"), null),
            new Ask(new String[]{"approval", "approved", "awaiting", "yet to upload", "not uploaded", "pending paper", "papers pending"}, "exams", List.of("exam_paper_approval_rate"), "exam_papers"),
            new Ask(new String[]{"lock"}, "exams", List.of("exam_marks_locked_rate"), null),
            new Ask(new String[]{"seat list", "seats sent", "seat sent", "seats told"}, "exams", List.of("exam_seats_told_rate"), null),
            new Ask(new String[]{"remind"}, "exams", List.of("exam_reminders_sent"), null),
            new Ask(new String[]{"lab capacity", "capacity", "lab seats"}, "exams", List.of("exam_lab_capacity"), "exam_labs"),
            new Ask(new String[]{"seat", "seating"}, "exams", List.of("exam_seats_allotted"), null),
            new Ask(new String[]{"message", "help request"}, "exams", List.of("exam_message_read_rate", "exam_messages"), null),
            new Ask(new String[]{"invigilator", "staff on duty", "who is on duty", "on duty"}, "exams", List.of("exam_invigilators"), "exam_duties"),
            new Ask(new String[]{"duty", "duties"}, "exams", List.of("exam_duties"), "exam_invigilators"),
            new Ask(new String[]{" lab"}, "exams", List.of("exam_labs"), "exam_lab_capacity"),
            new Ask(new String[]{"read rate", " read ", "opened", "reach"}, "exams", List.of("exam_notice_read_rate"), "exam_notices"),
            new Ask(new String[]{"notice"}, "exams", List.of("exam_notices", "exam_notice_read_rate"), null),
            new Ask(new String[]{"absent", "absentee"}, "exams", List.of("exam_rollcall", "exam_attendance_rate"), null),
            new Ask(new String[]{"attendance", "present", "roll call", "rollcall"}, "exams", List.of("exam_attendance_rate"), "exam_rollcall"),
            new Ask(new String[]{"appearance", "appeared", "turnout", "turned up", "wrote", "written", "sat for", "appear"}, "exams", List.of("exam_appearance_rate", "exam_papers_written"), null),
            new Ask(new String[]{"score", "marks", "result", "performance", "average", "topper"}, "exams", List.of("exam_avg_score"), "exam_papers_written"),
            new Ask(new String[]{"elective"}, "exams", List.of("exam_elective_registrations"), null),
            new Ask(new String[]{"registration", "registered", "enrolled", "published to", "students have exams", "students with exams"}, "exams", List.of("exam_registrations", "exam_students_examined"), null),
            new Ask(new String[]{"class teacher"}, "exams", List.of("exam_class_teacher_coverage"), "exam_sections"),
            new Ask(new String[]{"students in section", "students in each section", "students in a section", "students per section", "section wise students", "semester wise students"}, "exams", List.of("exam_students_in_sections"), null),
            new Ask(new String[]{"section", "division"}, "exams", List.of("exam_sections"), "exam_class_teacher_coverage"),
            new Ask(new String[]{"course length", "course duration", "how long", "years long", "duration"}, "exams", List.of("programme_course_years"), "programmes"),
            new Ask(new String[]{"students by programme", "students per programme", "programme wise students", "students in each programme", "degree wise"}, "exams", List.of("students_by_programme"), null),
            new Ask(new String[]{"programme", "degree"}, "exams", List.of("programmes", "students_by_programme"), null),
            new Ask(new String[]{"paper", "how many exams", "exams scheduled", "exams held", "exams conducted", "exam schedule"}, "exams", List.of("exam_papers"), "exam_cycles"),
            new Ask(new String[]{"staff", "teachers", "hod", "coordinator", "dean", "faculty"}, "exams", List.of("exam_staff"), null),
            new Ask(new String[]{"subject", "course"}, "exams", List.of("exam_subjects"), null),
            new Ask(new String[]{"cycle", "sessional", "mid sem", "end sem", "exam round"}, "exams", List.of("exam_cycles"), "exam_papers"),
            new Ask(new String[]{"exam"}, "exams", List.of("exam_papers"), "exam_cycles"),
            // Code ground
            new Ask(new String[]{"top coder", "best coder", "top students", "most problems", "leaderboard", "who solved", "top performers"}, "code", List.of("code_problems_solved"), null),
            new Ask(new String[]{"weak", "weakest", "struggl", "kamzor", "difficult topic", "strong topic", "strongest", "topic"}, "code", List.of("code_accept_rate", "code_problems_solved"), null),
            new Ask(new String[]{"guide"}, "code", List.of("code_guides_read"), null),
            new Ask(new String[]{"accept rate", "accepted rate", "acceptance rate", "success rate", "pass rate", "accuracy"}, "code", List.of("code_accept_rate"), null),
            new Ask(new String[]{"solved", "problems", "questions"}, "code", List.of("code_problems_solved"), null),
            new Ask(new String[]{"submission"}, "code", List.of("code_submissions"), null),
            new Ask(new String[]{"active", "practis", "practic", "how many students", "kitne students", "coders", "engaged", "participat"}, "code", List.of("code_active_coders"), null),
            // packages
            new Ask(new String[]{"highest", "maximum", " max ", "best package", "top package", "sabse zyada package", "sabse bada", "sabse jyada"}, "ctc", List.of("highest_ctc"), null),
            new Ask(new String[]{"lowest", "minimum", " min ", "least package"}, "ctc", List.of("lowest_ctc"), null),
            new Ask(new String[]{"median"}, "ctc", List.of("median_ctc"), null),
            new Ask(new String[]{"average", " avg ", " mean ", "ausat"}, "ctc", List.of("avg_ctc"), null),
            new Ask(new String[]{"distribution", " band", "slab", "range"}, "ctc", List.of("offers_by_ctc"), null),
            // placement
            new Ask(new String[]{"placement rate", "placement percentage", "placement %", "% placed", "percent placed", "percentage placed", "placement ratio", "kitne percent"},
                    null, List.of("placement_rate"), null),
            new Ask(new String[]{"how many students placed", "how many placed", "how many students are placed", "how many students got placed", "how many are placed",
                    "how many were placed", "students are placed", "students placed", "placed students", "kitne placed", "kitne students placed",
                    "number of placed", "students got placed", "placed count"}, null, List.of("placed_students"), "placement_rate"),
            new Ask(new String[]{"unplaced", "not placed", "not yet placed", "yet to be placed", "placed nahi", "without offer", "without an offer"}, "unplaced",
                    List.of("unplaced_students"), "placement_rate"),
            new Ask(new String[]{"how many students", "total students", "kitne students", "students are there", "student strength", "number of students"},
                    null, List.of("students_total"), null, true),
            new Ask(new String[]{"new placement", "newly placed", "recently placed", "placed this month", "placed so far"}, "newPlaced", List.of("new_placements"), null),
            new Ask(new String[]{"multiple offer", "more than one offer", "several offers", "multi offer", "multi-offer"}, "multiOffer", List.of("multi_offer_students"), null),
            new Ask(new String[]{"never applied", "not applied", "no application", "haven't applied", "have not applied", "applied nahi", "apply nahi"}, "noApply",
                    List.of("zero_application_students"), null),
            new Ask(new String[]{"how many offers", "number of offers", "total offers", "kitne offers", "offers made", "offers given", "offers received",
                    "offers per", "offers by", "offers month", "offer count"}, null, List.of("offers"), null),
            new Ask(new String[]{" offers ", " offer "}, null, List.of("offers"), null, true),
            new Ask(new String[]{"backlog"}, null, List.of("students_total"), "placement_rate", true),
            new Ask(new String[]{"how many companies", "companies hired", "companies visited", "companies came", "number of recruiters", "how many recruiters",
                    "kitni companies", "kitne recruiters"}, null, List.of("companies_hired"), null),
            new Ask(new String[]{"acceptance", "accepted", "declined", "decline"}, "acceptance", List.of("offer_acceptance_rate"), null),
            new Ask(new String[]{"selection rate", "conversion"}, "selection", List.of("selection_rate"), null),
            new Ask(new String[]{"funnel", "pipeline"}, "funnel", List.of("placement_funnel"), null),
            new Ask(new String[]{"application"}, "funnel", List.of("applications"), null),
            new Ask(new String[]{"drive"}, "drive", List.of("drives"), null),
            new Ask(new String[]{"interview"}, "interviews", List.of("interviews"), null),
            new Ask(new String[]{" round"}, "rounds", List.of("round_pass_rate"), null),
            new Ask(new String[]{"score", "marks", "performance", "result"}, "tests", List.of("mock_test_avg_score", "mock_test_attempts"), null),
            new Ask(new String[]{"attempt", "how many students took", "taken", "took"}, "tests", List.of("mock_test_attempts"), null),
            new Ask(new String[]{"score", "performance", "result"}, "ai", List.of("ai_interview_score", "ai_interviews"), null),
            new Ask(new String[]{"how many", "kitne", "count", "number", "took", "taken"}, "ai", List.of("ai_interviews"), null),
            new Ask(new String[]{"flag", "cheat", "malpractice", "proctor", "integrity"}, "proctoring", List.of("proctoring_flags", "flagged_attempts"), null),
            new Ask(new String[]{"read rate", " read ", "opened", "reach"}, "announcements", List.of("announcement_read_rate"), null),
            new Ask(new String[]{"how many", "sent", "kitne"}, "announcements", List.of("announcements"), null),
            new Ask(new String[]{"cgpa", "gpa"}, "cgpa", List.of("avg_cgpa"), null),
            new Ask(new String[]{"document"}, "documents", List.of("student_documents"), null),
            new Ask(new String[]{"off campus", "off-campus", "offcampus"}, "offcampus", List.of("offcampus_applications"), null),
            new Ask(new String[]{"mou", "partner", "tie-up", "tie up"}, "partners", List.of("companies"), null));


    /**
     * Wider questions (offers after acceptance, eligibility, interview quality, companies, tests, AI practice, NOC, the team and its activity).
     * The first entry whose words appear in the question answers it; specific phrases come before general ones.
     */
    private static final List<Ask> MORE = List.of(
            new Ask(new String[]{"offer to joining", "days to join", "time to join", "joining days", "days before joining"}, "more", List.of("offer_joining_days"), null),
            new Ask(new String[]{"joining rate", "join rate", "actually joined", "joined after", "not joined", "how many joined", "yet to join", "joined the company"}, "more", List.of("offer_joining_rate"), null),
            new Ask(new String[]{"offer letter", "letters uploaded", "letter on file"}, "more", List.of("offer_letter_rate"), null),
            new Ask(new String[]{"linkedin", "github"}, "more", List.of("linkedin_github_rate"), null),
            new Ask(new String[]{"stipend"}, "more", List.of("avg_drive_stipend"), null),
            new Ask(new String[]{"average bond", "bond length", "bond months", "bond period", "bond duration"}, "more", List.of("avg_bond_months", "drives_with_bond"), null),
            new Ask(new String[]{" bond"}, "more", List.of("drives_with_bond", "avg_bond_months"), null),
            new Ask(new String[]{"override"}, "more", List.of("eligibility_overrides"), null),
            new Ask(new String[]{"eligible but not", "eligible not applied", "eligible and not applied", "eligible students who did not", "eligible students who have not", "eligible students who haven't",
                    "eligible students not applied", "eligible yet to apply"}, "more", List.of("drive_not_applied", "drive_apply_rate"), null),
            new Ask(new String[]{"apply rate", "applied out of eligible", "eligible students applied", "eligible and applied", "eligible students who applied"}, "more", List.of("drive_apply_rate", "drive_eligible_students"), null),
            new Ask(new String[]{"eligible for", "eligibility", "eligible seats", "eligible students", "drive eligib", "who is eligible", "students are eligible", "students eligible"}, "more", List.of("drive_eligible_students", "drive_apply_rate"), null),
            new Ask(new String[]{"withdraw", "withdrew", "pulled out"}, "more", List.of("application_withdrawal_rate"), null),
            new Ask(new String[]{"before the deadline", "before deadline", "before the last date", "apply early", "early applicant", "registration deadline"}, "more", List.of("apply_days_before_deadline"), null),
            new Ask(new String[]{"reschedul"}, "more", List.of("interview_reschedule_rate"), null),
            new Ask(new String[]{"no-show", "no show", "noshow"}, "more", List.of("interview_no_show_rate"), null),
            new Ask(new String[]{"interview reminder", "reminders for interview", "reminded for interview"}, "more", List.of("interview_reminder_rate"), null),
            new Ask(new String[]{"technical rating", "technical skill rating"}, "more", List.of("interview_technical_rating"), null),
            new Ask(new String[]{"communication rating"}, "more", List.of("interview_communication_rating"), null),
            new Ask(new String[]{"attitude rating"}, "more", List.of("interview_attitude_rating"), null),
            new Ask(new String[]{"interviewer rating", "interview rating", "scorecard", "interviewer score", "ratings of students", "interview feedback"}, "more",
                    List.of("interview_technical_rating", "interview_communication_rating", "interview_attitude_rating"), null),
            new Ask(new String[]{"company rating", "rated compan", "company feedback", "rating of compan", "recruiter rating", "recruiter feedback", "companies rated", "rating of recruiters"}, "more",
                    List.of("company_rating", "company_feedback_count"), null),
            new Ask(new String[]{"repeat compan", "repeat recruiter", "returning compan", "hired in more than one", "multiple batches", "hired again", "hired in two", "hired every year"}, "more", List.of("repeat_companies"), null),
            new Ask(new String[]{"new compan", "companies added", "added compan", "new recruiter", "recruiters added", "companies were added", "recruiters were added", "companies got added"}, "more", List.of("new_companies"), null),
            new Ask(new String[]{"mou expir", "expiring mou", "mou ending", "mou renewal", "mou due", "mous expir", "mou will expire", "mou ends", "mous are expiring", "expiring soon", "will expire soon", "mou is expiring"}, "more", List.of("mou_expiring_soon"), null),
            new Ask(new String[]{"companies by industry", "recruiters by industry", "by industry", "industry wise", "industry-wise", "by sector", "sector wise", "which industr",
                    "companies by location", "recruiters by location", "companies by hq"}, "more", List.of("companies"), null),
            new Ask(new String[]{"follow-up", "follow up", "followup"}, "more", List.of("follow_ups_overdue"), null),
            new Ask(new String[]{"contact person", "company contact", "have a contact", "contacts saved", "contact details of compan"}, "more", List.of("company_contact_coverage"), null),
            new Ask(new String[]{"verify time", "verification time", "time to verify", "days to verify", "how long to verify", "verification turnaround", "verified in"}, "more", List.of("documents_verify_days"), null),
            new Ask(new String[]{"over a week", "more than a week", "older than a week", "than 7 days", "over 7 days"}, "more", List.of("documents_pending_over_week"), null),
            new Ask(new String[]{"auto-submit", "auto submit", "autosubmit", "auto submitted", "auto-submitted"}, "more", List.of("test_auto_submits"), null),
            new Ask(new String[]{"extra time", "extra minutes"}, "more", List.of("attempts_with_extra_time"), null),
            new Ask(new String[]{"review pending", "reviews pending", "pending review", "waiting for review", "to be reviewed", "manual review", "yet to be reviewed"}, "more", List.of("test_reviews_pending"), null),
            new Ask(new String[]{"results released", "released results", "result release", "released to students", "released the results"}, "more", List.of("test_results_released_rate"), null),
            new Ask(new String[]{"tests created", "number of tests", "how many tests", "tests conducted", "tests made", "tests scheduled", "tests did"}, "more", List.of("college_tests"), null),
            new Ask(new String[]{"test participation", "took a test", "taken a test", "attempted a test", "took any test", "taken any test", "attempted any test", "students took tests"}, "more", List.of("test_participation_rate"), null),
            new Ask(new String[]{"practice days", "practise days", "days practis", "active days", "coding days", "streak"}, "more", List.of("code_practice_days"), null),
            new Ask(new String[]{"ai interview completion", "ai interviews completed", "ai interview finish", "completed ai", "finished ai", "ai completion", "ai interviews finished"}, "more", List.of("ai_interview_completion_rate"), null),
            new Ask(new String[]{"readiness", "interview ready", "ready for interview", "almost ready", "needs practice", "placement ready", "job ready"}, "more", List.of("ai_readiness"), null),
            new Ask(new String[]{"voice answer", "answered by voice", "voice vs text", "typed vs voice", "spoken answers", "voice or text"}, "more", List.of("ai_voice_answer_rate"), null),
            new Ask(new String[]{"speaking pace", "words per minute", "wpm", "speaking speed"}, "more", List.of("ai_speaking_pace"), null),
            new Ask(new String[]{"credit purchase", "bought credits", "purchased credits", "interview credits", "buy credits", "credits bought", "paid credits"}, "more", List.of("interview_purchases", "interview_purchase_amount"), null),
            new Ask(new String[]{"noc approval", "noc approved", "approval rate of noc"}, "more", List.of("noc_approval_rate"), null),
            new Ask(new String[]{"noc decision", "noc turnaround", "noc time", "days to decide", "noc delay"}, "more", List.of("noc_decision_days"), null),
            new Ask(new String[]{" noc"}, "more", List.of("noc_requests", "noc_approval_rate"), null),
            new Ask(new String[]{"inactive member", "not logged in", "haven't logged in", "inactive user", "never logged", "inactive team"}, "more", List.of("team_inactive_members"), null),
            new Ask(new String[]{"team member", "who has access", "portal users", "placement team", "team size", "our team"}, "more", List.of("team_members", "team_inactive_members"), null),
            new Ask(new String[]{"invite"}, "more", List.of("team_invites"), null),
            new Ask(new String[]{"audit"}, "more", List.of("audit_events"), null),
            new Ask(new String[]{"import error", "failed rows", "import failure", "import fail"}, "more", List.of("import_error_rate"), null),
            new Ask(new String[]{"import"}, "more", List.of("import_jobs", "import_error_rate"), null),
            new Ask(new String[]{"scheduled report", "report schedule", "emailed report", "auto report"}, "more", List.of("scheduled_reports"), null),
            new Ask(new String[]{"storage", "space used", "disk", "file size"}, "more", List.of("college_storage_mb"), null),
            new Ask(new String[]{"ticket reply", "reply time", "hours to answer", "answer a ticket", "tickets answered", "support reply"}, "more", List.of("support_reply_hours"), null),
            new Ask(new String[]{"support ticket", "tickets", "helpdesk", "support request"}, "more", List.of("support_tickets", "support_reply_hours"), null),
            new Ask(new String[]{"at risk", "at-risk", "need attention", "needs attention", "disengaged", "not engaged", "inactive students"}, "more", List.of("at_risk_students"), null));

    /** Whether the question is one of the wider kind in {@link #MORE} (and not about the examination portal, which has its own words). */
    static boolean more(String p) {
        if (exams(p)) return false;
        for (Ask a : MORE) if (hasMore(p, a.words())) return true;
        return false;
    }

    private static final Map<String, Dimension> DEFAULT_SPLIT = Map.ofEntries(
            Map.entry("ai_readiness", READINESS), Map.entry("test_auto_submits", REASON), Map.entry("eligibility_overrides", ACTION),
            Map.entry("exam_proctoring_setup", PROCTOR), Map.entry("team_invites", STATUS), Map.entry("team_members", ROLE),
            Map.entry("interview_purchases", STATUS), Map.entry("support_tickets", STATUS), Map.entry("noc_requests", STATUS),
            Map.entry("team_inactive_members", ROLE));

    /** As {@link #has}, but "offer" and "offers" are the same word (the typo reader turns "offer" into "offers"). */
    private static boolean hasMore(String p, String... words) {
        String q = p.replace("offers", "offer");
        for (String w : words) if (q.contains(w.replace("offers", "offer"))) return true;
        return false;
    }

    /** A dashboard comparing every branch on the main numbers. */
    static boolean branchScorecard(String p) {
        return has(p, "branch scorecard", "branch comparison", "compare branches", "compare all branches", "compare the branches", "branch wise comparison", "branch-wise comparison",
                "branch report card", "branch performance", "branches compared");
    }

    /**
     * The widgets that answer an exact question: a KPI for each thing asked (plus its context number), and one chart per split asked
     * ("branch wise", "which company", "top 5"). Empty when the question names nothing exact, so the subject's full dashboard is shown.
     */
    private List<WidgetSpec> exact(String p, Set<String> topics, Integer batch, String branch, Integer top) {
        List<String> metrics = new ArrayList<>();
        List<String> context = new ArrayList<>();
        List<String> weak = new ArrayList<>();
        if (!topics.contains("exams")) {
            for (Ask a : MORE) {
                if (!hasMore(p, a.words())) continue;
                metrics.addAll(a.metrics());
                if (a.context() != null) context.add(a.context());
                break;
            }
        }
        for (Ask a : metrics.isEmpty() ? ASKS : List.<Ask>of()) {
            boolean topicOk = a.topic() == null ? !topics.contains("code") && !topics.contains("tests") && !topics.contains("ai") && !topics.contains("exams")
                    : topics.contains(a.topic()) || (a.topic().equals("ctc") && topics.contains("ctc"));
            if (!topicOk || !has(p, a.words())) continue;
            if (a.topic() != null && !a.topic().equals(primary(topics)) && !(a.topic().equals("ctc") && topics.contains("ctc"))) continue;
            if (a.weak()) { a.metrics().forEach(m -> { if (!weak.contains(m)) weak.add(m); }); continue; }
            if ("exams".equals(a.topic()) && !metrics.isEmpty()) continue; // one examination subject answers the question (the most specific ask is first)
            for (String m : a.metrics()) if (!metrics.contains(m) && metrics.size() < 3) metrics.add(m);
            if (a.context() != null && !context.contains(a.context())) context.add(a.context());
            if (metrics.size() >= 3) break;
        }
        // "which companies hired the most": a ranking of recruiters by offers (a count of companies has nothing to rank)
        if (metrics.contains("companies_hired") && (splits(p).contains(COMPANY) || has(p, "which compan", "top compan", "most", "sabse"))) {
            if (metrics.contains("offers")) metrics.remove("companies_hired"); else metrics.set(metrics.indexOf("companies_hired"), "offers");
            if (!context.contains("companies_hired")) context.add("companies_hired");
        }
        // "how many students read the guides": students, not guide reads (and not everyone practising code)
        if (metrics.contains("code_guides_read") && has(p, "how many students", "kitne students", "students read", "students have read", "students who", "readers")) {
            metrics.set(metrics.indexOf("code_guides_read"), "code_guide_readers");
            metrics.remove("code_active_coders");
            if (!context.contains("code_guides_read")) context.add("code_guides_read");
        }
        // "average package offered in drives": what the drives advertise, not the offers students got
        if (metrics.contains("avg_ctc") && has(p, "drive") && has(p, "offered in", "in drive", "drive package", "drive ctc", "per drive", "advertis", "drives offer", "on offer")) {
            metrics.set(metrics.indexOf("avg_ctc"), "avg_drive_ctc");
            metrics.remove("drives");
        }
        // "placement by CGPA band": the placement rate per band, not the average CGPA per band
        if (metrics.contains("avg_cgpa") && has(p, "placement", "placed") && splits(p).contains(CGPA_BAND)) {
            metrics.set(metrics.indexOf("avg_cgpa"), "placement_rate");
        }
        // "unplaced students" also contains "placed students": the placed count is asked only when said apart ("placed vs unplaced")
        if (metrics.contains("unplaced_students") && !has(p.replaceAll("unplaced|not (yet )?placed|yet to be placed|placed nahi", ""), "placed")) metrics.remove("placed_students");
        if (metrics.isEmpty()) metrics.addAll(weak.subList(0, Math.min(2, weak.size())));
        // "placement by 12th percentage", "backlog wise placement": the placement rate split that way
        if (metrics.isEmpty() && has(p, "placement", "placed") && splits(p).stream().anyMatch(x -> java.util.Set.of(BACKLOG, TENTH_BAND, TWELFTH_BAND).contains(x))) {
            metrics.add("placement_rate");
        }
        if (metrics.isEmpty() && splits(p).contains(TYPE)) metrics.add("offers"); // "internship vs full time"
        if (metrics.isEmpty()) return List.of();
        List<Dimension> splits = new ArrayList<>(splits(p));
        // "which company gave the highest package", "top recruiters": a ranking even without "by company"
        if (topics.contains("company") && !splits.contains(COMPANY) && has(p, "which", "kaunsi", "konsi", "top", "highest", "most", "sabse")) splits.add(COMPANY);
        if (topics.contains("branch") && !splits.contains(BRANCH) && has(p, "which", "kis ", "top", "most", "least", "behind", "best", "worst", "sabse")) splits.add(BRANCH);
        if (topics.contains("code") && has(p, "top coder", "best coder", "top students", "leaderboard", "who solved", "top performers") && !splits.contains(STUDENT)) splits.add(STUDENT);
        if (topics.contains("code") && has(p, "weak", "struggl", "kamzor", "strong", "difficult topic") && !splits.contains(TOPIC)) splits.add(TOPIC);
        if (topics.contains("unplaced") && topics.contains("unplacedList") && !splits.contains(STUDENT)) splits.add(STUDENT);
        if (topics.contains("exams")) { // "by round" means the exam cycle here; "which subject / lab" is a ranking
            if (splits.remove(ROUND) && !splits.contains(CYCLE)) splits.add(CYCLE);
            if (!splits.contains(SUBJECT) && has(p, "which subject", "top subject", "subject with", "subjects with")) splits.add(SUBJECT);
            if (!splits.contains(LAB) && has(p, "which lab", "busiest lab", "lab with")) splits.add(LAB);
        }

        // a number that is mostly read as a breakdown shows it without being asked ("how many AI interviews are ready?")
        if (splits.isEmpty()) {
            for (String m : metrics) {
                Dimension dflt = DEFAULT_SPLIT.get(m);
                if (dflt != null) { splits.add(dflt); break; }
            }
        }
        List<WidgetSpec> w = new ArrayList<>();
        boolean listOnly = splits.contains(STUDENT);
        for (String m : metrics) {
            MetricCatalog.Def d = catalog.find(m).orElse(null);
            if (d == null) continue;
            boolean single = catalog.dimensions(d).contains(NONE) && !catalog.isFunnel(d) && !m.equals("offers_by_ctc"); // bands are a chart, not one number
            if (single && !(listOnly && m.equals("code_problems_solved") && metrics.size() == 1 && splits.size() == 1)) {
                w.add(kpi(d.label(), m, batch, branch));
            }
        }
        for (String c : context) {
            if (w.size() < 3 && w.stream().noneMatch(x -> x.metric().equals(c)) && !metrics.contains(c)) w.add(kpi(catalog.find(c).orElseThrow().label(), c, batch, branch));
        }
        int charts = 0;
        for (Dimension dim : splits) {
            for (String m : metrics) {
                if (charts >= 3) break;
                MetricCatalog.Def d = catalog.find(m).orElse(null);
                String metric = m;
                if (dim == STUDENT) { // a list of names: the unplaced list or the top coders, nothing else lists students
                    if (m.equals("unplaced_students") || topics.contains("unplacedList")) metric = "unplaced_list";
                    else if (!m.equals("code_problems_solved")) continue;
                    d = catalog.find(metric).orElse(null);
                }
                if (d == null || !catalog.dimensions(d).contains(dim)) continue;
                String metricKey = metric;
                if (w.stream().anyMatch(x -> x.metric().equals(metricKey) && x.dimension() == dim)) continue;
                w.add(rankingChart(d, dim, batch, branch, top));
                charts++;
                if (dim == STUDENT) break;
            }
        }
        if (catalog.isFunnel(catalog.find(metrics.get(0)).orElseThrow()) && w.stream().noneMatch(x -> x.metric().equals("placement_funnel"))) {
            w.add(chart("Placement funnel", BAR, "placement_funnel", STAGE, batch, branch, "md"));
        }
        if (metrics.contains("offers_by_ctc") && w.stream().noneMatch(x -> x.metric().equals("offers_by_ctc") && x.dimension() == CTC_BAND)) {
            w.add(chart("Offers by package", DONUT, "offers_by_ctc", CTC_BAND, batch, branch, "md"));
        }
        // "how many offers were accepted or declined": the count of each decision, declined ones included
        if (metrics.contains("offer_acceptance_rate") && has(p, "declin", "reject", "how many", "kitne", "status", "accepted or")
                && w.stream().noneMatch(x -> x.metric().equals("offer_decisions"))) {
            w.add(chart("Offers accepted, declined or open", DONUT, "offer_decisions", STATUS, batch, branch, "md"));
            // the decisions chart counts declined offers too; "Offers" next to it (which does not) would read as a different total
            w.removeIf(x -> x.metric().equals("offers") && x.dimension() == NONE);
        }
        if (metrics.contains("companies") && w.stream().noneMatch(x -> x.metric().equals("companies") && x.dimension() == STATUS)) {
            w.add(chart("Recruiters by MoU status", DONUT, "companies", STATUS, null, null, "md"));
        }
        return w;
    }

    /** A chart of one metric by one split, of the kind that suits it, limited to the "top N" asked for. */
    private WidgetSpec rankingChart(MetricCatalog.Def d, Dimension dim, Integer batch, String branch, Integer top) {
        boolean count = d.unit() == com.proveyu.cxo.domain.CxoModel.Unit.COUNT;
        WidgetType type = dim == STUDENT ? TABLE : dim == MONTH ? (count ? COLUMN : LINE) : dim == BATCH || dim == CGPA_BAND ? COLUMN
                : dim == TENTH_BAND || dim == TWELFTH_BAND ? COLUMN
                : count && java.util.Set.of(STATUS, TYPE, CTC_BAND, DIFFICULTY, TIER, LANGUAGE, GENDER, BACKLOG, ROLE, SEMESTER, GAP, MODE, SOURCE, REASON, READINESS, ACTION, ENGAGEMENT, PROCTOR).contains(dim) ? DONUT
                : dim == SCORE_BAND ? COLUMN : BAR;
        String title = dim == STUDENT ? (d.key().equals("code_problems_solved") ? "Top coders by problems solved" : "Unplaced students (highest CGPA first)")
                : d.label() + " by " + dimName(dim);
        Integer limit = top != null && java.util.Set.of(COMPANY, BRANCH, TEST, STUDENT, TOPIC, JOB, ANNOUNCEMENT, ROUND, SUBJECT, NOTICE).contains(dim) ? top
                : dim == STUDENT && d.key().equals("code_problems_solved") ? 10 : null;
        String size = dim == STUDENT || dim == MONTH || dim == TOPIC || dim == COMPANY ? "lg" : "md";
        return new WidgetSpec(null, title, type, d.key(), dim, batch, branch, null, null, limit, size);
    }

    private static String dimName(Dimension d) {
        return switch (d) {
            case CGPA_BAND -> "CGPA band";
            case CTC_BAND -> "package";
            case DIFFICULTY -> "difficulty";
            case BACKLOG -> "backlogs";
            case TENTH_BAND -> "10th percentage";
            case TWELFTH_BAND -> "12th percentage";
            case TYPE -> "type";
            case SCORE_BAND -> "score band";
            case GAP -> "gap years";
            default -> d.name().toLowerCase(Locale.ROOT);
        };
    }

    /** "top 5", "top five": the length of a ranking. */
    static Integer topN(String p) {
        Matcher m = Pattern.compile("\\btop\\s*(\\d{1,2})\\b").matcher(p);
        if (m.find()) return Math.max(1, Math.min(20, Integer.parseInt(m.group(1))));
        Matcher w = Pattern.compile("\\btop\\s+(three|five|ten|teen|paanch|panch|das)\\b").matcher(p);
        if (!w.find()) return null;
        return switch (w.group(1)) { case "three", "teen" -> 3; case "five", "paanch", "panch" -> 5; default -> 10; };
    }

    /** A period named in words ("this month", "last week", "last 30 days", "pichhle 30 din") as [from, to]; null when none. */
    static LocalDate[] period(String p) {
        LocalDate today = LocalDate.now();
        if (has(p, "this month", "is mahine", "is month", "current month")) return new LocalDate[]{today.withDayOfMonth(1), today.withDayOfMonth(today.lengthOfMonth())};
        if (has(p, "last month", "previous month", "pichhle mahine", "pichle mahine", "pichla mahina")) {
            LocalDate s = today.withDayOfMonth(1).minusMonths(1);
            return new LocalDate[]{s, s.withDayOfMonth(s.lengthOfMonth())};
        }
        if (has(p, "this week", "is hafte", "current week")) {
            LocalDate s = today.with(java.time.DayOfWeek.MONDAY);
            return new LocalDate[]{s, s.plusDays(6)};
        }
        if (has(p, "last week", "previous week", "pichhle hafte", "pichle hafte")) {
            LocalDate s = today.with(java.time.DayOfWeek.MONDAY).minusWeeks(1);
            return new LocalDate[]{s, s.plusDays(6)};
        }
        if (has(p, " today", " aaj ")) return new LocalDate[]{today, today};
        if (has(p, "yesterday", " kal ")) return new LocalDate[]{today.minusDays(1), today.minusDays(1)};
        Matcher m = Pattern.compile("\\b(?:last|past|pichhle|pichle)\\s+(\\d{1,3})\\s*(days?|din|weeks?|hafte|months?|mahine)\\b").matcher(p);
        if (m.find()) {
            int n = Integer.parseInt(m.group(1));
            String unit = m.group(2);
            LocalDate from = unit.startsWith("week") || unit.startsWith("hafte") ? today.minusWeeks(n)
                    : unit.startsWith("month") || unit.startsWith("mahine") ? today.minusMonths(n) : today.minusDays(n);
            return new LocalDate[]{from.plusDays(1), today};
        }
        return null;
    }

    /**
     * The period asked for: dates the question names ("between 1 Jan 2026 and 31 Oct 2026", "15/09/2026 to 30/11/2026", "March 2026")
     * first, else words ("this month", "last 30 days"); null when none. Either end may be open ("since 1 Aug 2026").
     */
    static LocalDate[] periodOf(String prompt) {
        DateRanges.Range r = DateRanges.find(prompt);
        if (r != null) return new LocalDate[]{r.from(), r.to()};
        return period(lowered(prompt));
    }

    /** The question as the keyword readers see it: lower case, without the dates it names (their years are no batches). */
    private static String lowered(String prompt) {
        return " " + typos(DateRanges.strip(prompt).toLowerCase(Locale.ROOT).replaceAll("[?!.,;:]", " ")) + " ";
    }

    /** Words the keyword reader looks for, so a slip of the keyboard ("placment", "pakage", "studnets") still finds them. */
    private static final List<String> VOCAB = List.of("placement", "placements", "placed", "package", "packages", "offers", "students", "student",
            "average", "highest", "lowest", "median", "recruiters", "recruiter", "companies", "company", "branch", "branches", "interview",
            "interviews", "applications", "application", "selection", "internship", "backlogs", "backlog", "percentage", "unplaced", "overview",
            "salary", "drives", "problems", "submissions", "announcement", "documents", "gender", "female", "monthly", "acceptance");
    /** Real words near a known word that must stay as written. */
    private static final Set<String> NOT_TYPOS = Set.of("compare", "compares", "compared", "places", "coming", "drivers", "studied", "branched",
            "placing", "average", "packed", "officer", "offered", "offerings", "medium", "selected", "selects", "gendered", "section", "sections", "papers",
            "paper");

    /** Each longer word one letter away from a known word (two for long words, same first letter) is read as that word. */
    static String typos(String p) {
        StringBuilder out = new StringBuilder();
        for (String token : p.split("(?<=\\s)|(?=\\s)")) {
            String fixed = token;
            if (token.length() >= 5 && token.matches("[a-z]+") && !VOCAB.contains(token) && !NOT_TYPOS.contains(token)) {
                for (String v : VOCAB) {
                    if (v.charAt(0) == token.charAt(0) && Math.abs(v.length() - token.length()) <= 2 && edits(token, v) <= (v.length() >= 8 ? 2 : 1)) { fixed = v; break; }
                }
            }
            out.append(fixed);
        }
        return out.toString();
    }

    private static int edits(String a, String b) {
        int[] prev = new int[b.length() + 1], cur = new int[b.length() + 1];
        for (int j = 0; j <= b.length(); j++) prev[j] = j;
        for (int i = 1; i <= a.length(); i++) {
            cur[0] = i;
            for (int j = 1; j <= b.length(); j++) cur[j] = Math.min(Math.min(cur[j - 1], prev[j]) + 1, prev[j - 1] + (a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1));
            int[] t = prev; prev = cur; cur = t;
        }
        return prev[b.length()];
    }

    /** Said when a period is asked for but none of the numbers asked about is kept by date. */
    static final String NOT_DATED = "These numbers are not kept by date (students on the roll, placement rate, unplaced students, CGPA), so they "
            + "cannot be limited to a period. Ask without the dates, or ask about offers, placements, applications, drives, tests or interviews in that period.";

    /**
     * The period applied to every number that has a date (offers by offer date, applications, drives, tests, interviews, Code ground...).
     * "Placed students" in a period are the students whose first accepted offer was made in it. A number not kept by date (students on
     * the roll, placement rate) leaves: it would be the all-time figure under a dated question.
     */
    private DashboardSpec withPeriod(DashboardSpec spec, LocalDate[] period) {
        if (period == null || spec.widgets().isEmpty()) return spec;
        List<WidgetSpec> out = new ArrayList<>();
        for (WidgetSpec w : spec.widgets()) {
            MetricCatalog.Def d = catalog.find(w.metric()).orElse(null);
            if (d == null) continue;
            if (d.dateCol() == null && "placed_students".equals(d.key())) {
                MetricCatalog.Def placed = catalog.find("new_placements").orElse(null);
                WidgetSpec n = placed != null && catalog.dimensions(placed).contains(w.dimension()) ? withFilters(w.withMetric(placed.key()), List.of()) : null;
                if (n == null) continue;
                w = n;
                d = placed;
            }
            if (d.dateCol() != null) out.add(w.withDates(period[0], period[1])); // (by batch too: each batch's offers in that period)
        }
        if (out.isEmpty()) return new DashboardSpec("", NOT_DATED, List.of());
        return new DashboardSpec(spec.title(), spec.summary(), out);
    }

    /** The ranking charts of a dashboard cut to the "top N" asked for. */
    private static List<WidgetSpec> ranked(List<WidgetSpec> w, Integer top) {
        if (top == null) return w;
        return w.stream().map(x -> java.util.Set.of(COMPANY, BRANCH, TEST, STUDENT, TOPIC, JOB, ANNOUNCEMENT, SUBJECT, NOTICE).contains(x.dimension())
                ? x.withLimit(top)
                : x).toList();
    }

    /** "NAAC numbers", "NIRF data": the placement outcomes of the last three batches side by side. */
    private DashboardSpec naac(CollegeRef ref, String branch) {
        int now = LocalDate.now().getYear();
        List<Integer> batches = ref.batches().stream().filter(b -> b <= now).sorted().toList();
        batches = batches.subList(Math.max(0, batches.size() - 3), batches.size());
        List<WidgetSpec> w = new ArrayList<>();
        for (String m : List.of("students_total", "placed_students", "placement_rate", "median_ctc", "highest_ctc", "companies_hired")) {
            MetricCatalog.Def d = catalog.find(m).orElseThrow();
            WidgetSpec c = new WidgetSpec(null, d.label() + " by batch", COLUMN, m, BATCH, null, branch, null, null, null, "md");
            w.add(batches.isEmpty() ? c : c.withBatches(batches));
        }
        return new DashboardSpec("Accreditation figures" + (branch != null ? " · " + branch : ""), NAAC_NOTE, w);
    }

    /** "status of student Aarav", "details of student 22COMP014": one person's record, which this portal does not show. */
    static boolean oneStudent(String prompt) {
        return Pattern.compile("\\b(status|details?|record|profile|result|marks|placement)\\s+(of|for)\\s+(the\\s+)?student\\s+[A-Za-z0-9]"
                + "|\\bstudent\\s+(named|called)\\b|\\babout\\s+(the\\s+)?student\\s+[A-Z]|\\broll\\s*(no|number)\\.?\\s*[0-9A-Z]{4,}", Pattern.CASE_INSENSITIVE).matcher(prompt).find();
    }

    private static String title(Set<String> topics, List<WidgetSpec> w) {
        WidgetSpec list = w.stream().filter(x -> x.dimension() == STUDENT).findFirst().orElse(null);
        if (list != null) return list.title(); // "Top coders by problems solved", "Unplaced students (highest CGPA first)"
        if (w.size() <= 3 && !w.isEmpty()) {
            WidgetSpec first = w.get(0);
            return first.title() == null ? "Your answer" : first.title();
        }
        return topics.size() == 1 && topics.contains("branch") ? "Branch-wise placement" : topics.size() == 1 && topics.contains("company") ? "Top recruiters" : topics.contains("newPlaced") ? "Placements so far" : topics.contains("multiOffer") ? "Students with several offers" : topics.contains("noApply") ? "Students who never applied" : topics.contains("documents") ? "Document verification" : topics.contains("unplaced") ? "Unplaced students" : topics.contains("code") ? "Code ground practice" : topics.contains("cgpa") ? "Academic profile" : topics.contains("gender") ? "Placement by gender"
                : topics.contains("rounds") ? "Selection rounds" : topics.contains("exams") ? "Examinations" : topics.contains("proctoring") ? "Test integrity"
                : topics.contains("announcements") ? "Announcement reach" : topics.contains("acceptance") ? "Offer acceptance"
                : topics.contains("unplacedList") ? "Unplaced students" : topics.contains("ctc") ? "Packages and CTC" : topics.contains("tests") ? "Test performance"
                : topics.contains("ai") ? "AI interview practice" : topics.contains("drive") ? "Drives overview" : topics.contains("interviews") ? "Interviews"
                : "Placement overview";
    }

    /** Follow-up without AI: apply a batch / branch filter or switch the trend charts, keep the rest. */
    private DashboardSpec refine(String prompt, DashboardSpec current, CollegeRef ref) {
        String p = lowered(prompt);
        String branch = BranchNames.one(prompt, ref);
        if (timeCompare(prompt)) {
            // a comparison: tiles move to the later batch named (charts stay as they are; side-by-side charts are added afterwards)
            Integer later = latestBatch(p, ref);
            List<WidgetSpec> tiles = current.widgets().stream().filter(w -> w.type() == KPI).map(w -> later == null ? w
                    : w.withBatch(later).withBranch(branch != null ? branch : w.branchCode())).toList();
            // charts for what the question names ("offers and packages"), new ones first so a full dashboard keeps them
            List<WidgetSpec> asked = new ArrayList<>();
            for (WidgetSpec w : rules(prompt, ref).widgets()) {
                boolean dup = current.widgets().stream().anyMatch(x -> x.metric().equals(w.metric()) && x.dimension() == w.dimension())
                        || asked.stream().anyMatch(x -> x.metric().equals(w.metric()) && x.dimension() == w.dimension());
                if (!dup && w.type() != KPI) asked.add(w);
            }
            List<WidgetSpec> out = new ArrayList<>(tiles);
            out.addAll(asked);
            out.addAll(current.widgets().stream().filter(w -> w.type() != KPI).toList());
            return new DashboardSpec(baseTitle(current.title()) + (later != null ? " · batch " + later : ""), current.summary(), out);
        }
        Integer batch = batch(p, ref);
        // "only TCS", "sirf girls", "hard problems only": the dashboard on screen narrowed to them; a number that cannot be narrowed
        // that way leaves (it would stay a total)
        List<Filter> asked = FilterValues.inQuestion(prompt, ref, current.widgets().stream().anyMatch(w -> w.metric().startsWith("code_")));
        if (!asked.isEmpty()) {
            List<WidgetSpec> narrowed = new ArrayList<>();
            for (WidgetSpec w : current.widgets()) {
                WidgetSpec n = withFilters(w, asked);
                if (n != null) narrowed.add(batch != null ? n.withBatch(batch) : n);
            }
            if (!narrowed.isEmpty()) return new DashboardSpec(current.title(), current.summary(), narrowed);
        }
        // "only between 1 Jan and 31 Mar 2026", "sirf March 2026": the dashboard on screen limited to that period
        if (DateRanges.find(prompt) != null) {
            List<WidgetSpec> scoped = current.widgets().stream().map(w -> w.withBatch(batch != null ? batch : w.batchYear())
                    .withBranch(branch != null ? branch : w.branchCode())).toList();
            DashboardSpec dated = withPeriod(new DashboardSpec(current.title(), current.summary(), scoped), periodOf(prompt));
            return dated.widgets().isEmpty() ? dated : new DashboardSpec(baseTitle(current.title()) + (batch != null ? " · batch " + batch : "")
                    + (branch != null ? " · " + branch : ""), current.summary(), dated.widgets());
        }
        if (batch == null && branch == null) {
            DashboardSpec extra = rules(prompt, ref);
            List<WidgetSpec> added = new ArrayList<>();
            for (WidgetSpec w : extra.widgets()) {
                boolean dup = current.widgets().stream().anyMatch(x -> x.metric().equals(w.metric()) && x.dimension() == w.dimension());
                if (!dup && w.type() != KPI) added.add(w);
            }
            // the new charts first, so a full dashboard drops its oldest charts rather than what was just asked for
            List<WidgetSpec> merged = new ArrayList<>(current.widgets().stream().filter(x -> x.type() == KPI).toList());
            merged.addAll(added);
            merged.addAll(current.widgets().stream().filter(x -> x.type() != KPI).toList());
            return new DashboardSpec(current.title(), current.summary(), merged);
        }
        List<WidgetSpec> out = current.widgets().stream().map(w -> w.withBatch(batch != null ? batch : w.batchYear())
                .withBranch(branch != null ? branch : w.branchCode())).toList();
        String scope = (batch != null ? " · batch " + batch : "") + (branch != null ? " · " + branch : "");
        return new DashboardSpec(baseTitle(current.title()) + scope, current.summary(), out);
    }

    /** A period as {@link DateRanges#label} writes it: "Mar 2026", "1 Jan 2026 – 31 Oct 2026", "from 1 Aug 2026", "until 30 Sep 2026". */
    private static final String DATE_LABEL = "(?:(?:from|until) )?(?:\\d{1,2} )?[A-Z][a-z]{2} 20\\d{2}(?: – (?:\\d{1,2} )?[A-Z][a-z]{2} 20\\d{2})?";

    /** A title without the " · batch 2026 · COMP" scope a previous follow-up added, so scopes never pile up. */
    static String baseTitle(String title) {
        return title == null ? "Placement overview" : title.replaceAll("(\\s·\\s(batch \\d{4}|[A-Z]{2,8}|" + DATE_LABEL + "))+$", "");
    }

    /** The latest batch year named in a question (for "2026 vs 2027", 2027). */
    private static Integer latestBatch(String p, CollegeRef ref) {
        Matcher m = YEAR.matcher(p);
        Integer best = null;
        while (m.find()) {
            int y = Integer.parseInt(m.group(1));
            if (ref.batches().contains(y) && (best == null || y > best)) best = y;
        }
        return best;
    }

    // ------------------------------------------------------------------ helpers

    private static WidgetSpec kpi(String title, String metric, Integer batch, String branch) {
        return new WidgetSpec(null, title, KPI, metric, NONE, batch, branch, null, null, null, "sm");
    }

    private static WidgetSpec chart(String title, WidgetType type, String metric, Dimension dim, Integer batch, String branch, String size) {
        return new WidgetSpec(null, title, type, metric, dim, batch, branch, null, null, null, size);
    }

    private static boolean has(String p, String... words) {
        for (String w : words) if (p.contains(w)) return true;
        return false;
    }

    private static Integer batch(String p, CollegeRef ref) {
        Matcher m = YEAR.matcher(p);
        while (m.find()) {
            int y = Integer.parseInt(m.group(1));
            if (ref.batches().contains(y)) return y;
        }
        return null;
    }

}
