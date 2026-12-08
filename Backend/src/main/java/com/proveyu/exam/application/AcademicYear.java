package com.proveyu.exam.application;

import java.time.LocalDate;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * A student carries the year they pass out (batch year), not the year they are in now. The year of study follows from three things: the batch, how long
 * the course is, and today's place in the academic year (which runs from a month the college chooses, June unless it says otherwise).
 *
 * <p>How long the course is, in the order it is decided: the length the examination office set for the student (lateral entry, a degree written in an
 * unusual way) → a length written in the degree text itself ("5 year", "(5 yrs)") → the well-known degrees (integrated and architecture 5, law after a
 * degree 3, postgraduate 2, diploma 3, bachelor of science / arts / commerce / computer applications 3) → 4, which is what B.Tech and B.E. take.
 */
public final class AcademicYear {
    private AcademicYear() {}

    /** The month the academic year starts in, when the college has not chosen another. */
    public static final int DEFAULT_START_MONTH = 6;
    private static final int DEFAULT_YEARS = 4;
    private static final Pattern LENGTH = Pattern.compile("(?<![0-9])([1-6])\\s*[- ]?\\s*(?:year|yr)s?\\b");
    private static final Pattern WORDS = Pattern.compile("\\b(one|two|three|four|five|six)\\s*[- ]?\\s*(?:year|yr)s?\\b");

    /** The calendar year in which the current academic year started (June to May unless the college starts it in another month). */
    public static int startYear(LocalDate today) { return startYear(today, DEFAULT_START_MONTH); }

    public static int startYear(LocalDate today, int startMonth) {
        int m = validMonth(startMonth);
        return today.getMonthValue() >= m ? today.getYear() : today.getYear() - 1;
    }

    public static int validMonth(Integer month) { return month == null || month < 1 || month > 12 ? DEFAULT_START_MONTH : month; }

    /** Years the course lasts, from the degree text of the student record; 4 when unknown. */
    public static int courseYears(String degree) { return courseYears(degree, null); }

    /**
     * Years the course lasts: the length set for the student (1-8), else the length of the programme the college listed for this degree
     * (name compared without case, spaces and dots), else what the degree text says.
     */
    public static int courseYears(String degree, Integer setForStudent, java.util.Map<String, Integer> programmes) {
        if (setForStudent != null && setForStudent >= 1 && setForStudent <= 8) return setForStudent;
        if (programmes != null && degree != null) {
            Integer listed = programmes.get(degree.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", ""));
            if (listed != null && listed >= 1 && listed <= 8) return listed;
        }
        return courseYears(degree, (Integer) null);
    }

    /** Years the course lasts: the length set for the student if there is one (1-8), else what the degree text says. */
    public static int courseYears(String degree, Integer setForStudent) {
        if (setForStudent != null && setForStudent >= 1 && setForStudent <= 8) return setForStudent;
        if (degree == null || degree.isBlank()) return DEFAULT_YEARS;
        String raw = degree.toLowerCase(Locale.ROOT);
        Matcher n = LENGTH.matcher(raw);
        if (n.find()) return Integer.parseInt(n.group(1));
        Matcher w = WORDS.matcher(raw);
        if (w.find()) return switch (w.group(1)) { case "one" -> 1; case "two" -> 2; case "three" -> 3; case "five" -> 5; case "six" -> 6; default -> 4; };
        String d = raw.replaceAll("[^a-z]", "");
        // written out in full: "Bachelor of Technology", "Master of Business Administration"
        if (d.startsWith("bachelorof")) {
            if (d.contains("architecture") || d.contains("medicine")) return 5;
            if (d.contains("technology") || d.contains("engineering") || d.contains("pharmacy") || d.contains("design") || d.contains("nursing")) return 4;
            if (d.contains("science") || d.contains("arts") || d.contains("commerce") || d.contains("computer") || d.contains("business") || d.contains("management")
                    || d.contains("vocation") || d.contains("law")) return 3;
            return DEFAULT_YEARS;
        }
        if (d.startsWith("masterof") || d.equals("pg") || d.startsWith("postgraduate") && !d.contains("diploma")) return 2;
        // five years
        if (d.contains("integrated") || d.contains("dualdegree") || d.startsWith("barch") || d.startsWith("mbbs") || d.startsWith("bds")
                || d.startsWith("ballb") || d.startsWith("bballb") || d.startsWith("bcomllb") || d.startsWith("bscllb") || d.startsWith("bsllb")) return 5;
        if (d.startsWith("pharmd") || d.startsWith("doctorofpharmacy")) return 6;
        // a postgraduate diploma is one or two years; PGDM and PGP are two
        if (d.startsWith("pgdm") || d.startsWith("pgp") || d.startsWith("pgdbm")) return 2;
        if (d.startsWith("pgd") || d.startsWith("postgraduatediploma")) return 1;
        if (d.contains("diploma")) return 3;
        // postgraduate: two years
        if (d.startsWith("mba") || d.startsWith("mtech") || d.equals("me") || d.startsWith("meng") || d.startsWith("mca") || d.startsWith("msc") || d.startsWith("ma")
                || d.startsWith("mcom") || d.startsWith("ms") || d.startsWith("mpharm") || d.startsWith("march") || d.startsWith("mdes") || d.startsWith("med")
                || d.startsWith("llm") || d.startsWith("mphil") || d.startsWith("mvoc")) return 2;
        // bachelor of nursing, agriculture, hotel management, physiotherapy are four years even though they start with "bsc"
        if (d.startsWith("bscnursing") || d.startsWith("bscagri") || d.startsWith("bschm") || d.startsWith("bscfor")) return 4;
        if (d.startsWith("llb")) return 3;
        if (d.startsWith("bsc") || d.startsWith("bca") || d.startsWith("ba") || d.startsWith("bcom") || d.startsWith("bba") || d.startsWith("bms") || d.startsWith("bbm")
                || d.startsWith("bvoc")) return 3;
        return DEFAULT_YEARS;
    }

    /** 1 = first year ... courseYears = final year; 0 = already passed out (the batch's year has gone by). A far future batch counts as first year. */
    public static int yearOfStudy(int batchYear, String degree, LocalDate today) { return yearOfStudy(batchYear, courseYears(degree), today, DEFAULT_START_MONTH); }

    public static int yearOfStudy(int batchYear, int courseYears, LocalDate today, int startMonth) {
        int start = startYear(today, startMonth);
        if (batchYear <= start) return 0;
        return Math.max(1, Math.min(courseYears, courseYears - (batchYear - (start + 1))));
    }

    public static boolean isFinalYear(int batchYear, String degree, LocalDate today) {
        int duration = courseYears(degree);
        int y = yearOfStudy(batchYear, duration, today, DEFAULT_START_MONTH);
        return y != 0 && y == duration;
    }

    public static boolean isFinalYear(int yearOfStudy, int courseYears) { return yearOfStudy != 0 && yearOfStudy == courseYears; }
}
