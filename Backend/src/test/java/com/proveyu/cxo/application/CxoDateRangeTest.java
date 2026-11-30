package com.proveyu.cxo.application;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.proveyu.cxo.application.SpecSanitizer.CollegeRef;
import com.proveyu.cxo.domain.CxoModel.DashboardSpec;
import com.proveyu.cxo.domain.CxoModel.Dimension;
import com.proveyu.cxo.domain.CxoModel.WidgetSpec;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Dates a director names ("batch 2027 offers between 1 Jan 2026 and 31 Oct 2026"): read in every common way, never taken for batches. */
class CxoDateRangeTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 11, 30);

    private static LocalDate[] range(String q) {
        DateRanges.Range r = DateRanges.find(q, TODAY);
        return r == null ? null : new LocalDate[]{r.from(), r.to()};
    }

    private static LocalDate d(int y, int m, int day) {
        return LocalDate.of(y, m, day);
    }

    @Test
    void readsDatesTheWaysPeopleWriteThem() {
        assertThat(range("batch 2027 offers between 1 Jan 2026 and 31 Oct 2026")).containsExactly(d(2026, 1, 1), d(2026, 10, 31));
        assertThat(range("offers from 15/09/2026 to 30/11/2026 for batch 2027")).containsExactly(d(2026, 9, 15), d(2026, 11, 30));
        assertThat(range("offers 2026-03-01 to 2026-06-30")).containsExactly(d(2026, 3, 1), d(2026, 6, 30));
        assertThat(range("2027 batch ka 1 march 2026 se 30 june 2026 tak placement data")).containsExactly(d(2026, 3, 1), d(2026, 6, 30));
        assertThat(range("1 march se 30 june 2026 tak offers")).containsExactly(d(2026, 3, 1), d(2026, 6, 30)); // the year written once
        assertThat(range("offers from Jan to June 2026")).containsExactly(d(2026, 1, 1), d(2026, 6, 30));
        assertThat(range("offers from March 1st, 2026 to June 30th, 2026")).containsExactly(d(2026, 3, 1), d(2026, 6, 30));
        assertThat(range("offers in March 2026")).containsExactly(d(2026, 3, 1), d(2026, 3, 31));
        assertThat(range("offers Nov to Feb 2026")).containsExactly(d(2025, 11, 1), d(2026, 2, 28));
        assertThat(range("15.09.2026 - 30.11.2026 applications")).containsExactly(d(2026, 9, 15), d(2026, 11, 30));
        assertThat(range("drives 01/08/26 to 31/08/26")).containsExactly(d(2026, 8, 1), d(2026, 8, 31));
    }

    @Test
    void readsOpenEndedPeriods() {
        assertThat(range("offers since 1 Aug 2026")).containsExactly(d(2026, 8, 1), null);
        assertThat(range("offers after August 2026")).containsExactly(d(2026, 9, 1), null);
        assertThat(range("offers before 1 Sep 2026")).containsExactly(null, d(2026, 8, 31));
        assertThat(range("offers till 30 Sep 2026")).containsExactly(null, d(2026, 9, 30));
        assertThat(range("1 august 2026 se offers")).containsExactly(d(2026, 8, 1), null);
        assertThat(range("august 2026 ke baad offers")).containsExactly(d(2026, 9, 1), null);
        assertThat(range("1 sep 2026 se pehle offers")).containsExactly(null, d(2026, 8, 31));
        assertThat(range("30 sep 2026 tak offers")).containsExactly(null, d(2026, 9, 30));
    }

    @Test
    void wordsAndNumbersThatAreNoDates() {
        assertThat(range("may I see the placement rate of batch 2026")).isNull();
        assertThat(range("placement overview 2026 vs 2027")).isNull();
        assertThat(range("students with CGPA 7.5-8.5")).isNull();
        assertThat(range("offers on 31/02/2026")).isNull(); // no such day
        assertThat(range("top 5 recruiters")).isNull();
        assertThat(range("march placements")).isNull(); // a month alone, no year, no range: not clear enough
    }

    @Test
    void theYearsInsideDatesAreNoBatches() {
        assertThat(DateRanges.strip("batch 2027 offers between 1 Jan 2026 and 31 Oct 2026")).isEqualTo("batch 2027 offers");
        assertThat(ScopeEnforcer.parse("batch 2027 offers between 1 Jan 2026 and 31 Oct 2026").years()).containsExactly(2027);
        assertThat(ScopeEnforcer.parse("offers from 15/09/2026 to 30/11/2026").years()).isEmpty();
        assertThat(DashboardPlanner.timeCompare("compare offers between 1 Jan 2026 and 31 Oct 2026")).isFalse();
        assertThat(DashboardPlanner.timeCompare("compare 2026 and 2027 offers")).isTrue();
        assertThat(DateRanges.label(d(2026, 1, 1), d(2026, 10, 31))).isEqualTo("1 Jan 2026 – 31 Oct 2026");
        assertThat(DateRanges.label(d(2026, 3, 1), d(2026, 3, 31))).isEqualTo("Mar 2026");
        assertThat(DashboardPlanner.baseTitle("Offers · batch 2027 · 1 Jan 2026 – 31 Oct 2026")).isEqualTo("Offers");
    }

    // ------------------------------------------------------------------ dashboards for dated questions

    private final ObjectMapper json = new ObjectMapper().registerModule(new JavaTimeModule());
    private final MetricCatalog catalog = new MetricCatalog();
    private final SpecSanitizer sanitizer = new SpecSanitizer(catalog);
    private final CollegeRef ref = new CollegeRef(List.of("CSE", "MECH"), List.of(2026, 2027));
    private CxoAiClient ai;
    private DashboardPlanner planner;

    @BeforeEach
    void setUp() {
        ai = mock(CxoAiClient.class);
        when(ai.json(anyString(), anyString(), anyDouble())).thenReturn(Optional.empty()); // rules mode unless a test says otherwise
        planner = new DashboardPlanner(ai, catalog, sanitizer, json, mock(CxoAiCache.class), new ScopeEnforcer(catalog, sanitizer));
    }

    private DashboardSpec plan(String q) {
        return planner.plan(UUID.randomUUID(), q, null, ref).spec();
    }

    /** Every widget is dated exactly as asked, kept by date, and of the batch asked (or of none). */
    private void allDated(DashboardSpec s, LocalDate from, LocalDate to, Integer batch) {
        assertThat(s.widgets()).isNotEmpty();
        for (WidgetSpec w : s.widgets()) {
            assertThat(catalog.find(w.metric()).orElseThrow().dateCol()).as(w.metric() + " is kept by date").isNotNull();
            assertThat(w.from()).as(w.metric()).isEqualTo(from);
            assertThat(w.to()).as(w.metric()).isEqualTo(to);
            assertThat(w.batchYear()).as(w.metric()).isEqualTo(batch);
            assertThat(w.batches()).as(w.metric()).isNull();
            assertThat(w.dimension()).isNotEqualTo(Dimension.BATCH);
        }
    }

    @Test
    void batchAndDatesTogetherInRulesMode() {
        DashboardSpec s = plan("batch 2027 offers between 1 Jan 2026 and 31 Oct 2026");
        allDated(s, d(2026, 1, 1), d(2026, 10, 31), 2027);
        assertThat(s.widgets()).extracting(WidgetSpec::metric).contains("offers");
        assertThat(s.title()).contains("batch 2027").contains("1 Jan 2026 – 31 Oct 2026");

        allDated(plan("offers from 15/09/2026 to 25/11/2026"), d(2026, 9, 15), d(2026, 11, 25), null);
        allDated(plan("offers from 15/09/2026 to 31/12/2026"), d(2026, 9, 15), d(2026, 12, 31), null); // a later end is kept
        allDated(plan("2027 batch ka 1 march 2026 se 30 june 2026 tak placement data"), d(2026, 3, 1), d(2026, 6, 30), 2027);
        allDated(plan("CSE placement overview for batch 2027 from Jan to June 2026"), d(2026, 1, 1), d(2026, 6, 30), 2027);
    }

    @Test
    void placedInAPeriodIsByTheFirstAcceptedOffer() {
        DashboardSpec s = plan("how many students placed between 1 Jan 2026 and 31 Oct 2026");
        assertThat(s.widgets()).extracting(WidgetSpec::metric).contains("new_placements").doesNotContain("placed_students", "placement_rate", "students_total");
    }

    @Test
    void numbersNotKeptByDateAreNotShownAsTotalsUnderADatedQuestion() {
        DashboardSpec s = plan("average CGPA of students between 1 Jan 2026 and 31 Oct 2026");
        assertThat(s.widgets()).isEmpty();
        assertThat(s.summary()).isEqualTo(DashboardPlanner.NOT_DATED);
    }

    @Test
    void theModelIsHeldToTheDatesAndTheBatchAsked() throws Exception {
        // the model took the dates for batches 2026 and 2027 and forgot the period
        when(ai.json(anyString(), anyString(), anyDouble())).thenReturn(Optional.of(json.readTree("""
                {"title": "Offers 2026 vs 2027", "summary": "s", "widgets": [
                  {"title": "Offers by batch", "type": "COLUMN", "metric": "offers", "dimension": "BATCH", "size": "md"},
                  {"title": "Placement rate", "type": "KPI", "metric": "placement_rate", "dimension": "NONE", "batchYear": 2026, "size": "sm"},
                  {"title": "Offers", "type": "KPI", "metric": "offers", "dimension": "NONE", "batchYear": 2026, "size": "sm"}]}""")));
        DashboardSpec s = plan("batch 2027 offers between 1 Jan 2026 and 31 Oct 2026");
        allDated(s, d(2026, 1, 1), d(2026, 10, 31), 2027);
    }
}
