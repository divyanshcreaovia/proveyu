package com.proveyu.student.resume.application;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Best-effort import of an uploaded PDF resume: finds the name, contact details and sections, and splits them into items and bullets.
 * It cannot be perfect on every layout, so the editor tells the student to review the result.
 */
final class ResumeImporter {

    private ResumeImporter() {}

    private static final Pattern EMAIL = Pattern.compile("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}");
    private static final Pattern PHONE = Pattern.compile("(?:\\+?\\d{1,3}[\\s-]?)?\\(?\\d{3,5}\\)?[\\s-]?\\d{3,5}(?:[\\s-]?\\d{3,5})?");
    private static final Pattern LINKEDIN = Pattern.compile("(https?://)?(www\\.)?linkedin\\.com/[^\\s|,]+", Pattern.CASE_INSENSITIVE);
    private static final Pattern GITHUB = Pattern.compile("(https?://)?(www\\.)?github\\.com/[^\\s|,]+", Pattern.CASE_INSENSITIVE);
    private static final Pattern BULLET = Pattern.compile("^\\s*[•●▪■◦‣∙·*\\-–—]\\s*(.+)$");
    private static final String MONTH = "(?:Jan|Feb|Mar|Apr|May|Jun|Jul|Aug|Sep|Sept|Oct|Nov|Dec)[a-z]*\\.?";
    private static final String DATE = "(?:" + MONTH + "\\s+\\d{4}|\\d{1,2}/\\d{4}|\\d{4})";
    private static final Pattern RANGE = Pattern.compile("(" + DATE + ")\\s*(?:-|–|—|to)\\s*(" + DATE + "|Present|Current|Ongoing|Now)", Pattern.CASE_INSENSITIVE);
    private static final Pattern SINGLE_DATE = Pattern.compile("\\b(" + DATE + ")\\b", Pattern.CASE_INSENSITIVE);

    private static final Map<String, String> HEADINGS = new LinkedHashMap<>();
    static {
        for (String h : new String[]{"education", "academics", "academic background", "academic qualification", "academic qualifications"}) HEADINGS.put(h, "education");
        for (String h : new String[]{"experience", "work experience", "professional experience", "internships", "internship", "internship experience", "employment", "work history"}) HEADINGS.put(h, "experience");
        for (String h : new String[]{"projects", "academic projects", "personal projects", "key projects", "project work"}) HEADINGS.put(h, "projects");
        for (String h : new String[]{"skills", "technical skills", "key skills", "core competencies", "technologies", "tech stack"}) HEADINGS.put(h, "skills");
        for (String h : new String[]{"summary", "professional summary", "career objective", "objective", "profile", "profile summary", "about me", "about"}) HEADINGS.put(h, "summary");
        for (String h : new String[]{"certifications", "certificates", "courses", "licenses and certifications"}) HEADINGS.put(h, "certifications");
        for (String h : new String[]{"achievements", "awards", "accomplishments", "honors", "honours", "achievements and awards", "extracurricular", "extracurricular activities"}) HEADINGS.put(h, "achievements");
        for (String h : new String[]{"languages"}) HEADINGS.put(h, "languages");
    }
    private static final Map<String, String> TITLES = Map.of("education", "Education", "experience", "Experience", "projects", "Projects", "skills", "Skills",
            "summary", "Summary", "certifications", "Certifications", "achievements", "Achievements", "languages", "Languages");

    private static final Pattern DURATION = Pattern.compile("\\b\\d+\\s*(?:Years?|Yrs?)(?:\\s+\\d+\\s*(?:Months?|Mos?))?\\b|\\b\\d+\\s*(?:Months?|Mos?)\\b", Pattern.CASE_INSENSITIVE);
    private static final Pattern TERMINAL = Pattern.compile("[.!?:;]$");

