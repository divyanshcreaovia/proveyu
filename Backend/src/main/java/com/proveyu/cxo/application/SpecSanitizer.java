package com.proveyu.cxo.application;

import com.fasterxml.jackson.databind.JsonNode;
import com.proveyu.cxo.domain.CxoModel.DashboardSpec;
import com.proveyu.cxo.domain.CxoModel.Dimension;
import com.proveyu.cxo.domain.CxoModel.Filter;
import com.proveyu.cxo.domain.CxoModel.Unit;
import com.proveyu.cxo.domain.CxoModel.WidgetSpec;
import com.proveyu.cxo.domain.CxoModel.WidgetType;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import static com.proveyu.cxo.domain.CxoModel.Dimension.*;
import static com.proveyu.cxo.domain.CxoModel.WidgetType.*;

/**
 * Turns whatever the model (or a client) sends into a spec the backend can run: unknown metrics are dropped, every dimension,
 * chart type, branch, batch, date and limit is checked against the catalog and the college's own reference data.
 */
@Component
@RequiredArgsConstructor
public class SpecSanitizer {

    static final int MAX_WIDGETS = 12;
    private static final Set<Dimension> FEW_CATEGORIES = Set.of(STATUS, TYPE, CTC_BAND, DIFFICULTY, STAGE, TIER, ROUND, LANGUAGE, GENDER, CGPA_BAND,
            BACKLOG, TENTH_BAND, TWELFTH_BAND, ROLE, SEMESTER, GAP, MODE, SOURCE, REASON, READINESS, ACTION, ENGAGEMENT, SCORE_BAND, PROCTOR);

    private final MetricCatalog catalog;

    /**
     * Reference data of the signed-in college, read from its own records (nothing about any college is written in the code): branch
     * codes with their names, batch years, recruiters, tiers, and the Code ground topics. Used to read questions and check filters.
     */
    public record CollegeRef(List<String> branches, List<Integer> batches, Map<String, String> branchNames, List<String> companies,
                             List<String> tiers, List<String> topics) {
        public CollegeRef {
            branches = branches == null ? List.of() : List.copyOf(branches);
            batches = batches == null ? List.of() : List.copyOf(batches);
            branchNames = branchNames == null ? Map.of() : Map.copyOf(branchNames);
            companies = companies == null ? List.of() : List.copyOf(companies);
            tiers = tiers == null ? List.of() : List.copyOf(tiers);
            topics = topics == null ? List.of() : List.copyOf(topics);
        }

        /** Only branch codes and batches (tests, simple callers). */
        public CollegeRef(List<String> branches, List<Integer> batches) {
            this(branches, batches, Map.of(), List.of(), List.of(), List.of());
        }

        /** The college's reference data from the database. */
        public static CollegeRef load(org.springframework.jdbc.core.JdbcTemplate jdbc, java.util.UUID collegeId) {
            String c = collegeId.toString();
            Map<String, String> names = new java.util.LinkedHashMap<>();
            jdbc.query("select code, name from college_branches where college_id = ? order by code",
                    rs -> { names.put(rs.getString("code"), rs.getString("name") == null ? "" : rs.getString("name")); }, c);
            java.util.Set<Integer> batches = new java.util.TreeSet<>(jdbc.queryForList(
                    "select grad_year from college_batches where college_id = ? and grad_year is not null", Integer.class, c));
            batches.addAll(jdbc.queryForList("select distinct batch_year from college_students where college_id = ? and deleted_at is null"
                    + " and batch_year is not null", Integer.class, c));
            List<String> companies = jdbc.queryForList("select distinct name from college_companies where college_id = ? and name is not null"
                    + " order by name", String.class, c);
            List<String> tiers = jdbc.queryForList("select name from college_tiers where college_id = ? and name is not null order by tier_rank",
                    String.class, c);
            List<String> topics = jdbc.queryForList("select title from code_ground_topics where title is not null order by position, title", String.class);
            return new CollegeRef(new ArrayList<>(names.keySet()), new ArrayList<>(batches), names, companies, tiers, topics);
        }
    }

