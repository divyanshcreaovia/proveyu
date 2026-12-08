package com.proveyu.exam;

import com.proveyu.exam.application.AcademicYear;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

class AcademicYearTest {
    private static final LocalDate DEC_2026 = LocalDate.of(2026, 12, 3), MAR_2027 = LocalDate.of(2027, 3, 10), JUN_2027 = LocalDate.of(2027, 6, 1);

    @Test
    void theAcademicYearRunsJuneToMay() {
        assertThat(AcademicYear.startYear(DEC_2026)).isEqualTo(2026);
        assertThat(AcademicYear.startYear(MAR_2027)).isEqualTo(2026);
        assertThat(AcademicYear.startYear(JUN_2027)).isEqualTo(2027);
    }

    @Test
    void yearOfStudyFollowsFromThePassingYear() {
        assertThat(AcademicYear.yearOfStudy(2027, "B.Tech", DEC_2026)).isEqualTo(4);
        assertThat(AcademicYear.yearOfStudy(2028, "B.Tech", DEC_2026)).isEqualTo(3);
        assertThat(AcademicYear.yearOfStudy(2029, "B.Tech", DEC_2026)).isEqualTo(2);
        assertThat(AcademicYear.yearOfStudy(2030, "B.Tech", DEC_2026)).isEqualTo(1);
        assertThat(AcademicYear.yearOfStudy(2040, "B.Tech", DEC_2026)).as("a far future batch is first year").isEqualTo(1);
        assertThat(AcademicYear.isFinalYear(2027, "B.Tech", DEC_2026)).isTrue();
        assertThat(AcademicYear.isFinalYear(2028, "B.Tech", DEC_2026)).isFalse();
    }

    @Test
    void aBatchWhoseYearHasGoneByHasPassedOut() {
        assertThat(AcademicYear.yearOfStudy(2026, "B.Tech", DEC_2026)).isZero();
        assertThat(AcademicYear.isFinalYear(2026, "B.Tech", DEC_2026)).isFalse();
        // in June 2027 the 2027 batch has just passed out and 2028 is the final year
        assertThat(AcademicYear.yearOfStudy(2027, "B.Tech", JUN_2027)).isZero();
        assertThat(AcademicYear.yearOfStudy(2028, "B.Tech", JUN_2027)).isEqualTo(4);
    }

    @Test
    void theCourseLengthFollowsTheDegree() {
        assertThat(AcademicYear.courseYears("B.Tech")).isEqualTo(4);
        assertThat(AcademicYear.courseYears("B.E.")).isEqualTo(4);
        assertThat(AcademicYear.courseYears("MBA")).isEqualTo(2);
        assertThat(AcademicYear.courseYears("M.Tech")).isEqualTo(2);
        assertThat(AcademicYear.courseYears("Diploma in Engineering")).isEqualTo(3);
        assertThat(AcademicYear.courseYears("BCA")).isEqualTo(3);
        assertThat(AcademicYear.courseYears(null)).isEqualTo(4);
        assertThat(AcademicYear.yearOfStudy(2027, "MBA", DEC_2026)).as("final year of a 2 year course").isEqualTo(2);
        assertThat(AcademicYear.yearOfStudy(2028, "MBA", DEC_2026)).isEqualTo(1);
    }

