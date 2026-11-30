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

import java.util.LinkedHashMap;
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
 * The portal on colleges that look nothing like each other: their own branch codes and names, recruiters, tiers. Nothing about a
 * college is in the code, so every one of these must work from its records alone, and a filtered question must never get a total.
 */
class CxoAnyCollegeTest {

    private final ObjectMapper json = new ObjectMapper().registerModule(new JavaTimeModule());
    private final MetricCatalog catalog = new MetricCatalog();
    private final SpecSanitizer sanitizer = new SpecSanitizer(catalog);
    private final UUID college = UUID.randomUUID();
    private CxoAiClient ai;
    private DashboardPlanner planner;

    /** A university with codes and names of its own (and "CE" meaning Computer Engineering, not Civil). */
    private final CollegeRef uni = ref(List.of("CE", "CSD", "ECE", "BBA", "IT", "ME"),
            List.of("Computer Engineering", "Computer Science (Data Science)", "Electronics and Communication Engineering",
                    "Bachelor of Business Administration", "Information Technology", "Mechanical Engineering"),
            List.of("Tata Consultancy Services", "Tata Motors Ltd", "Infosys Limited", "Wipro", "Larsen & Toubro", "Persistent Systems"),
            List.of("Normal", "Dream", "Super Dream"));

    private static CollegeRef ref(List<String> codes, List<String> names, List<String> companies, List<String> tiers) {
        Map<String, String> m = new LinkedHashMap<>();
        for (int i = 0; i < codes.size(); i++) m.put(codes.get(i), names.get(i));
        return new CollegeRef(codes, List.of(2025, 2026), m, companies, tiers,
                List.of("Arrays", "Strings", "Trees and BST", "Graphs", "Dynamic Programming", "Recursion and Backtracking"));
    }

    @BeforeEach
    void setUp() {
        ai = mock(CxoAiClient.class);
        when(ai.json(anyString(), anyString(), anyDouble())).thenReturn(Optional.empty()); // the keyword planner, as with the AI off
        planner = new DashboardPlanner(ai, catalog, sanitizer, json, mock(CxoAiCache.class), new ScopeEnforcer(catalog, sanitizer));
    }

    private List<WidgetSpec> plan(String q) {
        return planner.plan(college, q, null, uni).spec().widgets();
    }

    // ------------------------------------------------------------------ branches from the college's own records

    @Test
    void branchesAreReadFromTheCollegesOwnCodesAndNames() {
        assertThat(BranchNames.find("placement of data science students", uni)).isEqualTo("CSD");
        assertThat(BranchNames.find("Computer Engineering placement rate", uni)).isEqualTo("CE");
        assertThat(BranchNames.find("how many BBA students are placed", uni)).isEqualTo("BBA");
        assertThat(BranchNames.find("electronics placement", uni)).isEqualTo("ECE");
        assertThat(BranchNames.find("mechanical offers", uni)).isEqualTo("ME");
        assertThat(BranchNames.find("IT placement", uni)).isEqualTo("IT");
        assertThat(BranchNames.find("how is it going this year", uni)).isNull();      // "it" the word, not the IT branch
        assertThat(BranchNames.find("show me the numbers", uni)).isNull();             // "me" the word, not ME
        assertThat(BranchNames.resolve("Information Technology", uni)).isEqualTo("IT");
        assertThat(BranchNames.resolve("cse-ds", uni)).isNull();                       // nothing like it: no guess
    }

    @Test
    void aBranchTheCollegeDoesNotHaveGetsAReplyNeverTheWholeCollege() {
        // CE here is Computer Engineering: "civil" is a branch this university does not have
        DashboardPlanner.Plan p = planner.plan(college, "civil branch placement rate", null, uni);
        assertThat(p.spec().widgets()).isEmpty();
        assertThat(p.spec().summary()).contains("no Civil branch").contains("CE (Computer Engineering)");
        assertThat(BranchNames.missing("chemical engineering offers", uni)).isEqualTo("Chemical");
        assertThat(BranchNames.missing("computer engineering offers", uni)).isNull();
        assertThat(BranchNames.missing("how many offers this year", uni)).isNull();
    }