    /** `text` should be read in visual order (PdfText.readVisual), so that a date written at the right of a title stays on that title's line. */
    static ObjectNode parse(String text, ObjectMapper om) {
        List<String> lines = new ArrayList<>();
        // Word and LaTeX PDFs are full of invisible characters: no-break spaces, soft hyphens, private-use bullets.
        String clean = text.replace('\u00a0', ' ').replace('\u2007', ' ').replace('\u202f', ' ').replace("\u00ad", "").replace("\u200b", "")
                .replace('\u2011', '-').replace('\uf0b7', '\u2022').replace('\uf0a7', '\u25aa').replace('\u00b7', '\u00b7');
        for (String raw : clean.split("\\R")) {
            String l = raw.trim().replaceAll("\\s{2,}", " ");
            if (l.isEmpty() && (lines.isEmpty() || lines.get(lines.size() - 1).isEmpty())) continue; // one blank at most, none at the start
            lines.add(l);
        }
        int firstHeading = lines.size();
        for (int i = 0; i < lines.size(); i++) if (isHeading(lines.get(i))) { firstHeading = i; break; }
        List<String> header = lines.subList(0, firstHeading).stream().filter(l -> !l.isEmpty()).toList();

        ObjectNode root = om.createObjectNode();
        root.put("version", 1);
        ObjectNode basics = root.putObject("basics");
        String name = "";
        int nameAt = -1;
        for (int i = 0; i < header.size(); i++) {
            String l = header.get(i).replaceAll("(?i)\\b(e-?mail|mobile|phone|tel|contact)\\s*:?", " ").replaceAll("https?://\\S+|www\\.\\S+|\\S+\\.(?:com|in|io|dev|net|org)\\S*", " ");
            l = EMAIL.matcher(l).replaceAll(" ");
            l = PHONE.matcher(l).replaceAll(" ").replaceAll("\\s+", " ").trim();
            if (l.isEmpty() || l.length() > 40 || l.split("\\s+").length > 5) continue;
            if (l.matches("^[\\p{L}.' -]+$") && !isHeading(l)) { name = titleCase(l); nameAt = i; break; }
        }
        basics.put("name", name);
        String headline = "";
        String placeFromHeadline = "";
        for (int i = nameAt + 1; i < header.size() && nameAt >= 0; i++) {
            String l = header.get(i);
            if (EMAIL.matcher(l).find() || !phoneOf(l).isEmpty() || l.length() > 80) continue;
            if (l.contains("|")) { // "Java Developer | Pune, India"
                String[] seg = l.split("\\s*\\|\\s*");
                if (seg.length == 2 && looksLikePlace(seg[1]) && !looksLikePlace(seg[0])) { headline = seg[0].trim(); placeFromHeadline = seg[1].trim(); break; }
                continue;
            }
            if (l.matches("(?i)^(address|location|city)\\s*:.*")) continue;
            headline = l; break;
        }
        basics.put("headline", headline);
        String all = String.join("\n", header);
        basics.put("email", first(EMAIL, all));
        basics.put("phone", phoneOf(all));
        String place = locationOf(header);
        basics.put("location", place.isEmpty() ? placeFromHeadline : place);
        basics.put("website", "");
        basics.put("linkedin", first(LINKEDIN, text));
        basics.put("github", first(GITHUB, text));

        Map<String, List<String>> blocks = new LinkedHashMap<>();
        Map<String, String> titles = new HashMap<>();
        String current = null;
        for (int i = firstHeading; i < lines.size(); i++) {
            String l = lines.get(i);
            String h = headingOf(l);
            // "Languages" inside Skills is a label (Languages: Java, Python), unless spoken languages follow.
            if ("languages".equals(h) && "skills".equals(current) && !spokenNext(lines, i)) h = null;
            if (h != null) {
                current = h;
                blocks.computeIfAbsent(h, k -> new ArrayList<>());
                if (h.equals("custom")) titles.put(h, titleCase(l));
                continue;
            }
            if (current != null) blocks.get(current).add(l);
        }
        ArrayNode sections = root.putArray("sections");
        for (var e : blocks.entrySet()) {
            List<String> body = e.getValue().stream().filter(l -> !l.isEmpty()).toList();
            if (body.isEmpty()) continue;
            ObjectNode sec = sections.addObject();
            sec.put("id", "s-" + e.getKey());
            sec.put("type", e.getKey());
            sec.put("title", titles.getOrDefault(e.getKey(), TITLES.get(e.getKey())));
            sec.put("visible", true);
            ArrayNode items = sec.putArray("items");
            switch (e.getKey()) {
                case "summary" -> item(om, items).put("text", String.join(" ", body));
                case "skills" -> skills(om, items, body);
                case "certifications", "languages", "custom" -> body.forEach(l -> item(om, items).put("title", unbullet(l)));
                case "achievements" -> joinWrapped(body).forEach(l -> item(om, items).put("title", unbullet(l)));
                default -> entries(om, items, e.getValue(), e.getKey().equals("education"));
            }
        }
        return root;
    }