    @Test
    void everyKindOfDegreeGetsItsOwnLength() {
        // four years: the engineering degrees, however they are written
        for (String d : new String[]{"B.Tech", "BTech", "B.E.", "BE", "B.Tech (Hons)", "Bachelor of Technology", "Bachelor of Engineering", "B.Pharm", "B.Des", "Bachelor of Pharmacy", "B.Sc Nursing"})
            assertThat(AcademicYear.courseYears(d)).as(d).isEqualTo(4);
        // five years: integrated courses, architecture, law after school, medicine
        for (String d : new String[]{"Integrated M.Tech", "Integrated MSc", "integrated mba", "B.Arch", "Bachelor of Architecture", "BA LLB", "B.A. LL.B.", "BBA LLB", "B.Com LLB", "MBBS", "BDS", "Dual Degree", "B.Tech + M.Tech Dual Degree"})
            assertThat(AcademicYear.courseYears(d)).as(d).isEqualTo(5);
        assertThat(AcademicYear.courseYears("Pharm.D")).isEqualTo(6);
        // three years
        for (String d : new String[]{"BCA", "B.Sc", "BSc IT", "B.Com", "BBA", "BA", "B.A.", "Bachelor of Science", "Bachelor of Commerce", "Diploma", "Diploma in Engineering", "LLB", "BMS"})
            assertThat(AcademicYear.courseYears(d)).as(d).isEqualTo(3);
        // two years: postgraduate
        for (String d : new String[]{"MBA", "M.Tech", "MTech", "M.E.", "ME", "MCA", "M.Sc", "MA", "M.Com", "M.Pharm", "M.Arch", "M.Des", "LLM", "PGDM", "PGP", "Master of Business Administration", "PG", "M.Ed"})
            assertThat(AcademicYear.courseYears(d)).as(d).isEqualTo(2);
        assertThat(AcademicYear.courseYears("PG Diploma")).as("a postgraduate diploma is a year").isEqualTo(1);
        assertThat(AcademicYear.courseYears("Mechanical Engineering")).as("a branch name is not a master's degree").isEqualTo(4);
        assertThat(AcademicYear.courseYears("")).isEqualTo(4);
        assertThat(AcademicYear.courseYears("Something unheard of")).as("unknown: four years, the most common").isEqualTo(4);
    }

    @Test
    void aLengthWrittenInTheTextWins() {
        assertThat(AcademicYear.courseYears("B.Tech (5 year)")).isEqualTo(5);
        assertThat(AcademicYear.courseYears("MBA 3-yr")).isEqualTo(3);
        assertThat(AcademicYear.courseYears("Integrated 6 years")).isEqualTo(6);
        assertThat(AcademicYear.courseYears("Five year integrated programme")).isEqualTo(5);
        assertThat(AcademicYear.courseYears("Diploma, two years")).isEqualTo(2);
        assertThat(AcademicYear.courseYears("B.Tech 2027")).as("a batch year in the text is not a length").isEqualTo(4);
    }

    @Test
    void theLengthSetForAStudentComesFirst() {
        assertThat(AcademicYear.courseYears("B.Tech", 3)).as("lateral entry: the 3 years that are left").isEqualTo(3);
        assertThat(AcademicYear.courseYears("MBA", 5)).isEqualTo(5);
        assertThat(AcademicYear.courseYears("B.Tech", null)).isEqualTo(4);
        assertThat(AcademicYear.courseYears("B.Tech", 0)).as("a nonsense value is ignored").isEqualTo(4);
        assertThat(AcademicYear.courseYears("B.Tech", 99)).isEqualTo(4);
    }