    @Test
    void aBranchQuestionNeverShowsANumberKeptForTheWholeCollege() {
        List<WidgetSpec> w = plan("drives overview for BBA");
        assertThat(w).allMatch(x -> "BBA".equals(x.branchCode()));
        assertThat(w).noneMatch(x -> x.metric().equals("drives") || x.metric().equals("companies") || x.metric().equals("interviews"));
    }

    // ------------------------------------------------------------------ filters named in words

    @Test
    void recruitersAreFoundByNameShortNameOrInitials() {
        assertThat(FilterValues.company("tcs", uni.companies())).isEqualTo("Tata Consultancy Services");
        assertThat(FilterValues.company("infosys", uni.companies())).isEqualTo("Infosys Limited");
        assertThat(FilterValues.company("persistent", uni.companies())).isEqualTo("Persistent Systems");
        assertThat(FilterValues.company("tata", uni.companies())).isNull();          // two Tata companies: no guess
        assertThat(filters("how many offers did L&T make")).containsExactly(Filter.of(Dimension.COMPANY, "Larsen & Toubro"));
        assertThat(filters("Infosys vs Wipro offers")).containsExactly(new Filter(Dimension.COMPANY, List.of("Infosys Limited", "Wipro"), null, null));
        assertThat(filters("tata motors offers")).containsExactly(Filter.of(Dimension.COMPANY, "Tata Motors Ltd"));
    }

    @Test
    void oneGenderOneLevelOrACutOffIsAFilterAndASplitIsNot() {
        assertThat(filters("placement rate of girls")).containsExactly(Filter.of(Dimension.GENDER, "Female"));
        assertThat(filters("boys vs girls placement")).isEmpty();
        assertThat(filters("gender wise placement")).isEmpty();
        assertThat(filtersCoding("hard problems solved")).containsExactly(Filter.of(Dimension.DIFFICULTY, "Hard"));
        assertThat(filtersCoding("easy medium and hard problems solved")).isEmpty();
        assertThat(filtersCoding("python submissions")).containsExactly(Filter.of(Dimension.LANGUAGE, "python"));
        assertThat(filtersCoding("java submissions")).containsExactly(Filter.of(Dimension.LANGUAGE, "java"));
        assertThat(filtersCoding("accept rate in graphs and dynamic programming"))
                .containsExactly(new Filter(Dimension.TOPIC, List.of("Graphs", "Dynamic Programming"), null, null));
        assertThat(filters("unplaced students with cgpa above 7.5")).containsExactly(Filter.cgpa(7.5, null));
        assertThat(filters("8+ cgpa students not placed")).containsExactly(Filter.cgpa(8.0, null));
        assertThat(filters("students with cgpa below 6")).containsExactly(Filter.cgpa(null, 6.0));
        assertThat(filters("cgpa between 7 and 8 placement rate")).containsExactly(Filter.cgpa(7.0, 8.0));
        assertThat(filters("super dream offers")).containsExactly(Filter.of(Dimension.TIER, "Super Dream"));
        assertThat(filters("placement percentage 2026")).isEmpty();
    }

    private List<Filter> filters(String q) {
        return FilterValues.inQuestion(q, uni, false);
    }

    private List<Filter> filtersCoding(String q) {
        return FilterValues.inQuestion(q, uni, true);
    }

    @Test
    void aRecruiterNotOnRecordIsNeverAnsweredWithTheTotal() {
        for (String q : List.of("how many offers from Google", "students hired by Amazon this year", "Google ne kitne offers diye", "offers from Zoho Corp")) {
            assertThat(FilterValues.unknownCompany(q, uni)).as(q).isNotNull();
        }
        for (String q : List.of("offers from last year", "offers by month", "placements in mechanical", "offers in november", "offers from TCS",
                "students placed in dream companies", "offers for girls", "drives in 2026", "offers by branch", "offers in it branch",
                "placements of the 2026 batch", "students in IT", "offers from data science students", "how many offers this year")) {
            assertThat(FilterValues.unknownCompany(q, uni)).as(q).isNull();
        }
        DashboardSpec google = planner.plan(college, "how many offers from Google", null, uni).spec();
        assertThat(google.widgets()).isNotEmpty().allMatch(x -> x.filters().contains(Filter.of(Dimension.COMPANY, "Google")));
        assertThat(SpecSanitizer.unknownValues(google, uni)).containsExactly("Google"); // shown as 0 with a note, never as all offers
    }

