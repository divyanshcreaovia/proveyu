package com.proveyu.cxo.domain;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Types of the CXO module: the dashboard spec the AI fills in, widget data, the metric catalog and the request bodies. */
public final class CxoModel {
    private CxoModel() {}

    /** How a widget is drawn. KPI = one number; LINE / AREA need the MONTH dimension. */
    public enum WidgetType { KPI, BAR, COLUMN, LINE, AREA, DONUT, TABLE }

    /** What a widget is grouped by. NONE = a single number. */
    public enum Dimension { NONE, BRANCH, BATCH, MONTH, COMPANY, STATUS, TYPE, TIER, CTC_BAND, TEST, DIFFICULTY, STAGE, ROUND, STUDENT, ANNOUNCEMENT, JOB, YEAR, LANGUAGE, GENDER, CGPA_BAND, TOPIC,
        /** students with / without active backlogs */ BACKLOG, /** class 10 percentage bands */ TENTH_BAND, /** class 12 percentage bands */ TWELFTH_BAND,
        /** campus examination portal (V56-V63): an exam round */ CYCLE, SUBJECT, LAB, SECTION, SEMESTER, /** staff role */ ROLE, PROGRAMME, /** an exam notice */ NOTICE,
        /** degree of the student */ DEGREE, /** gap years band */ GAP, /** a drive */ DRIVE, /** online / offline / hybrid */ MODE, LOCATION, /** where an application or credit came from */ SOURCE,
        /** interview panel */ PANEL, INDUSTRY, /** why an attempt was auto-submitted */ REASON, /** AI interview readiness */ READINESS, ACTION, ACTOR,
        /** exam score band */ SCORE_BAND, /** proctoring options of an exam paper */ PROCTOR, /** tests / code practice of a student */ ENGAGEMENT }

    public enum Unit { COUNT, PERCENT, LPA, SCORE, CGPA }

    // ------------------------------------------------------------------ dashboard spec (what the AI returns, what is saved)

    /**
     * Only some of the rows count: one or more values of a split ("TCS", "Female", "Hard", "Graphs", "INTERNSHIP"), or a range
     * ({@code min} / {@code max}, both inclusive) of a number: CGPA (CGPA_BAND, out of 10), package (CTC_BAND, in LPA), class 10 or
     * 12 percentage (TENTH_BAND, TWELFTH_BAND). A widget is only ever drawn with a filter its metric can apply, so a filtered number
     * is never a total in disguise.
     */
    public record Filter(Dimension dimension, List<String> values, Double min, Double max) {
        public Filter {
            values = values == null ? List.of() : List.copyOf(values);
        }

        public static Filter of(Dimension dimension, String... values) {
            return new Filter(dimension, List.of(values), null, null);
        }

        public static Filter cgpa(Double min, Double max) {
            return new Filter(Dimension.CGPA_BAND, List.of(), min, max);
        }

        public static Filter range(Dimension dimension, Double min, Double max) {
            return new Filter(dimension, List.of(), min, max);
        }

        /** The splits whose filter can be a range of numbers. */
        public static final java.util.Set<Dimension> RANGES = java.util.EnumSet.of(Dimension.CGPA_BAND, Dimension.CTC_BAND, Dimension.TENTH_BAND, Dimension.TWELFTH_BAND);

        public boolean isRange() {
            return min != null || max != null;
        }

        /** How the filter reads in a title or a note: "TCS", "Female", "Easy or Hard", "CGPA 8 and above", "10 LPA and above", "Internship". */
        public String describe() {
            if (isRange()) {
                String lo = min == null ? null : plain(min), hi = max == null ? null : plain(max);
                String pre = switch (dimension) { case CTC_BAND -> ""; case TENTH_BAND -> "10th "; case TWELFTH_BAND -> "12th "; default -> "CGPA "; };
                String unit = switch (dimension) { case CTC_BAND -> " LPA"; case TENTH_BAND, TWELFTH_BAND -> "%"; default -> ""; };
                return lo != null && hi != null ? pre + lo + " to " + hi + unit : lo != null ? pre + lo + unit + " and above" : pre + "up to " + hi + unit;
            }
            if (dimension == Dimension.TYPE) return String.join(" or ", values.stream().map(Filter::typeName).toList());
            return String.join(" or ", values);
        }

        /** A drive / offer type as people say it: "INTERNSHIP" -> "Internship", "ON_CAMPUS" -> "On campus", "PPO" stays. */
        public static String typeName(String v) {
            if (v == null || v.isBlank() || v.equals("PPO")) return v;
            String s = v.replace('_', ' ').toLowerCase(java.util.Locale.ROOT);
            return Character.toUpperCase(s.charAt(0)) + s.substring(1);
        }

