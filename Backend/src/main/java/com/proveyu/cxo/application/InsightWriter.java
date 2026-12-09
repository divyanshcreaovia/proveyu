package com.proveyu.cxo.application;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.proveyu.cxo.domain.CxoModel.DashboardSpec;
import com.proveyu.cxo.domain.CxoModel.Dimension;
import com.proveyu.cxo.domain.CxoModel.Insight;
import com.proveyu.cxo.domain.CxoModel.Unit;
import com.proveyu.cxo.domain.CxoModel.WidgetData;
import com.proveyu.cxo.domain.CxoModel.WidgetSpec;
import com.proveyu.cxo.domain.CxoModel.WidgetType;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Writes the short "what this means" note above a dashboard. The model sees only aggregated numbers (counts, averages, labels such as
 * branch codes, months and company names), never student-level data. Without AI a factual note is built from the same numbers.
 */
@Component
@RequiredArgsConstructor
public class InsightWriter {

    private final CxoAiClient ai;
    private final ObjectMapper json;
    private final CxoAiCache cache;

    /** The summary for these numbers: from the cache when the same question gave the same numbers before, else from the model. */
    public Insight write(UUID collegeId, String question, DashboardSpec spec, Map<String, WidgetData> data) {
        ArrayNode facts = json.createArrayNode();
        for (WidgetSpec w : spec.widgets()) {
            WidgetData d = data.get(w.id());
            if (d == null) continue;
            ObjectNode f = facts.addObject().put("widget", w.title()).put("unit", d.unit().name().toLowerCase());
            if (!w.filters().isEmpty()) f.put("only", String.join("; ", w.filters().stream().map(x -> x.describe()).toList())); // "TCS", "Female"
            if (w.type() == WidgetType.KPI) {
                if (d.value() == null) f.putNull("value"); else f.put("value", d.value());
                if (d.previous() != null) f.put("previous_value", d.previous()).put("previous_is", d.previousLabel());
            } else if (w.dimension() == Dimension.STUDENT) {
                // names never leave the server; the row count is how many names the list shows (capped), not a total to quote
                f.put("note", "list of student names shown on screen, not a count; use the KPI widgets for totals")
                        .put("names_shown", d.labels().size());
            } else {
                ArrayNode pts = f.putArray("points");
                for (int i = 0; i < Math.min(15, d.labels().size()); i++) {
                    Double v = d.values().get(i);
                    ObjectNode pt = pts.addObject().put("label", d.labels().get(i));
                    if (v == null) pt.putNull("value"); else pt.put("value", v);
                }
            }
        }
        // a small, exact answer is said best by its own numbers (and costs the model nothing); the model writes for whole dashboards
        if (spec.widgets().size() <= 3) return facts(spec, data);
        String key = CxoAiCache.key("insight-v4", CxoAiCache.normalize(question), facts.toString());
        Optional<Insight> hit = cache.get(collegeId, CxoAiCache.Kind.INSIGHT, key).flatMap(this::read);
        if (hit.isPresent()) return hit.get();
        Optional<JsonNode> r = ai.json("""
                You are an analyst briefing a college principal. From the numbers given, write JSON only:
                {"headline": "one sentence, the single most important takeaway, max 22 words",
                 "bullets": ["2 or 3 short, specific observations or actions, each max 20 words, quoting the numbers"]}
                Use only the numbers given; never invent data. If the numbers are all zero or empty, say there is no data yet and what to do.
                Talk only about what the question asks. Never link numbers of different subjects (placements and coding practice, tests and
                packages) as cause and effect. A previous_value is the batch before (or the same period last year), named in previous_is:
                compare with it only where it is given, naming it as previous_is says (e.g. "against batch 2025"); never write a placeholder.
                NAAC / NIRF / accreditation questions are answered by these placement figures (they are the placement part of those reports).
                A widget with "only" counts only those rows (e.g. only TCS, only female students): say so whenever you quote it.
                If the numbers shown do not answer the question, say what they do show.
                Plain business English, Indian context (LPA for salaries), no markdown.""",
                "Question: " + question + "\nNumbers: " + facts, 0.3);
        if (r.isPresent() && r.get().hasNonNull("headline")) {
            List<String> bullets = new ArrayList<>();
            for (JsonNode b : r.get().path("bullets")) if (b.isTextual() && !b.asText().isBlank() && bullets.size() < 3) bullets.add(b.asText().strip());
            Insight insight = new Insight(r.get().path("headline").asText().strip(), bullets);
            try {
                cache.put(collegeId, CxoAiCache.Kind.INSIGHT, key, json.writeValueAsString(insight));
            } catch (Exception ignored) {
                // not cached: the next request asks the model again
            }
            return insight;
        }
        return facts(spec, data);
    }

    private Optional<Insight> read(String s) {
        try {
            return Optional.of(json.readValue(s, Insight.class));
        } catch (Exception e) {
            return Optional.empty();
        }
    }

    /** Factual note without AI: the KPI values (with the batch before), the top and bottom of each ranking, comparisons, the busiest month. */
    /** A label as the chart shows it: "2026-11" is "Nov 2026", "MULTIPLE_FACES" is "Multiple faces" (branch codes stay as they are). */
    static String label(String raw, Dimension dim) {
        if (raw == null) return "";
        if (dim == Dimension.MONTH && raw.matches("\\d{4}-\\d{2}")) {
            java.time.YearMonth m = java.time.YearMonth.parse(raw);
            return m.getMonth().getDisplayName(java.time.format.TextStyle.SHORT, java.util.Locale.ENGLISH) + " " + m.getYear();
        }
        if (raw.matches("[A-Z_]+") && dim != Dimension.BRANCH && raw.length() > 3) return raw.charAt(0) + raw.substring(1).toLowerCase(java.util.Locale.ROOT).replace('_', ' ');
        return raw;
    }