    @Test
    void aCodingTopicOrLanguageMakesItACodingQuestion() {
        assertThat(plan("accept rate in graphs and trees")).isNotEmpty()
                .allMatch(x -> x.metric().startsWith("code_") && x.filter(Dimension.TOPIC) != null);
        assertThat(plan("python submissions by branch")).isNotEmpty()
                .allMatch(x -> x.metric().startsWith("code_") && x.filters().contains(Filter.of(Dimension.LANGUAGE, "python")))
                .anyMatch(x -> x.dimension() == Dimension.BRANCH);
        assertThat(plan("super dream offers by branch")).noneMatch(x -> x.dimension() == Dimension.TIER); // one tier: no one-slice chart
    }

    @Test
    void aFilteredQuestionGetsFilteredNumbersOnly() {
        List<WidgetSpec> tcs = plan("how many offers from TCS in 2026");
        assertThat(tcs).isNotEmpty().allMatch(x -> x.filters().contains(Filter.of(Dimension.COMPANY, "Tata Consultancy Services")));
        assertThat(tcs.get(0).title()).contains("Tata Consultancy Services");

        List<WidgetSpec> girls = plan("placement rate of girls");
        assertThat(girls).isNotEmpty().allMatch(x -> x.filters().contains(Filter.of(Dimension.GENDER, "Female")));

        List<WidgetSpec> two = plan("Infosys vs Wipro offers");
        assertThat(two).anyMatch(x -> x.metric().equals("offers") && x.dimension() == Dimension.COMPANY);

        List<WidgetSpec> hard = plan("how many hard coding problems did data science students solve");
        assertThat(hard).isNotEmpty().allMatch(x -> "CSD".equals(x.branchCode()) && x.filters().contains(Filter.of(Dimension.DIFFICULTY, "Hard")));
    }

    @Test
    void numbersThatCannotBeNarrowedAreLeftOutOrSaidSo() {
        DashboardPlanner.Plan p = planner.plan(college, "how many drives for girls", null, uni);
        assertThat(p.spec().widgets()).noneMatch(x -> x.metric().equals("drives")); // drives are not counted per student
        if (p.spec().widgets().isEmpty()) assertThat(p.spec().summary()).contains("cannot be narrowed");
    }

    @Test
    void aFollowUpNarrowsTheDashboardOnScreen() {
        DashboardSpec first = planner.plan(college, "placement overview 2026", null, uni).spec();
        DashboardSpec only = planner.plan(college, "only TCS", first, uni).spec();
        assertThat(only.widgets()).isNotEmpty().allMatch(x -> x.filters().contains(Filter.of(Dimension.COMPANY, "Tata Consultancy Services")));
    }

    // ------------------------------------------------------------------ the model's filters are held to the question

    @Test
    void theModelCannotNarrowWhatNobodyAskedToNarrow() throws Exception {
        when(ai.json(anyString(), anyString(), anyDouble())).thenReturn(Optional.of(json.readTree("""
                {"title": "T", "widgets": [{"title": "Offers", "type": "KPI", "metric": "offers", "dimension": "NONE",
                  "filters": [{"dimension": "GENDER", "values": ["Female"]}, {"dimension": "COMPANY", "values": ["Wipro"]}]}]}""")));
        List<WidgetSpec> w = planner.plan(college, "how many offers this year", null, uni).spec().widgets();
        assertThat(w).isNotEmpty().allMatch(x -> x.filters().isEmpty());
    }

    @Test
    void theModelsFilterOnARecruiterNamedInTheQuestionStaysEvenWhenNotOnRecord() throws Exception {
        when(ai.json(anyString(), anyString(), anyDouble())).thenReturn(Optional.of(json.readTree("""
                {"title": "T", "widgets": [{"title": "Google offers", "type": "KPI", "metric": "offers", "dimension": "NONE",
                  "filters": [{"dimension": "COMPANY", "values": ["Google"]}]}]}""")));
        DashboardSpec spec = planner.plan(college, "how many offers from Google", null, uni).spec();
        assertThat(spec.widgets()).isNotEmpty().allMatch(x -> x.filters().contains(Filter.of(Dimension.COMPANY, "Google")));
        assertThat(SpecSanitizer.unknownValues(spec, uni)).containsExactly("Google"); // a note says it is not on record (its numbers are 0)
    }