    public DashboardSpec fromJson(JsonNode n, CollegeRef ref) {
        List<WidgetSpec> widgets = new ArrayList<>();
        for (JsonNode w : n.path("widgets")) {
            widgets.add(new WidgetSpec(null, text(w, "title"), enumOf(WidgetType.class, text(w, "type")), text(w, "metric"),
                    enumOf(Dimension.class, text(w, "dimension")), w.path("batchYear").isNumber() ? w.path("batchYear").asInt() : null,
                    text(w, "branchCode"), date(text(w, "from")), date(text(w, "to")), w.path("limit").isNumber() ? w.path("limit").asInt() : null,
                    text(w, "size"), years(w.path("batches")), filters(w.path("filters"))));
        }
        return clean(new DashboardSpec(text(n, "title"), text(n, "summary"), widgets), ref);
    }

    /** A clean spec: valid widgets only, ids w1..wN, KPI tiles first. Empty widgets list means nothing usable was asked for. */
    public DashboardSpec clean(DashboardSpec in, CollegeRef ref) {
        List<WidgetSpec> kpis = new ArrayList<>(), charts = new ArrayList<>();
        Map<String, Integer> seen = new HashMap<>(); // same numbers twice add nothing: keep the first, under a neutral title
        if (in.widgets() != null) {
            for (WidgetSpec w : in.widgets()) {
                if (kpis.size() + charts.size() >= MAX_WIDGETS) break;
                WidgetSpec c = widget(w, ref);
                if (c == null) continue;
                List<WidgetSpec> list = c.type() == KPI ? kpis : charts;
                String sameData = c.metric() + '|' + c.dimension() + '|' + c.batchYear() + '|' + c.batches() + '|' + c.branchCode() + '|' + c.from() + '|' + c.to()
                        + '|' + c.filters();
                Integer at = seen.get(sameData);
                if (at != null) {
                    WidgetSpec first = list.get(at);
                    if (!first.title().equalsIgnoreCase(c.title())) list.set(at, first.withTitle(autoTitle(first)));
                    continue;
                }
                seen.put(sameData, list.size());
                list.add(c);
            }
        }
        List<WidgetSpec> all = new ArrayList<>();
        all.addAll(kpis);
        all.addAll(pairHalves(charts));
        List<WidgetSpec> numbered = new ArrayList<>();
        for (int i = 0; i < all.size(); i++) {
            numbered.add(all.get(i).withId("w" + (i + 1)));
        }
        String title = trim(in.title(), 120);
        return new DashboardSpec(title == null ? "Placement overview" : title, trim(in.summary(), 400), numbered);
    }

    /**
     * For numbers of a dashboard already on screen (live refresh, summary): every widget is validated on its own exactly as in
     * {@link #clean}, but keeps the id the client sent and nothing is merged, added or reordered, so each number lands on the widget
     * that asked for it (even when a filter is no longer valid and two widgets end up asking the same thing). Invalid widgets are
     * left out.
     */
    public List<WidgetSpec> forRun(DashboardSpec in, CollegeRef ref) {
        List<WidgetSpec> out = new ArrayList<>();
        java.util.Set<String> ids = new java.util.HashSet<>();
        if (in == null || in.widgets() == null) return out;
        int n = 0;
        for (WidgetSpec w : in.widgets()) {
            if (out.size() >= MAX_WIDGETS) break;
            n++;
            WidgetSpec c = widget(w, ref);
            if (c == null) continue;
            String id = w.id() != null && !w.id().isBlank() && ids.add(w.id()) ? w.id() : "w" + n;
            ids.add(id);
            out.add(c.withId(id));
        }
        return out;
    }