        private static String plain(double v) {
            return java.math.BigDecimal.valueOf(v).stripTrailingZeros().toPlainString();
        }
    }

    /**
     * One widget. Filters are optional; the college is never part of the spec (it always comes from the signed-in account).
     *
     * @param size    sm (KPI tile), md (half row), lg (full row)
     * @param batches several batch years side by side (with dimension BATCH or YEAR)
     * @param filters only the rows that match every filter count
     */
    public record WidgetSpec(String id, String title, WidgetType type, String metric, Dimension dimension, Integer batchYear,
                             String branchCode, LocalDate from, LocalDate to, Integer limit, String size, List<Integer> batches,
                             List<Filter> filters) {
        public WidgetSpec {
            filters = filters == null ? List.of() : List.copyOf(filters);
        }

        /** A new widget: no set of years, no filters. */
        public WidgetSpec(String id, String title, WidgetType type, String metric, Dimension dimension, Integer batchYear,
                          String branchCode, LocalDate from, LocalDate to, Integer limit, String size) {
            this(id, title, type, metric, dimension, batchYear, branchCode, from, to, limit, size, null, null);
        }

        // copies with one thing changed: everything else, filters included, is kept
        public WidgetSpec withId(String v) { return new WidgetSpec(v, title, type, metric, dimension, batchYear, branchCode, from, to, limit, size, batches, filters); }
        public WidgetSpec withTitle(String v) { return new WidgetSpec(id, v, type, metric, dimension, batchYear, branchCode, from, to, limit, size, batches, filters); }
        public WidgetSpec withMetric(String v) { return new WidgetSpec(id, title, type, v, dimension, batchYear, branchCode, from, to, limit, size, batches, filters); }
        public WidgetSpec withType(WidgetType v) { return new WidgetSpec(id, title, v, metric, dimension, batchYear, branchCode, from, to, limit, size, batches, filters); }
        public WidgetSpec withBatch(Integer v) { return new WidgetSpec(id, title, type, metric, dimension, v, branchCode, from, to, limit, size, batches, filters); }
        public WidgetSpec withBranch(String v) { return new WidgetSpec(id, title, type, metric, dimension, batchYear, v, from, to, limit, size, batches, filters); }
        public WidgetSpec withDates(LocalDate f, LocalDate t) { return new WidgetSpec(id, title, type, metric, dimension, batchYear, branchCode, f, t, limit, size, batches, filters); }
        public WidgetSpec withLimit(Integer v) { return new WidgetSpec(id, title, type, metric, dimension, batchYear, branchCode, from, to, v, size, batches, filters); }
        public WidgetSpec withSize(String v) { return new WidgetSpec(id, title, type, metric, dimension, batchYear, branchCode, from, to, limit, v, batches, filters); }
        public WidgetSpec withBatches(List<Integer> v) { return new WidgetSpec(id, title, type, metric, dimension, batchYear, branchCode, from, to, limit, size, v, filters); }
        public WidgetSpec withFilters(List<Filter> v) { return new WidgetSpec(id, title, type, metric, dimension, batchYear, branchCode, from, to, limit, size, batches, v); }

        /** The filter on one dimension, or null. */
        public Filter filter(Dimension d) {
            return filters.stream().filter(f -> f.dimension() == d).findFirst().orElse(null);
        }
    }

    public record DashboardSpec(@Size(max = 200) String title, @Size(max = 500) String summary, @Valid @Size(max = 12) List<WidgetSpec> widgets) {}

    // ------------------------------------------------------------------ results

    /** Data of one widget: a single value (KPI) or labels with values (charts and tables). */
    /**
     * Numbers for one widget. A KPI filtered to a batch or a date range also carries the same number for the previous batch or the
     * same period a year earlier ({@code previous}, described by {@code previousLabel}), so the change can be shown.
     */
    /** @param groups how many groups the split has in all, when a ranking shows only its top ones ("top 10 of 34"); else null */
    public record WidgetData(String widgetId, Unit unit, Double value, List<String> labels, List<Double> values, Double previous,
                             String previousLabel, Integer groups) {
        public WidgetData(String widgetId, Unit unit, Double value, List<String> labels, List<Double> values) {
            this(widgetId, unit, value, labels, values, null, null, null);
        }

        public WidgetData(String widgetId, Unit unit, Double value, List<String> labels, List<Double> values, Double previous, String previousLabel) {
            this(widgetId, unit, value, labels, values, previous, previousLabel, null);
        }
    }

    public record Insight(String headline, List<String> bullets) {}

    // ------------------------------------------------------------------ drill-down, changes, forecast, benchmark, sharing

