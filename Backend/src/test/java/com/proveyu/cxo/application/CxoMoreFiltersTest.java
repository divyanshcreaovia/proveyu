package com.proveyu.cxo.application;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.proveyu.cxo.application.SpecSanitizer.CollegeRef;
import com.proveyu.cxo.domain.CxoModel.DashboardSpec;
import com.proveyu.cxo.domain.CxoModel.Dimension;
import com.proveyu.cxo.domain.CxoModel.Filter;
import com.proveyu.cxo.domain.CxoModel.WidgetSpec;
import com.proveyu.cxo.domain.CxoModel.WidgetType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Package cut-offs, class 10 / 12 marks, backlogs and internship / PPO offers: read from the question, applied as bound parameters,
 * refused where a metric cannot apply them; and things the portal does not record get a plain answer, never a nearby total.
 */
class CxoMoreFiltersTest {

    private final ObjectMapper json = new ObjectMapper().registerModule(new JavaTimeModule());
    private final MetricCatalog catalog = new MetricCatalog();
    private final SpecSanitizer sanitizer = new SpecSanitizer(catalog);
    private final CollegeRef ref = new CollegeRef(List.of("CSE", "MECH"), List.of(2026, 2027), Map.of("CSE", "Computer Science", "MECH", "Mechanical"),
            List.of("Amazon", "Neolytix"), List.of("Normal", "Dream"), List.of());
    private DashboardPlanner planner;

    @BeforeEach
    void setUp() {
        CxoAiClient ai = mock(CxoAiClient.class);
        when(ai.json(anyString(), anyString(), anyDouble())).thenReturn(Optional.empty());
        planner = new DashboardPlanner(ai, catalog, sanitizer, json, mock(CxoAiCache.class), new ScopeEnforcer(catalog, sanitizer));
    }

    private static Filter only(String q, Dimension d) {
        return FilterValues.inQuestion(q, new CollegeRef(List.of("CSE"), List.of(2026)), false).stream().filter(f -> f.dimension() == d).findFirst().orElse(null);
    }

    @Test
    void packageCutOffs() {
        assertThat(only("offers above 10 lpa", Dimension.CTC_BAND)).isEqualTo(Filter.range(Dimension.CTC_BAND, 10.0, null));
        assertThat(only("10+ LPA offers", Dimension.CTC_BAND)).isEqualTo(Filter.range(Dimension.CTC_BAND, 10.0, null));
        assertThat(only("offers between 5 and 8 lpa", Dimension.CTC_BAND)).isEqualTo(Filter.range(Dimension.CTC_BAND, 5.0, 8.0));
        assertThat(only("8 lpa se upar ke offers", Dimension.CTC_BAND)).isEqualTo(Filter.range(Dimension.CTC_BAND, 8.0, null));
        assertThat(only("package below 4", Dimension.CTC_BAND)).isEqualTo(Filter.range(Dimension.CTC_BAND, null, 4.0));
        assertThat(only("batch 2026 to 10 lpa", Dimension.CTC_BAND)).isNull(); // "026" inside a year is no amount
        assertThat(only("placement rate above 50%", Dimension.CTC_BAND)).isNull();
        assertThat(Filter.range(Dimension.CTC_BAND, 10.0, null).describe()).isEqualTo("10 LPA and above");
    }

    @Test
    void marksBacklogsAndTypes() {
        assertThat(only("placement of students with 12th above 80%", Dimension.TWELFTH_BAND)).isEqualTo(Filter.range(Dimension.TWELFTH_BAND, 80.0, null));
        assertThat(only("10th marks below 60 students", Dimension.TENTH_BAND)).isEqualTo(Filter.range(Dimension.TENTH_BAND, null, 60.0));
        assertThat(only("students who scored above 85% in 12th", Dimension.TWELFTH_BAND)).isEqualTo(Filter.range(Dimension.TWELFTH_BAND, 85.0, null));
        assertThat(only("students with active backlogs", Dimension.BACKLOG).values()).containsExactly("With backlogs");
        assertThat(only("placement of students with no backlogs", Dimension.BACKLOG).values()).containsExactly("No backlogs");
        assertThat(only("backlog wise placement", Dimension.BACKLOG)).isNull(); // a split, not a filter
        assertThat(only("internship offers and PPOs", Dimension.TYPE).values()).containsExactly("INTERNSHIP", "PPO");
        assertThat(only("full time offers", Dimension.TYPE).values()).doesNotContain("INTERNSHIP");
        assertThat(only("internship vs full time offers", Dimension.TYPE)).isNull();
        assertThat(Filter.of(Dimension.TYPE, "INTERNSHIP", "PPO").describe()).isEqualTo("Internship or PPO");
    }