    /** How much of a resume was recognised: used to pick the better of two readings of the same PDF. */
    static int quality(JsonNode root) {
        int q = 0;
        JsonNode b = root.path("basics");
        for (String k : new String[]{"name", "email", "phone", "headline", "location"}) if (!b.path(k).asText("").isEmpty()) q += 2;
        for (JsonNode s : root.path("sections")) {
            for (JsonNode it : s.path("items")) {
                q += 1;
                if (!it.path("start").asText("").isEmpty() || !it.path("end").asText("").isEmpty()) q += 3;
                if (!it.path("title").asText("").isEmpty()) q += 1;
                q += Math.min(it.path("bullets").size(), 6);
            }
        }
        return q;
    }

    private static final Pattern SPOKEN = Pattern.compile("(?i)\\b(english|hindi|marathi|gujarati|tamil|telugu|kannada|malayalam|bengali|punjabi|urdu|french|german|spanish|japanese|mandarin|chinese|arabic|russian)\\b");

    private static boolean spokenNext(List<String> lines, int at) {
        for (int j = at + 1; j < lines.size() && j <= at + 2; j++) if (!lines.get(j).isEmpty()) return SPOKEN.matcher(lines.get(j)).find();
        return false;
    }

    private static boolean isHeading(String l) { return headingOf(l) != null; }

    private static String headingOf(String l) {
        if (l.isEmpty() || l.length() >= 40) return null;
        String k = key(l);
        String h = HEADINGS.get(k);
        if (h != null) return h;
        return OTHER_HEADINGS.contains(k) ? "custom" : null;
    }

    private static final Set<String> OTHER_HEADINGS = Set.of("additional information", "additional info", "interests", "hobbies", "personal details", "other");

    private static boolean looksLikePlace(String t) {
        return t.matches("^[\\p{L}.' -]+,\\s*[\\p{L}.' -]+$") && t.length() <= 50;
    }

    /** A place from the header: a part of the contact line, or a line like "Pune, India" / "Address: Pune, India". */
    private static String locationOf(List<String> header) {
        for (String l : header) {
            Matcher a = Pattern.compile("(?i)^(?:address|location|city)\\s*:\\s*(.+)$").matcher(l);
            if (a.matches()) return a.group(1).trim();
        }
        for (String l : header) {
            for (String seg : l.split("\\s*[|•·]\\s*")) {
                String t = seg.trim();
                if (looksLikePlace(t) && !t.contains("@") && !t.matches("(?i).*\\b(linkedin|github|www)\\b.*") && !t.matches("(?i).*\\d.*")) return t;
            }
        }
        return "";
    }

    private static void skills(ObjectMapper om, ArrayNode items, List<String> lines) {
        List<String> loose = new ArrayList<>();
        for (String l : lines) {
            String line = unbullet(l);
            int c = line.indexOf(':');
            if (c > 0 && c < 40) { ObjectNode it = item(om, items); it.put("title", line.substring(0, c).trim()); it.put("text", line.substring(c + 1).trim()); }
            else loose.add(line);
        }
        if (!loose.isEmpty()) { ObjectNode it = item(om, items); it.put("title", "Skills"); it.put("text", String.join(", ", loose)); }
    }

    /** True when `prev` is probably cut by the page width and continues on the next line. */
    private static boolean continues(String prev, String next, int widest) {
        if (next.isEmpty() || prev.isEmpty()) return false;
        if (Character.isLowerCase(next.charAt(0))) return true;
        return prev.length() >= widest * 0.8 && !TERMINAL.matcher(prev).find();
    }

    private static int widest(List<String> lines) {
        return lines.stream().mapToInt(String::length).max().orElse(0);
    }