    @Test
    void theModelsOtherSubjectsLeaveACodingTopicQuestion() throws Exception {
        when(ai.json(anyString(), anyString(), anyDouble())).thenReturn(Optional.of(json.readTree("""
                {"title": "T", "widgets": [{"title": "Acceptance", "type": "KPI", "metric": "offer_acceptance_rate", "dimension": "NONE"},
                  {"title": "By branch", "type": "BAR", "metric": "placement_rate", "dimension": "BRANCH"}]}""")));
        List<WidgetSpec> w = planner.plan(college, "accept rate in graphs and trees", null, uni).spec().widgets();
        assertThat(w).isNotEmpty().allMatch(x -> x.metric().startsWith("code_") && x.filter(Dimension.TOPIC) != null);
        List<WidgetSpec> ds = planner.plan(college, "data science students placement rate", null, uni).spec().widgets();
        assertThat(ds).isNotEmpty().allMatch(x -> "CSD".equals(x.branchCode())).noneMatch(x -> x.dimension() == Dimension.BRANCH);
    }

    // ------------------------------------------------------------------ the sanitizer and the SQL

    @Test
    void filterValuesAreCheckedAndAWidgetThatCannotApplyOneIsLeftOut() {
        WidgetSpec offers = new WidgetSpec(null, "Offers", WidgetType.KPI, "offers", Dimension.NONE, null, null, null, null, null, "sm")
                .withFilters(List.of(Filter.of(Dimension.COMPANY, "tcs"), Filter.of(Dimension.GENDER, "girls")));
        WidgetSpec drives = new WidgetSpec(null, "Drives", WidgetType.KPI, "drives", Dimension.NONE, null, null, null, null, null, "sm")
                .withFilters(List.of(Filter.of(Dimension.GENDER, "Female")));
        List<WidgetSpec> clean = sanitizer.clean(new DashboardSpec("d", null, List.of(offers, drives)), uni).widgets();
        assertThat(clean).hasSize(1);
        assertThat(clean.get(0).filters()).containsExactly(Filter.of(Dimension.COMPANY, "Tata Consultancy Services"), Filter.of(Dimension.GENDER, "Female"));
        assertThat(clean.get(0).title()).contains("Tata Consultancy Services").contains("Female");
    }

    @Test
    void filterValuesGoToTheDatabaseAsParametersOnly() {
        WidgetSpec w = new WidgetSpec("w", "Offers", WidgetType.KPI, "offers", Dimension.NONE, null, null, null, null, null, "sm")
                .withFilters(List.of(Filter.of(Dimension.COMPANY, "x' or '1'='1"), Filter.cgpa(7.5, null)));
        MetricCatalog.Query q = catalog.build(catalog.find("offers").orElseThrow(), w, college);
        assertThat(q.sql()).doesNotContain("1'='1").contains("in (?)").contains("s.cgpa >= ?");
        assertThat(q.args()).contains("x' or '1'='1", 7.5);
    }

    @Test
    void genderIsReadTheSameHoweverACollegeTypedIt() {
        assertThat(MetricCatalog.GENDER_SQL).contains("'M','MALE'").contains("'F','FEMALE'").contains("'Not given'");
        assertThat(FilterValues.resolve(Dimension.GENDER, "F", uni)).isEqualTo("Female");
        assertThat(FilterValues.resolve(Dimension.GENDER, "boys", uni)).isEqualTo("Male");
    }

    @Test
    void theModelIsToldTheCollegesOwnBranchesNotAnyOtherCollegesNames() throws Exception {
        org.mockito.ArgumentCaptor<String> system = org.mockito.ArgumentCaptor.forClass(String.class);
        when(ai.json(system.capture(), anyString(), anyDouble())).thenReturn(Optional.empty());
        planner.plan(college, "placement overview", null, uni);
        assertThat(system.getValue()).contains("CSD (Computer Science (Data Science))").contains("BBA (Bachelor of Business Administration)")
                .contains("Persistent Systems").doesNotContain("EXTC").doesNotContain("MECH");
    }
}