    private WidgetSpec widget(WidgetSpec w, CollegeRef ref) {
        if (w == null) return null;
        MetricCatalog.Def d = catalog.find(w.metric()).orElse(null);
        if (d == null) return null;
        List<Dimension> allowed = catalog.dimensions(d);
        Dimension dim = w.dimension() != null && allowed.contains(w.dimension()) ? w.dimension() : null;
        WidgetType type = w.type();
        if (type == KPI && allowed.contains(NONE)) dim = NONE; // a KPI tile is one number, whatever split came with it
        if (dim == null) dim = type == KPI && allowed.contains(NONE) ? NONE : allowed.stream().filter(x -> x != NONE).findFirst().orElse(NONE);

        // chart type must fit the dimension
        if (dim == NONE) type = KPI;
        else if (dim == STUDENT) type = TABLE; // a list of names is read, not charted
        else if (type == null || type == KPI) type = dim == MONTH ? LINE : FEW_CATEGORIES.contains(dim) ? DONUT : BAR;
        else if ((type == LINE || type == AREA) && dim != MONTH) type = BAR;
        else if (type == DONUT && dim == MONTH) type = LINE;
        // a donut shows parts of a whole: only counts over a few categories (rates, averages and funnel stages do not add up).
        // Checked last, so it also applies to the type picked by default above.
        if (type == DONUT && (d.unit() != Unit.COUNT || catalog.isFunnel(d) || !FEW_CATEGORIES.contains(dim))) type = BAR;

        // A year the user asked for is kept even when the college has no such batch: the numbers then come back empty ("no data"),
        // never the other batches' numbers. Only an impossible year is dropped.
        Integer batch = validYear(w.batchYear()) ? w.batchYear() : null;
        List<Integer> batches = null;
        if ((dim == BATCH || dim == YEAR) && w.batches() != null) {
            batches = w.batches().stream().filter(SpecSanitizer::validYear).distinct().sorted().limit(8).toList();
            if (batches.isEmpty()) batches = null;
        }
        if (batches != null) batch = null; // a set of years replaces a single one
        String branch = null;
        if (w.branchCode() != null && !w.branchCode().strip().matches("(?i)|all|all branches|any|none|-|\\*|whole college")) {
            branch = BranchNames.resolve(w.branchCode(), ref); // "CSE" from the model is this college's COMP
            // a branch the college does not have (renamed or removed since a dashboard was saved): no numbers, never the whole college's
            if (branch == null) return null;
            // a number kept for the whole college (drives, recruiters) cannot be shown for one branch: not this widget
            if (branch != null && d.branchCol() == null && !catalog.isFunnel(d)) return null;
        }
        LocalDate from = w.from(), to = w.to();
        if (from != null && to != null && from.isAfter(to)) { LocalDate t = from; from = to; to = t; }
        // "up to today" would hide what is already scheduled (upcoming drives, interviews): an open end means "until now and beyond"
        // (a whole calendar period asked for keeps its end: "2026" must not show 2027's scheduled drives, "this month" not next month's
        // interviews; a rolling "last 12 months" starts mid-month and keeps its end open, also when today happens to be a month end)
        boolean wholePeriod = from != null && to != null && (from.equals(to)                                  // "today"
                || from.getDayOfMonth() == 1 && to.getDayOfMonth() == to.lengthOfMonth()                            // months, years
                || from.getDayOfWeek() == java.time.DayOfWeek.MONDAY && to.equals(from.plusDays(6)));               // "this week"
        // only an end of exactly today is opened ("last 30 days"); a later end someone named ("to 31/12/2026") is kept as written
        if (to != null && to.equals(LocalDate.now()) && dim != MONTH && !wholePeriod) to = null;
        if (dim == MONTH && from != null) { // a trend spans at most 24 months, so every month still fits on the axis
            LocalDate end = to != null ? to : LocalDate.now();
            if (from.isBefore(end.withDayOfMonth(1).minusMonths(23))) from = end.withDayOfMonth(1).minusMonths(23);
        }
        // filters: every value checked against the college's records; a widget whose metric cannot apply a filter is left out
        // (its number would be the total under a filtered title)
        Map<Dimension, Filter> filters = new java.util.LinkedHashMap<>();
        for (Filter f : w.filters()) {
            Filter c = filter(f, ref);
            if (c == null) continue;
            if (!catalog.filterable(d, c)) return null;
            filters.merge(c.dimension(), c, SpecSanitizer::merge);
        }
        List<Filter> kept = new ArrayList<>(filters.values());
        String size = type == KPI ? "sm" : dim == STUDENT ? "lg" : "lg".equals(w.size()) || "md".equals(w.size()) ? w.size() : "md";
        String title = trim(w.title(), 80);
        if (title == null || !TitleCheck.fits(title, d.key(), d.unit(), dim, filters.keySet())) title = autoTitle(d.label(), dim);
        title = withFilterNames(title, kept);
        return new WidgetSpec(null, title, type, d.key(), dim, batch, branch, from, to,
                limit(dim, w.limit()), size, batches,
                kept);
    }

