package com.proveyu.cxo.application;

import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Dates a question names, in the ways people write them in India: "between 1 Jan 2026 and 31 Oct 2026", "15/09/2026 to 30/11/2026"
 * (day first), "2026-09-15", "March 2026", "Jan to June 2026", "1 march se 30 june tak", "since 1 Aug 2026", "before Sept 2026",
 * "August 2026 ke baad". The year inside a date is part of the date, never a batch: {@link #strip} gives the question without them,
 * which is what the year and batch readers look at ("batch 2027 offers between 1 Jan 2026 and 31 Oct 2026" is batch 2027 only).
 */
final class DateRanges {

    private DateRanges() {}

    /** A period asked for; either end may be open (null). {@code text} is the part of the question that names it. */
    record Range(LocalDate from, LocalDate to, int start, int end) {}

    private static final String MONTH = "(jan(?:uary)?|feb(?:ruary)?|mar(?:ch)?|apr(?:il)?|may|june?|july?|aug(?:ust)?|sep(?:t(?:ember)?)?|oct(?:ober)?|nov(?:ember)?|dec(?:ember)?)";
    private static final String ORD = "(?:st|nd|rd|th)?";

    /** One date: numeric (day first, or ISO), day and month name, month name and day, or a whole month (with or without its year). */
    private static final Pattern DATE = Pattern.compile(
            "(?<![\\d/.-])(?<iy>20\\d{2})-(?<im>\\d{1,2})-(?<id>\\d{1,2})(?![\\d/.-])"
                    + "|(?<![\\d/.-])(?<nd>\\d{1,2})[/.-](?<nm>\\d{1,2})[/.-](?<ny>20\\d{2}|\\d{2})(?![\\d/.-])"
                    + "|\\b(?<dd>\\d{1,2})" + ORD + "\\s*(?:of\\s+)?(?<dm>" + MONTH + ")\\b\\.?,?(?:\\s*'?(?<dy>20\\d{2}))?(?!\\d)"
                    + "|\\b(?<md>" + MONTH + ")\\b\\.?\\s+(?<mdd>\\d{1,2})" + ORD + "(?!\\d)(?:\\s*,?\\s*(?<mdy>20\\d{2}))?(?!\\d)"
                    + "|\\b(?<mm>" + MONTH + ")\\b\\.?(?:\\s*'?,?\\s*(?<my>20\\d{2}))?(?!\\d)",
            Pattern.CASE_INSENSITIVE);

    private static final Pattern JOIN = Pattern.compile("^\\s*(?:to|till|until|through|thru|upto|up\\s+to|and|aur|se|-|–|—|&)\\s*$", Pattern.CASE_INSENSITIVE);
    private static final Pattern BEFORE_FROM = Pattern.compile("(?:\\b(?:between|from|since|starting(?:\\s+from)?)\\s*)$", Pattern.CASE_INSENSITIVE);
    private static final Pattern RANGE_END = Pattern.compile("^\\s*(?:tak|ke\\s+beech|ke\\s+bich|inclusive)\\b", Pattern.CASE_INSENSITIVE);

    /** A date found in the text: its first and last day (a whole month for "March 2026"), whether it named its year and day. */
    private record Tok(int start, int end, int day, int month, Integer year, boolean wholeMonth, boolean bareMonth) {
        LocalDate first(int y) { return wholeMonth ? LocalDate.of(y, month, 1) : LocalDate.of(y, month, day); }
        LocalDate last(int y) { return wholeMonth ? LocalDate.of(y, month, 1).plusMonths(1).minusDays(1) : LocalDate.of(y, month, day); }
    }

    /** The period the question names, or null. Only the first one counts (one period per question). */
    static Range find(String prompt) {
        return find(prompt, LocalDate.now());
    }

    static Range find(String prompt, LocalDate today) {
        if (prompt == null || prompt.isBlank()) return null;
        List<Tok> toks = tokens(prompt);
        for (int i = 0; i < toks.size(); i++) {
            Tok a = toks.get(i);
            // a range: "<date> to <date>", "between <date> and <date>", "<date> se <date> tak"
            if (i + 1 < toks.size() && JOIN.matcher(prompt.substring(a.end(), toks.get(i + 1).start())).find()) {
                Tok b = toks.get(i + 1);
                Range r = range(prompt, a, b, today);
                if (r != null) return r;
            }
            if (a.bareMonth()) continue; // "may", "march" alone are words, not dates
            Range r = single(prompt, a, today);
            if (r != null) return r;
        }
        return null;
    }

    /** The question with the period's words taken out (so its years are not read as batches); the question itself when it names none. */
    static String strip(String prompt) {
        Range r = find(prompt);
        if (r == null) return prompt;
        return (prompt.substring(0, r.start()) + " " + prompt.substring(r.end())).replaceAll("\\s{2,}", " ").strip();
    }

    /** "1 Jan 2026 – 31 Oct 2026", "from 1 Aug 2026", "until 30 Sep 2026". */
    static String label(LocalDate from, LocalDate to) {
        if (from != null && to != null) {
            if (from.getDayOfMonth() == 1 && to.equals(from.plusMonths(1).minusDays(1))) return month(from) + " " + from.getYear();
            return day(from) + " – " + day(to);
        }
        if (from != null) return "from " + day(from);
        if (to != null) return "until " + day(to);
        return "";
    }

    private static String day(LocalDate d) {
        return d.getDayOfMonth() + " " + month(d) + " " + d.getYear();
    }

    private static String month(LocalDate d) {
        return d.getMonth().getDisplayName(TextStyle.SHORT, Locale.ENGLISH);
    }

    // ------------------------------------------------------------------ reading

    private static List<Tok> tokens(String text) {
        List<Tok> out = new ArrayList<>();
        Matcher m = DATE.matcher(text);
        while (m.find()) {
            Tok t = tok(m);
            if (t != null) out.add(t);
        }
        return out;
    }

    private static Tok tok(Matcher m) {
        try {
            if (m.group("iy") != null) return valid(new Tok(m.start(), m.end(), num(m.group("id")), num(m.group("im")), num(m.group("iy")), false, false));
            if (m.group("ny") != null) {
                int y = num(m.group("ny"));
                return valid(new Tok(m.start(), m.end(), num(m.group("nd")), num(m.group("nm")), y < 100 ? 2000 + y : y, false, false));
            }
            if (m.group("dm") != null) return valid(new Tok(m.start(), m.end(), num(m.group("dd")), month(m.group("dm")), year(m.group("dy")), false, false));
            if (m.group("md") != null) return valid(new Tok(m.start(), m.end(), num(m.group("mdd")), month(m.group("md")), year(m.group("mdy")), false, false));
            if (m.group("mm") != null) {
                Integer y = year(m.group("my"));
                return new Tok(m.start(), m.end(), 1, month(m.group("mm")), y, true, y == null);
            }
        } catch (DateTimeException | NumberFormatException e) {
            return null; // "31/02/2026", "45 March": not a date
        }
        return null;
    }

    /** A day that exists in its month (in a leap year when the year is not given, so "29 Feb" is not thrown away too early). */
    private static Tok valid(Tok t) {
        LocalDate.of(t.year() == null ? 2028 : t.year(), t.month(), t.day());
        return t;
    }

    private static Range range(String text, Tok a, Tok b, LocalDate today) {
        try {
            // a year written once covers both ends: "1 march se 30 june 2026 tak", "Jan to June 2026"
            int yb = b.year() != null ? b.year() : a.year() != null ? a.year() : today.getYear();
            int ya = a.year() != null ? a.year() : yb;
            LocalDate from = a.first(ya), to = b.last(yb);
            if (a.year() == null && from.isAfter(to)) from = a.first(ya - 1); // "Nov to Feb 2026": November 2025
            if (a.year() == null && b.year() == null && from.isAfter(today)) { from = from.minusYears(1); to = to.minusYears(1); } // no year: the latest such period so far
            if (from.isAfter(to)) return null;
            int start = a.start();
            Matcher pre = BEFORE_FROM.matcher(text.substring(0, a.start()));
            if (pre.find()) start = pre.start();
            int end = b.end();
            Matcher post = RANGE_END.matcher(text.substring(b.end()));
            if (post.find()) end = b.end() + post.end();
            return new Range(from, to, start, end);
        } catch (DateTimeException e) {
            return null;
        }
    }

    private static final Pattern SINCE = Pattern.compile("\\b(since|from|starting(?:\\s+from)?|after|post)\\s*$", Pattern.CASE_INSENSITIVE);
    private static final Pattern UNTIL = Pattern.compile("\\b(before|till|until|upto|up\\s+to|by|prior\\s+to)\\s*$", Pattern.CASE_INSENSITIVE);
    private static final Pattern HI_AFTER = Pattern.compile("^\\s*(ke\\s+baad|ke\\s+bad|baad|onwards|onward)\\b", Pattern.CASE_INSENSITIVE);
    private static final Pattern HI_FROM = Pattern.compile("^\\s*se\\b(?!\\s+pehle|\\s+pahle)", Pattern.CASE_INSENSITIVE);
    private static final Pattern HI_BEFORE = Pattern.compile("^\\s*(se\\s+pehle|se\\s+pahle|ke\\s+pehle|ke\\s+pahle|pehle|pahle)\\b", Pattern.CASE_INSENSITIVE);
    private static final Pattern HI_UNTIL = Pattern.compile("^\\s*tak\\b", Pattern.CASE_INSENSITIVE);

    /** One date with what is said around it: "since 1 Aug 2026", "before Sept 2026", "March 2026", "5 March 2026 ke baad". */
    private static Range single(String text, Tok t, LocalDate today) {
        try {
            int y = t.year() != null ? t.year() : today.getYear();
            if (t.year() == null && t.first(y).isAfter(today)) y--; // "since 1 March" with no year: the last 1 March so far
            LocalDate first = t.first(y), last = t.last(y);
            String before = text.substring(0, t.start()), after = text.substring(t.end());
            Matcher m;
            if ((m = SINCE.matcher(before)).find()) {
                String w = m.group(1).toLowerCase(Locale.ROOT);
                return new Range(w.equals("after") || w.equals("post") ? last.plusDays(1) : first, null, m.start(), t.end());
            }
            if ((m = UNTIL.matcher(before)).find()) {
                String w = m.group(1).toLowerCase(Locale.ROOT);
                return new Range(null, w.equals("before") || w.startsWith("prior") ? first.minusDays(1) : last, m.start(), t.end());
            }
            if ((m = HI_BEFORE.matcher(after)).find()) return new Range(null, first.minusDays(1), t.start(), t.end() + m.end());
            if ((m = HI_AFTER.matcher(after)).find()) {
                boolean onwards = m.group(1).toLowerCase(Locale.ROOT).startsWith("onward");
                return new Range(onwards ? first : last.plusDays(1), null, t.start(), t.end() + m.end());
            }
            if ((m = HI_FROM.matcher(after)).find()) return new Range(first, null, t.start(), t.end() + m.end());
            if ((m = HI_UNTIL.matcher(after)).find()) return new Range(null, last, t.start(), t.end() + m.end());
            // the date itself: one day, or one whole month ("in March 2026", "march 2026 mein")
            if (t.wholeMonth() && t.year() == null) return null; // "march" with no year and no range around it: not clear enough
            return new Range(first, last, t.start(), t.end());
        } catch (DateTimeException e) {
            return null;
        }
    }

    private static int num(String s) {
        return Integer.parseInt(s);
    }

    private static Integer year(String s) {
        return s == null ? null : Integer.parseInt(s);
    }

    private static int month(String name) {
        String n = name.toLowerCase(Locale.ROOT);
        String[] keys = {"jan", "feb", "mar", "apr", "may", "jun", "jul", "aug", "sep", "oct", "nov", "dec"};
        for (int i = 0; i < keys.length; i++) if (n.startsWith(keys[i])) return i + 1;
        throw new DateTimeException("no month " + name);
    }
}
