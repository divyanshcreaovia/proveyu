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
}