    /** The groups a chart asks for: none for a single number or a trend, every group of a complete split unless a top N was asked, else top 10 (at most 20). */
    private static Integer limit(Dimension dim, Integer asked) {
        if (dim == NONE || dim == MONTH) return null;
        if (dim == STUDENT) return MetricCatalog.clamp(asked, 3, 50, 50);
        if (MetricCatalog.COMPLETE.contains(dim)) return asked == null ? null : Integer.valueOf(MetricCatalog.clamp(asked, 3, 500, 500));
        return MetricCatalog.clamp(asked, 3, 20, 10);
    }

    /** CGPA bands as the catalog labels them. */
    private static final List<String> CGPA_BANDS = List.of("Below 6", "6-7", "7-8", "8-9", "9 and above", "No CGPA");

    /** One filter with its values as this college stores them; null when nothing usable is left. */
    static Filter filter(Filter f, CollegeRef ref) {
        if (f == null || f.dimension() == null || !MetricCatalog.FILTERABLE.contains(f.dimension())) return null;
        if (f.isRange()) { // CGPA out of 10, package in LPA, 10th / 12th in percent
            if (!Filter.RANGES.contains(f.dimension())) return null;
            double top = f.dimension() == CGPA_BAND ? 10 : f.dimension() == CTC_BAND ? 1000 : 100;
            Double lo = f.min() == null ? null : Math.max(0, Math.min(top, f.min())), hi = f.max() == null ? null : Math.max(0, Math.min(top, f.max()));
            if (lo != null && hi != null && lo > hi) { Double t = lo; lo = hi; hi = t; }
            return Filter.range(f.dimension(), lo, hi);
        }
        java.util.LinkedHashSet<String> values = new java.util.LinkedHashSet<>();
        for (String raw : f.values()) {
            if (raw == null || raw.isBlank() || values.size() >= 10) continue;
            String v = f.dimension() == CGPA_BAND ? CGPA_BANDS.stream().filter(b -> b.equalsIgnoreCase(raw.strip())).findFirst().orElse(null)
                    : FilterValues.resolve(f.dimension(), raw, ref);
            // a recruiter, tier or topic not on record is kept as written: its numbers are then 0 (which is the truth) and a note says so
            if (v == null && Set.of(COMPANY, TIER, TOPIC).contains(f.dimension())) v = trim(raw, 100);
            if (v != null) values.add(v);
        }
        return values.isEmpty() ? null : new Filter(f.dimension(), new ArrayList<>(values), null, null);
    }

    private static Filter merge(Filter a, Filter b) {
        if (a.isRange() || b.isRange()) { // both bounds, the narrower of each
            Double lo = a.min() == null ? b.min() : b.min() == null ? a.min() : Math.max(a.min(), b.min());
            Double hi = a.max() == null ? b.max() : b.max() == null ? a.max() : Math.min(a.max(), b.max());
            return Filter.range(a.dimension(), lo, hi);
        }
        List<String> v = new ArrayList<>(a.values());
        b.values().forEach(x -> { if (!v.contains(x)) v.add(x); });
        return new Filter(a.dimension(), v, null, null);
    }

    /** A filtered widget always says what it is filtered to: "Offers · Tata Consultancy Services", "Problems solved · Hard". */
    static String withFilterNames(String title, List<Filter> filters) {
        StringBuilder t = new StringBuilder(title);
        String lower = title.toLowerCase(Locale.ROOT);
        for (Filter f : filters) {
            boolean named = f.isRange() ? lower.contains(f.describe().toLowerCase(Locale.ROOT))
                    : f.values().stream().allMatch(v -> lower.contains(v.toLowerCase(Locale.ROOT)) || lower.contains(Filter.typeName(v).toLowerCase(Locale.ROOT)));
            if (!named) t.append(" · ").append(f.describe());
        }
        return t.length() > 160 ? t.substring(0, 160) : t.toString();
    }

    /** Recruiters, tiers and topics a dashboard is filtered to that are not in the college's records (their numbers are 0). */
    public static List<String> unknownValues(DashboardSpec spec, CollegeRef ref) {
        java.util.LinkedHashSet<String> out = new java.util.LinkedHashSet<>();
        for (WidgetSpec w : spec.widgets()) {
            for (Filter f : w.filters()) {
                List<String> known = f.dimension() == COMPANY ? ref.companies() : f.dimension() == TIER ? ref.tiers() : f.dimension() == TOPIC ? ref.topics() : null;
                if (known == null) continue;
                for (String v : f.values()) if (known.stream().noneMatch(k -> k.equals(v))) out.add(v);
            }
        }
        return new ArrayList<>(out);
    }