    Insight facts(DashboardSpec spec, Map<String, WidgetData> data) {
        List<String> bullets = new ArrayList<>();
        StringBuilder head = new StringBuilder();
        for (WidgetSpec w : spec.widgets()) {
            WidgetData d = data.get(w.id());
            if (d == null) continue;
            if (w.type() == WidgetType.KPI) {
                if (d.value() == null || head.length() >= 160) continue;
                if (head.length() > 0) head.append(" · ");
                head.append(w.title()).append(": ").append(format(d.value(), d.unit()));
                if (d.previous() != null && d.previousLabel() != null) head.append(" (").append(d.previousLabel()).append(": ").append(format(d.previous(), d.unit())).append(")");
                continue;
            }
            if (bullets.size() >= 3 || d.labels().isEmpty()) continue;
            Dimension dim = w.dimension();
            if (dim == Dimension.STUDENT) {
                // no title and no "below": an exported report leaves the names out, and a cut list must not read as the full count
                int n = d.labels().size();
                boolean cut = w.limit() != null && n >= w.limit();
                bullets.add((cut ? "The list shows the first " + n : "The list shows " + n) + (n == 1 ? " student." : " students."));
            } else if (dim == Dimension.BATCH || dim == Dimension.YEAR) {
                List<String> parts = new ArrayList<>();
                for (int i = 0; i < d.labels().size(); i++) if (d.values().get(i) != null) parts.add(d.labels().get(i) + " " + format(d.values().get(i), d.unit()));
                if (parts.size() >= 2) bullets.add(w.title() + ": " + String.join(" → ", parts) + ".");
                else if (parts.size() == 1) bullets.add(w.title() + ": " + parts.get(0) + " (no other year on record).");
            } else if (dim == Dimension.MONTH) {
                int best = -1;
                for (int i = 0; i < d.values().size(); i++) if (d.values().get(i) != null && (best < 0 || d.values().get(i) > d.values().get(best))) best = i;
                if (best >= 0 && d.values().get(best) > 0) bullets.add(w.title() + ": busiest month " + label(d.labels().get(best), dim) + " (" + format(d.values().get(best), d.unit()) + ").");
            } else if (dim == Dimension.STAGE) {
                bullets.add(w.title() + ": " + d.labels().get(0) + " " + format(d.values().get(0), d.unit()) + " → " + d.labels().get(d.labels().size() - 1)
                        + " " + format(d.values().get(d.values().size() - 1), d.unit()) + ".");
            } else {
                int hi = -1, lo = -1;
                for (int i = 0; i < d.values().size(); i++) {
                    Double v = d.values().get(i);
                    if (v == null) continue;
                    if (hi < 0 || v > d.values().get(hi)) hi = i;
                    if (lo < 0 || v < d.values().get(lo)) lo = i;
                }
                if (hi < 0 || d.values().get(hi) <= 0) continue; // nothing is "highest" at zero
                String line = w.title() + ": highest " + label(d.labels().get(hi), dim) + " (" + format(d.values().get(hi), d.unit()) + ")";
                // "lowest" only where the chart lists every group (branches, topics, levels...), not the top of a longer list (companies, jobs)
                boolean complete = dim != Dimension.COMPANY && dim != Dimension.JOB && dim != Dimension.ANNOUNCEMENT && dim != Dimension.TEST
                        && dim != Dimension.SUBJECT && dim != Dimension.NOTICE && dim != Dimension.DRIVE && dim != Dimension.PANEL && dim != Dimension.ACTOR
                        && dim != Dimension.LOCATION && dim != Dimension.INDUSTRY;
                if (complete && lo != hi && d.labels().size() >= 3) line += ", lowest " + label(d.labels().get(lo), dim) + " (" + format(d.values().get(lo), d.unit()) + ")";
                bullets.add(line + ".");
            }
        }
        boolean empty = data.values().stream().allMatch(d -> (d.value() == null || d.value() == 0)
                && d.values().stream().allMatch(v -> v == null || v == 0));
        // a zero for a period asked for ("interviews today") is the answer itself, not missing data
        boolean dated = spec.widgets().stream().anyMatch(w -> w.from() != null || w.to() != null || !w.filters().isEmpty()); // (or narrowed: "offers from X" = 0)
        if (empty && !dated) return new Insight("There is no data for this view yet.", List.of("Numbers appear here as soon as students, drives and offers are recorded."));
        if (head.length() == 0 && !bullets.isEmpty()) return new Insight(bullets.remove(0), bullets);
        return new Insight(head.length() == 0 ? spec.title() : head.toString(), bullets);
    }

    static String format(Double v, Unit unit) {
        if (v == null) return "-";
        String n = v == Math.rint(v) ? String.valueOf(v.longValue()) : String.format("%.1f", v);
        return switch (unit) {
            case PERCENT -> n + "%";
            case LPA -> n + " LPA";
            case CGPA -> n + " CGPA";
            default -> n;
        };
    }
}
