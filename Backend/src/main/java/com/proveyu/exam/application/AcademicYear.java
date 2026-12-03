package com.proveyu.exam.application;

import java.time.LocalDate;
import java.util.Locale;

/**
 * A student carries the year they pass out (batch year), not the year they are in now. The year of study follows from it: the academic year
 * runs June to May, and the batch that passes out in the year the current academic year ends is in its final year.
 */
public final class AcademicYear {
    private AcademicYear() {}

    /** The calendar year in which the current academic year started (June to May). */
    public static int startYear(LocalDate today) {
        return today.getMonthValue() >= 6 ? today.getYear() : today.getYear() - 1;
    }

    /** Years the course lasts, from the degree text of the student record; 4 when unknown. */
    public static int courseYears(String degree) {
        if (degree == null) return 4;
        String d = degree.toLowerCase(Locale.ROOT).replaceAll("[^a-z]", "");
        if (d.contains("diploma")) return 3;
        if (d.startsWith("mba") || d.startsWith("mtech") || d.startsWith("me") || d.startsWith("mca") || d.startsWith("msc") || d.startsWith("ma")
                || d.startsWith("mcom")) return 2;
        if (d.startsWith("bsc") || d.startsWith("bca") || d.startsWith("ba") || d.startsWith("bcom")) return 3;
        return 4;
    }

    /** 1 = first year ... courseYears = final year; 0 = already passed out (the batch's year has gone by). A far future batch counts as first year. */
    public static int yearOfStudy(int batchYear, String degree, LocalDate today) {
        if (batchYear <= startYear(today)) return 0;
        int duration = courseYears(degree);
        return Math.max(1, Math.min(duration, duration - (batchYear - (startYear(today) + 1))));
    }

    public static boolean isFinalYear(int batchYear, String degree, LocalDate today) {
        int y = yearOfStudy(batchYear, degree, today);
        return y != 0 && y == courseYears(degree);
    }
}