    /** Lines of a list written without bullet signs: a line that fills the width and has no full stop goes on. */
    private static List<String> joinWrapped(List<String> lines) {
        int w = widest(lines);
        List<String> out = new ArrayList<>();
        for (String l : lines) {
            if (!out.isEmpty() && !BULLET.matcher(l).matches() && continues(out.get(out.size() - 1), l, w)) out.set(out.size() - 1, out.get(out.size() - 1) + " " + l);
            else out.add(l);
        }
        return out;
    }

    /**
     * Splits education / experience / project lines into items. A line with a date range starts an item (its title), a blank line after bullets
     * starts the next one, and wrapped lines are joined, because many PDFs draw their bullet signs as graphics and so have no "•" in the text.
     */
    private static void entries(ObjectMapper om, ArrayNode items, List<String> lines, boolean education) {
        int w = widest(lines.stream().filter(l -> !l.isEmpty()).toList());
        ObjectNode cur = null;
        ArrayNode bullets = null;
        StringBuilder buf = new StringBuilder();
        int heads = 0;
        boolean needNew = true;
        String prev = "";
        for (String l : lines) {
            if (l.isEmpty()) {
                flush(om, bullets, buf);
                if (cur != null && (bullets.size() > 0 || (education && heads >= 2))) needNew = true;
                prev = "";
                continue;
            }
            Matcher b = BULLET.matcher(l);
            if (b.matches() && cur != null && !RANGE.matcher(l).find()) {
                flush(om, bullets, buf);
                buf.append(b.group(1).trim());
                prev = l;
                continue;
            }
            boolean dated = RANGE.matcher(l).find() && stripDates(l).length() <= 90;
            if (dated && stripDates(l).replaceAll("[|,\\-–—\\s]", "").isEmpty() && cur != null && !needNew && bullets.size() == 0 && buf.length() == 0) {
                takeDates(cur, l); // a line with only dates, under the title of the item it belongs to
                prev = l;
                continue;
            }
            // Some PDFs have no blank line between entries: a short title-like line right after a finished bullet starts the next entry.
            boolean afterBullet = cur != null && bullets.size() + (buf.length() > 0 ? 1 : 0) > 0 && !prev.isEmpty() && TERMINAL.matcher(stripAbbrev(prev)).find();
            if (cur != null && !needNew && !dated && afterBullet && titleLike(l, w) && !continues(prev, l, w)) needNew = true;
            boolean body = cur != null && !needNew && !dated && (bullets.size() > 0 || buf.length() > 0 || heads >= (education ? 2 : 1) && !shortHead(l, w));
            if (body) {
                if (buf.length() > 0 && continues(prev, l, w)) buf.append(' ').append(l);
                else { flush(om, bullets, buf); buf.append(l); }
                prev = l;
                continue;
            }
            // Company line first, then "Role  dates": the company line was taken as a title of its own; give it to this item as the subtitle.
            if (dated && cur != null && !needNew && heads == 1 && bullets.size() == 0 && buf.length() == 0
                    && cur.path("start").asText("").isEmpty() && cur.path("end").asText("").isEmpty() && cur.path("subtitle").asText("").isEmpty()) {
                String org = cur.path("title").asText("");
                String rest = takeDates(cur, l);
                cur.put("title", rest.isEmpty() ? org : rest);
                if (!rest.isEmpty()) cur.put("subtitle", org);
                heads = 2; prev = l;
                continue;
            }
            if (cur == null || needNew || dated) {
                flush(om, bullets, buf);
                cur = item(om, items); bullets = (ArrayNode) cur.get("bullets"); heads = 0; needNew = false;
            }
            String rest = takeDates(cur, l);
            if (rest.isEmpty()) { prev = l; continue; }
            if (heads == 0) {
                int at = education ? -1 : splitAt(rest);
                if (at > 0) { cur.put("title", rest.substring(0, at).trim()); cur.put("subtitle", rest.substring(at).replaceAll("^\\s*(?:[–—-]|\\bat\\b|@)\\s*", "").trim()); heads = 1; }
                else cur.put("title", rest);
            } else if (heads == 1 && cur.path("subtitle").asText("").isEmpty()) cur.put("subtitle", rest);
            else { flush(om, bullets, buf); buf.append(rest); }
            heads++;
            prev = l;
        }
        flush(om, bullets, buf);
    }