    private String autoTitle(WidgetSpec w) {
        return autoTitle(catalog.find(w.metric()).map(MetricCatalog.Def::label).orElse(w.title()), w.dimension());
    }

    private static String autoTitle(String label, Dimension dim) {
        String by = switch (dim) {
            case TENTH_BAND -> "10th percentage"; case TWELFTH_BAND -> "12th percentage"; case BACKLOG -> "backlogs"; case CGPA_BAND -> "CGPA band";
            case CTC_BAND -> "package"; case TYPE -> "type";
            default -> dim.name().toLowerCase(Locale.ROOT).replace('_', ' ');
        };
        return dim == NONE ? label : dim == MONTH ? label + " per month" : label + " by " + by;
    }

    /** Half-width charts sit two to a row; one left alone (next to a full-width chart or at the end) becomes full width. */
    static List<WidgetSpec> pairHalves(List<WidgetSpec> charts) {
        List<WidgetSpec> out = new ArrayList<>(charts);
        Integer open = null;
        for (int i = 0; i < out.size(); i++) {
            if ("md".equals(out.get(i).size())) open = open == null ? i : null;
            else if (open != null) { out.set(open, full(out.get(open))); open = null; }
        }
        if (open != null) out.set(open, full(out.get(open)));
        return out;
    }

    private static WidgetSpec full(WidgetSpec w) {
        return w.withSize("lg");
    }

    // ------------------------------------------------------------------ helpers

    private static String text(JsonNode n, String field) {
        JsonNode v = n.path(field);
        if (v.isMissingNode() || v.isNull()) return null;
        String s = v.asText().trim();
        return s.isEmpty() || "null".equalsIgnoreCase(s) ? null : s;
    }

    private static <E extends Enum<E>> E enumOf(Class<E> type, String v) {
        if (v == null) return null;
        try {
            return Enum.valueOf(type, v.trim().toUpperCase(Locale.ROOT).replace('-', '_').replace(' ', '_'));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private static LocalDate date(String v) {
        if (v == null) return null;
        try {
            return LocalDate.parse(v.length() > 10 ? v.substring(0, 10) : v);
        } catch (Exception e) {
            return null;
        }
    }

    static boolean validYear(Integer y) {
        return y != null && y >= 2000 && y <= 2100;
    }

    /** Filters as JSON: [{"dimension": "COMPANY", "values": ["TCS"]}, {"dimension": "CGPA_BAND", "min": 8}]. */
    private static List<Filter> filters(JsonNode n) {
        if (n == null || !n.isArray()) return null;
        List<Filter> out = new ArrayList<>();
        for (JsonNode f : n) {
            String dim = text(f, "dimension");
            if (dim != null && dim.equalsIgnoreCase("CGPA")) dim = "CGPA_BAND";
            if (dim != null && (dim.equalsIgnoreCase("CTC") || dim.equalsIgnoreCase("PACKAGE"))) dim = "CTC_BAND";
            if (dim != null && dim.equalsIgnoreCase("BACKLOGS")) dim = "BACKLOG";
            Dimension d = enumOf(Dimension.class, dim);
            if (d == null) continue;
            List<String> values = new ArrayList<>();
            JsonNode v = f.path("values");
            if (v.isArray()) for (JsonNode x : v) { if (x.isValueNode() && !x.asText().isBlank()) values.add(x.asText()); }
            else if (v.isValueNode() && !v.asText().isBlank()) values.add(v.asText());
            Double min = f.path("min").isNumber() ? f.path("min").asDouble() : null, max = f.path("max").isNumber() ? f.path("max").asDouble() : null;
            out.add(new Filter(d, values, min, max));
        }
        return out;
    }

    private static List<Integer> years(JsonNode n) {
        if (n == null || !n.isArray()) return null;
        List<Integer> out = new ArrayList<>();
        for (JsonNode y : n) if (y.isNumber()) out.add(y.asInt());
        return out.isEmpty() ? null : out;
    }

    private static String trim(String s, int max) {
        if (s == null || s.isBlank()) return null;
        String t = s.strip();
        return t.length() > max ? t.substring(0, max) : t;
    }
}