    @Test
    void yearOfStudyForEveryKindOfCourseToday() {
        // 3rd December 2026, the academic year of 2026-27 is on
        assertThat(AcademicYear.yearOfStudy(2027, "B.Tech", DEC_2026)).isEqualTo(4);
        assertThat(AcademicYear.yearOfStudy(2028, "B.Arch", DEC_2026)).as("4th year of a 5 year course").isEqualTo(4);
        assertThat(AcademicYear.yearOfStudy(2027, "B.Arch", DEC_2026)).as("final year of a 5 year course").isEqualTo(5);
        assertThat(AcademicYear.yearOfStudy(2031, "Integrated M.Tech", DEC_2026)).as("first year of a 5 year course").isEqualTo(1);
        assertThat(AcademicYear.yearOfStudy(2027, "MBA", DEC_2026)).isEqualTo(2);
        assertThat(AcademicYear.yearOfStudy(2028, "MBA", DEC_2026)).isEqualTo(1);
        assertThat(AcademicYear.yearOfStudy(2029, "MBA", DEC_2026)).as("a 2 year course that starts next year is first year").isEqualTo(1);
        assertThat(AcademicYear.yearOfStudy(2027, "BCA", DEC_2026)).isEqualTo(3);
        assertThat(AcademicYear.yearOfStudy(2029, "Diploma", DEC_2026)).isEqualTo(1);
        assertThat(AcademicYear.isFinalYear(2027, "B.Arch", DEC_2026)).isTrue();
        assertThat(AcademicYear.isFinalYear(2027, "MBA", DEC_2026)).as("MBA 2027 is in the 2nd and last year").isTrue();
        assertThat(AcademicYear.isFinalYear(2028, "MBA", DEC_2026)).isFalse();
        // with a length set for the student
        assertThat(AcademicYear.yearOfStudy(2028, AcademicYear.courseYears("B.Tech", 3), DEC_2026, 6)).as("lateral entry, 3 years left, passes out 2028: 2nd year").isEqualTo(2);
        assertThat(AcademicYear.yearOfStudy(2027, AcademicYear.courseYears("B.Tech", 3), DEC_2026, 6)).as("lateral entry, passes out 2027: last year").isEqualTo(3);
    }

    @Test
    void theAcademicYearCanStartInAnotherMonth() {
        LocalDate july2026 = LocalDate.of(2026, 7, 15), june2026 = LocalDate.of(2026, 6, 15), jan2027 = LocalDate.of(2027, 1, 20);
        assertThat(AcademicYear.startYear(june2026, 6)).isEqualTo(2026);
        assertThat(AcademicYear.startYear(june2026, 7)).as("a July college is still in the 2025-26 year in mid June").isEqualTo(2025);
        assertThat(AcademicYear.startYear(july2026, 7)).isEqualTo(2026);
        assertThat(AcademicYear.startYear(jan2027, 1)).as("a January college started its year this month").isEqualTo(2027);
        assertThat(AcademicYear.startYear(jan2027, 6)).isEqualTo(2026);
        assertThat(AcademicYear.yearOfStudy(2027, 4, june2026, 6)).as("June college: 2027 batch is final year from June 2026").isEqualTo(4);
        assertThat(AcademicYear.yearOfStudy(2027, 4, june2026, 7)).as("July college, mid June: still the 2025-26 year, so 2027 is the 3rd year").isEqualTo(3);
        assertThat(AcademicYear.yearOfStudy(2026, 4, june2026, 7)).as("July college in mid June: the 2026 batch is in its last year").isEqualTo(4);
        assertThat(AcademicYear.yearOfStudy(2026, 4, june2026, 6)).as("June college in mid June: the 2026 batch has passed out").isZero();
        assertThat(AcademicYear.validMonth(0)).isEqualTo(6);
        assertThat(AcademicYear.validMonth(13)).isEqualTo(6);
        assertThat(AcademicYear.validMonth(null)).isEqualTo(6);
        assertThat(AcademicYear.validMonth(9)).isEqualTo(9);
    }

    @Test
    void collegeProgrammeListComesBetweenTheStudentsOwnLengthAndTheDegreeText() {
        java.util.Map<String, Integer> list = java.util.Map.of("certificatecourse", 1, "btech", 3);
        assertThat(AcademicYear.courseYears("Certificate course", null, list)).as("the list gives a length the text rules do not know").isEqualTo(1);
        assertThat(AcademicYear.courseYears("B. Tech", null, list)).as("spelling does not matter").isEqualTo(3);
        assertThat(AcademicYear.courseYears("B.Tech", 2, list)).as("what the office set for the student wins").isEqualTo(2);
        assertThat(AcademicYear.courseYears("MBA", null, list)).as("not in the list: the text says 2").isEqualTo(2);
        assertThat(AcademicYear.courseYears("MBA", null, java.util.Map.of())).isEqualTo(2);
        assertThat(AcademicYear.courseYears(null, null, list)).isEqualTo(4);
    }
}