    private static String stripAbbrev(String l) { return l.replaceAll("(?i)\\b(?:ltd|inc|pvt|corp|co|llc|llp|dept|univ|st)\\.$", "").trim(); }

    /** A line that fills the column to its edge is a sentence that wrapped, not a title. */
    private static boolean titleLike(String l, int widest) {
        return shortHead(l, widest) && Character.isUpperCase(l.charAt(0)) && !TERMINAL.matcher(stripAbbrev(l)).find();
    }

    private static boolean shortHead(String l, int widest) { return l.length() <= 70 && l.length() < widest * 0.85 && !TERMINAL.matcher(stripAbbrev(l)).find(); }

    /** Where "Role – Company" splits, or -1. */
    private static int splitAt(String s) {
        Matcher m = Pattern.compile("\\s[–—]\\s|\\s\\|\\s|\\sat\\s").matcher(s);
        return m.find() ? m.start() : -1;
    }

    private static void flush(ObjectMapper om, ArrayNode bullets, StringBuilder buf) {
        if (buf.length() > 0 && bullets != null) bullets.add(buf.toString().trim());
        buf.setLength(0);
    }

    private static String stripDates(String l) {
        return RANGE.matcher(l).replaceFirst("").trim();
    }

    /** Puts a date range, a single date or a duration found in `l` on the item and returns what is left of the line. */
    private static String takeDates(ObjectNode cur, String l) {
        String rest = l;
        Matcher r = RANGE.matcher(l);
        if (r.find()) {
            cur.put("start", r.group(1));
            String end = r.group(2);
            if (end.matches("(?i)present|current|ongoing|now")) cur.put("current", true); else cur.put("end", end);
            rest = l.substring(0, r.start()) + " " + l.substring(r.end());
        } else {
            Matcher d = SINGLE_DATE.matcher(l);
            Matcher dur = DURATION.matcher(l);
            if (d.find() && cur.path("end").asText("").isEmpty()) { cur.put("end", d.group(1)); rest = l.substring(0, d.start()) + " " + l.substring(d.end()); }
            else if (dur.find() && cur.path("meta").asText("").isEmpty()) { cur.put("meta", dur.group().trim()); rest = l.substring(0, dur.start()) + " " + l.substring(dur.end()); }
        }
        return rest.replaceAll("\\s+", " ").replaceAll("^[|,\\-–—\\s]+|[|,\\-–—\\s]+$", "");
    }

    private static ObjectNode item(ObjectMapper om, ArrayNode items) {
        ObjectNode it = items.addObject();
        it.put("id", "i-" + UUID.randomUUID().toString().substring(0, 8));
        it.put("title", "");
        it.put("subtitle", "");
        it.put("location", "");
        it.put("start", "");
        it.put("end", "");
        it.put("current", false);
        it.put("meta", "");
        it.put("url", "");
        it.put("text", "");
        it.putArray("bullets");
        return it;
    }

    private static String key(String l) {
        return l.toLowerCase(Locale.ROOT).replaceAll("[^a-z ]", "").replaceAll("\\s+", " ").trim();
    }

    private static String unbullet(String l) {
        Matcher m = BULLET.matcher(l);
        return m.matches() ? m.group(1).trim() : l.trim();
    }

    private static String first(Pattern p, String s) {
        Matcher m = p.matcher(s);
        return m.find() ? m.group().replaceAll("[.,;]$", "") : "";
    }

    private static String phoneOf(String s) {
        Matcher m = PHONE.matcher(s);
        while (m.find()) if (m.group().replaceAll("\\D", "").length() >= 10) return m.group().trim();
        return "";
    }

    private static String titleCase(String s) {
        StringBuilder sb = new StringBuilder();
        for (String w : s.trim().split("\\s+")) {
            if (sb.length() > 0) sb.append(' ');
            sb.append(w.equals(w.toUpperCase(Locale.ROOT)) && w.length() > 1 ? w.charAt(0) + w.substring(1).toLowerCase(Locale.ROOT) : w);
        }
        return sb.toString();
    }
}