    /** One student behind a number. */
    public record DrillRow(String name, String roll, String branch, Integer batch, Double cgpa, String status, boolean placed) {}

    /** @param truncated more students exist than are listed; @param note why there is no list (when there is none) */
    public record Drill(List<DrillRow> rows, boolean truncated, String note) {}

    public record DrillRequest(@NotNull @Valid WidgetSpec widget, @Size(max = 200) String label) {}

    /** One number compared with the period before it. */
    public record Change(String key, String label, Unit unit, Double current, Double previous, boolean higherIsBetter) {}

    public record NameCount(String name, double count) {}

    public record ChangeReport(int days, String from, String to, String previousFrom, String previousTo, List<Change> changes,
                               List<NameCount> topCompanies, List<String> highlights) {}

    public record ForecastPoint(String month, Integer placed, Integer low, Integer base, Integer high) {}

    /**
     * A rough projection of one batch's placements to a date. {@code confidence} is LOW when too few placements happened recently;
     * {@code lastYear} says where the batch before it stood on the same date and where it ended.
     */
    public record Forecast(int batch, String asOf, String until, int eligible, int placed, double placedPercent, int recent30, int recent60, int recent90,
                           double perMonthLow, double perMonthBase, double perMonthHigh, int projectedLow, int projectedBase, int projectedHigh,
                           double projectedBasePercent, String confidence, List<ForecastPoint> series, String lastYear, List<String> notes) {}

    public record BenchmarkRow(String label, List<String> values, String note) {}

    public record Benchmark(int year, List<Integer> years, List<BenchmarkRow> rows, List<String> branchHeader, List<List<String>> branches,
                            List<String> notes) {}

    public record ShareRequest(@NotNull UUID dashboardId, Integer days) {}

    public record ShareLink(UUID id, UUID dashboardId, String token, String path, Instant expiresAt, Instant createdAt, int views, boolean revoked) {}

    /** What an outside reader sees: the board and its fresh numbers, never student names. */
    public record SharedBoard(String title, String college, String sharedBy, DashboardSpec spec, List<WidgetData> data, Insight insight,
                              Instant expiresAt, Instant generatedAt) {}

    /** Progress step shown while a dashboard is being built. */
    public record Status(String step, String message) {}

    /** The finished stream: the final spec (to save or refine) and how it was planned. */
    /** @param cached true when the plan came from the AI answer cache */
    /** @param notices plain-language notes about the data (a year that is not on record, nothing recorded yet), shown above the board */
    public record Done(DashboardSpec spec, String source, boolean cached, long durationMs, List<String> notices) {}

    // ------------------------------------------------------------------ catalog / profile

    public record MetricInfo(String key, String label, String description, Unit unit, List<Dimension> dimensions, boolean drillable) {}

    public record Catalog(List<MetricInfo> metrics, List<String> branches, List<Integer> batches, List<String> suggestions, boolean aiEnabled) {}

    public record Me(UUID userId, String fullName, String email, String designation, UUID collegeId, String collegeName) {}

    // ------------------------------------------------------------------ saved dashboards

    public record DashboardSummary(UUID id, String title, String prompt, int widgets, boolean pinned, Instant updatedAt) {}

    public record DashboardDetail(UUID id, String title, String prompt, DashboardSpec spec, boolean pinned, Instant updatedAt) {}

    // ------------------------------------------------------------------ requests

    /** @param current the dashboard on screen, sent with a follow-up such as "make it monthly" (optional) */
    public record GenerateRequest(@NotBlank @Size(max = 1000) String prompt, @Valid DashboardSpec current) {}

    public record RunRequest(@NotNull @Valid DashboardSpec spec) {}

    /** The AI summary of a dashboard's current numbers (cached per numbers, so it is only re-written when they change). */
    public record SummaryRequest(@Size(max = 2000) String prompt, @NotNull @Valid DashboardSpec spec) {}

    public record SaveRequest(@NotBlank @Size(max = 200) String title, @Size(max = 2000) String prompt, @NotNull @Valid DashboardSpec spec,
                              Boolean pinned) {}

    public record PinRequest(boolean pinned) {}

    // ------------------------------------------------------------------ platform admin: CXO accounts

    public record CxoUserRow(UUID userId, UUID memberId, String fullName, String email, String designation, UUID collegeId,
                             String collegeName, String status, boolean active, Instant lastLoginAt, Instant createdAt) {}

    public record CreateCxoRequest(@NotNull UUID collegeId, @NotBlank @Size(max = 150) String fullName, @NotBlank @Email @Size(max = 190) String email,
                                   @Size(max = 150) String designation, @NotBlank @Size(min = 8, max = 100) String password) {}
}