    private Object lastArg(String metric, Filter f) {
        WidgetSpec w = new WidgetSpec(null, "t", WidgetType.KPI, metric, Dimension.NONE, null, null, null, null, null, "sm").withFilters(List.of(f));
        MetricCatalog.Query q = catalog.build(catalog.find(metric).orElseThrow(), w, UUID.randomUUID());
        return q.args().get(q.args().size() - 1);
    }

    @Test
    void appliedAsBoundParametersWhereTheyApply() {
        assertThat(lastArg("offers", Filter.range(Dimension.CTC_BAND, 10.0, null))).isEqualTo(10.0);
        assertThat(lastArg("avg_ctc", Filter.of(Dimension.TYPE, "INTERNSHIP"))).isEqualTo("INTERNSHIP");
        assertThat(lastArg("placement_rate", Filter.range(Dimension.TWELFTH_BAND, 80.0, null))).isEqualTo(80.0);
        assertThat(lastArg("students_total", Filter.of(Dimension.BACKLOG, "With backlogs"))).isEqualTo("With backlogs");
        assertThat(lastArg("applications", Filter.of(Dimension.TYPE, "INTERNSHIP"))).isEqualTo("INTERNSHIP");
        // where a filter cannot apply, the widget is refused (it would otherwise be a total)
        assertThat(catalog.filterable(catalog.find("placement_rate").orElseThrow(), Filter.range(Dimension.CTC_BAND, 10.0, null))).isFalse();
        assertThat(catalog.filterable(catalog.find("ai_interviews").orElseThrow(), Filter.of(Dimension.TYPE, "INTERNSHIP"))).isFalse(); // interview type is another thing
        assertThat(catalog.filterable(catalog.find("drives").orElseThrow(), Filter.of(Dimension.TYPE, "INTERNSHIP"))).isTrue();
        assertThat(catalog.filterable(catalog.find("placement_funnel").orElseThrow(), Filter.of(Dimension.BACKLOG, "With backlogs"))).isTrue();
    }

    private DashboardSpec plan(String q) {
        return planner.plan(UUID.randomUUID(), q, null, ref).spec();
    }

    private static void everyWidget(DashboardSpec s, Dimension d) {
        assertThat(s.widgets()).isNotEmpty();
        assertThat(s.widgets()).allSatisfy(w -> assertThat(w.filter(d)).as(w.metric()).isNotNull());
    }

    @Test
    void questionsTheCatalogOnceAnsweredWithATotal() {
        DashboardSpec ctc = plan("offers above 10 lpa");
        everyWidget(ctc, Dimension.CTC_BAND);
        assertThat(ctc.title()).contains("10 LPA and above");
        everyWidget(plan("students with active backlogs"), Dimension.BACKLOG);
        everyWidget(plan("internship offers and PPOs"), Dimension.TYPE);
        assertThat(plan("placement by 12th percentage").widgets()).anyMatch(w -> w.dimension() == Dimension.TWELFTH_BAND && w.metric().equals("placement_rate"));
        assertThat(plan("backlog wise placement").widgets()).anyMatch(w -> w.dimension() == Dimension.BACKLOG);
    }

    @Test
    void twoBranchesAreComparedNotOneOfThem() {
        DashboardSpec s = plan("CSE vs MECH placement rate");
        assertThat(s.widgets()).allSatisfy(w -> {
            assertThat(w.branchCode()).isNull();
            assertThat(w.filter(Dimension.BRANCH).values()).containsExactly("CSE", "MECH");
        });
        assertThat(s.widgets()).anyMatch(w -> w.dimension() == Dimension.BRANCH && w.metric().equals("placement_rate"));
        assertThat(plan("CSE placement rate").widgets()).allSatisfy(w -> assertThat(w.branchCode()).isEqualTo("CSE")); // one branch: its scope
    }

    @Test
    void slipsOfTheKeyboardAreRead() {
        assertThat(DashboardPlanner.typos("placment rate of studnets")).isEqualTo("placement rate of students");
        assertThat(DashboardPlanner.typos("average pakage")).isEqualTo("average package");
        assertThat(DashboardPlanner.typos("compare upcoming drives")).isEqualTo("compare upcoming drives"); // real words stay
        assertThat(plan("placment rate").widgets()).anyMatch(w -> w.metric().equals("placement_rate"));
    }

    @Test
    void thingsNotRecordedGetAPlainAnswer() {
        for (String q : List.of("how many students from each city got placed", "average package of product companies vs service companies",
                "attendance of placed students", "state wise placement")) {
            DashboardSpec s = plan(q);
            assertThat(s.widgets()).as(q).isEmpty();
            assertThat(s.summary()).as(q).contains("is not recorded in the portal");
        }
        assertThat(DashboardPlanner.untracked("placement status of 2026 batch")).isNull(); // "status" is not "state"
        assertThat(DashboardPlanner.untracked("drives by type")).isNull();
    }
}
