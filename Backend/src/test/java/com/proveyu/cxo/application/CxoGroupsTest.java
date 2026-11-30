package com.proveyu.cxo.application;

import com.proveyu.cxo.application.SpecSanitizer.CollegeRef;
import com.proveyu.cxo.domain.CxoModel.DashboardSpec;
import com.proveyu.cxo.domain.CxoModel.Dimension;
import com.proveyu.cxo.domain.CxoModel.WidgetSpec;
import com.proveyu.cxo.domain.CxoModel.WidgetType;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** A university with many branches sees every one of them; a ranking shows its top N and the query can say how many there are in all. */
class CxoGroupsTest {

    private final MetricCatalog catalog = new MetricCatalog();
    private final SpecSanitizer sanitizer = new SpecSanitizer(catalog);

    private CollegeRef university() {
        List<String> codes = new ArrayList<>();
        for (int i = 1; i <= 25; i++) codes.add("B" + i);
        return new CollegeRef(codes, List.of(2026));
    }

    private WidgetSpec chart(String metric, Dimension dim, Integer limit) {
        return new WidgetSpec(null, "t", WidgetType.BAR, metric, dim, null, null, null, null, limit, "md");
    }

    private Object limitArg(WidgetSpec w) {
        MetricCatalog.Query q = catalog.build(catalog.find(w.metric()).orElseThrow(), w, UUID.randomUUID());
        return q.args().get(q.args().size() - 1);
    }

    @Test
    void everyBranchOfAUniversityIsShown() {
        DashboardSpec s = sanitizer.clean(new DashboardSpec("x", "y", List.of(chart("placement_rate", Dimension.BRANCH, null))), university());
        WidgetSpec w = s.widgets().get(0);
        assertThat(w.limit()).isNull(); // no "top 10" nobody asked for
        assertThat(limitArg(w)).isEqualTo(500);
        for (Dimension d : List.of(Dimension.STATUS, Dimension.TIER, Dimension.GENDER, Dimension.CGPA_BAND)) {
            assertThat(MetricCatalog.groupLimit(d, null)).as(d.name()).isEqualTo(500);
        }
    }

    @Test
    void aBranchTheCollegeNoLongerHasShowsNothingNotTheWholeCollege() {
        WidgetSpec gone = new WidgetSpec(null, "Placement rate · MECH", WidgetType.KPI, "placement_rate", Dimension.NONE, null, "MECH", null, null, null, "sm");
        assertThat(sanitizer.clean(new DashboardSpec("x", "y", List.of(gone)), university()).widgets()).isEmpty();
        WidgetSpec all = new WidgetSpec(null, "Placement rate", WidgetType.KPI, "placement_rate", Dimension.NONE, null, "All branches", null, null, null, "sm");
        assertThat(sanitizer.clean(new DashboardSpec("x", "y", List.of(all)), university()).widgets()).singleElement()
                .satisfies(w -> assertThat(w.branchCode()).isNull());
    }

    @Test
    void aTopNAskedIsKeptAndRankingsShowTheirTopOnes() {
        DashboardSpec s = sanitizer.clean(new DashboardSpec("x", "y", List.of(chart("placement_rate", Dimension.BRANCH, 5), chart("offers", Dimension.COMPANY, null))), university());
        assertThat(limitArg(s.widgets().get(0))).isEqualTo(5);
        assertThat(limitArg(s.widgets().get(1))).isEqualTo(10);
        MetricCatalog.Query count = catalog.groupCount(catalog.find("offers").orElseThrow(), s.widgets().get(1), UUID.randomUUID());
        assertThat(count.sql()).startsWith("select count(distinct ");
        assertThat(count.sql()).doesNotContain("limit");
    }
}
