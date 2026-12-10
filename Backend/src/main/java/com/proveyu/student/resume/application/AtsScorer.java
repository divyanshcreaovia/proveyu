package com.proveyu.student.resume.application;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Scores a resume the way an applicant tracking system would read it: from plain text. Rule based, so the same resume always gets the same score.
 * Checks that cannot be made (the layout of a PDF that does not exist yet, the keyword match without a job description) are left out and the
 * rest is scaled to 100, so a missing input never drags the score down.
 */
public final class AtsScorer {

    private AtsScorer() {}

    public enum Status { PASS, WARN, FAIL, SKIPPED }

    public record Check(String key, String group, String label, int earned, int max, Status status, String detail, List<String> tips) {}

    public record Keywords(boolean applicable, int matched, int total, List<String> found, List<String> missing) {}

    public record Report(int score, String band, List<Check> checks, Keywords keywords, boolean fromPdf, int words, int pages) {}

    private static final Pattern EMAIL = Pattern.compile("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}");
    private static final Pattern PHONE = Pattern.compile("(\\+?\\d{1,3}[\\s-]?)?(\\(?\\d{3,5}\\)?[\\s-]?)?\\d{3,5}[\\s-]?\\d{3,5}");
    private static final Pattern PROFILE = Pattern.compile("(linkedin\\.com|github\\.com|gitlab\\.com|leetcode\\.com|portfolio|behance\\.net)", Pattern.CASE_INSENSITIVE);
    private static final Pattern BULLET = Pattern.compile("^\\s*[•●▪■◦‣∙·*\\-–—]\\s*(.+)$");
    private static final Pattern METRIC = Pattern.compile("(\\d+(\\.\\d+)?\\s?(%|x\\b|k\\b|\\+)|\\b\\d{2,}\\b|[₹$€]\\s?\\d|\\blakh|\\bcrore|\\bmillion)", Pattern.CASE_INSENSITIVE);
    private static final Pattern YEAR = Pattern.compile("\\b(19|20)\\d{2}\\b");
    private static final Pattern WEAK = Pattern.compile("\\b(responsible for|worked on|helped (with|in|to)|duties included|assisted (in|with)|involved in|was part of|hard[- ]?working|team player|results[- ]oriented)\\b",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern FIRST_PERSON = Pattern.compile("(^|\\s)(i|my|me)\\s", Pattern.CASE_INSENSITIVE);

    private static final Set<String> VERBS = new HashSet<>(Arrays.asList((
            "achieved accelerated administered analyzed analysed architected automated built championed collaborated completed configured conducted "
                    + "consolidated contributed coordinated created customized debugged decreased delivered deployed designed detected developed devised "
                    + "directed documented drove eliminated enabled engineered enhanced established evaluated executed expanded facilitated formulated "
                    + "generated guided identified implemented improved increased initiated innovated integrated introduced investigated launched led "
                    + "leveraged maintained managed mentored migrated modeled modelled monitored negotiated optimized optimised orchestrated organized "
                    + "organised owned partnered performed pioneered planned presented prioritized produced programmed proposed prototyped published "
                    + "reduced refactored released remodeled replaced researched resolved restructured reviewed revamped scaled secured served shipped "
                    + "simplified solved spearheaded standardized streamlined strengthened supervised supported tested trained transformed troubleshot "
                    + "upgraded validated visualized wrote won secured placed ranked authored cleaned computed crafted curated fine-tuned fixed mapped "
                    + "extended embedded exceeded founded hosted rebuilt rewrote simulated sorted won selected qualified earned organised volunteered").split(" ")));

    private static final List<String[]> SECTION_NAMES = List.of(
            new String[]{"education", "education", "academic", "qualification"},
            new String[]{"skills", "skills", "technical skills", "technologies", "tech stack", "core competencies"},
            new String[]{"experience", "experience", "work experience", "internship", "employment", "work history", "professional experience"},
            new String[]{"projects", "projects", "academic projects", "personal projects"},
            new String[]{"summary", "summary", "objective", "profile", "about me", "career objective", "professional summary"});

    public static Report score(String text, int pages, boolean fromPdf, String jobDescription) {
        String t = text == null ? "" : text.replace(' ', ' ');
        List<String> lines = Arrays.stream(t.split("\\R")).map(String::trim).filter(l -> !l.isEmpty()).toList();
        String lower = t.toLowerCase(Locale.ROOT);
        int words = t.isBlank() ? 0 : t.trim().split("\\s+").length;
        List<Check> checks = new ArrayList<>();

        // ---- contact (10)
        boolean email = EMAIL.matcher(t).find();
        boolean phone = hasPhone(t);
        boolean profile = PROFILE.matcher(t).find();
        checks.add(check("email", "Contact", "E-mail address", email ? 4 : 0, 4, email ? "Found." : "No e-mail address was found.", List.of("Add an e-mail address a recruiter can reply to.")));
        checks.add(check("phone", "Contact", "Phone number", phone ? 3 : 0, 3, phone ? "Found." : "No phone number was found.", List.of("Add a phone number with the country code.")));
        checks.add(check("profile", "Contact", "LinkedIn or GitHub link", profile ? 3 : 0, 3, profile ? "Found." : "No LinkedIn / GitHub link was found.",
                List.of("Add your LinkedIn and GitHub links. Recruiters look for them.")));

        // ---- sections (15)
        Set<String> headings = headings(lines);
        boolean edu = headings.contains("education");
        boolean skills = headings.contains("skills");
        boolean exp = headings.contains("experience") || headings.contains("projects");
        checks.add(check("sec-education", "Sections", "Education section", edu ? 5 : 0, 5, edu ? "Found." : "No \"Education\" heading found.", List.of("Add an Education section with your degree, college and year.")));
        checks.add(check("sec-skills", "Sections", "Skills section", skills ? 4 : 0, 4, skills ? "Found." : "No \"Skills\" heading found.", List.of("Add a Skills section. ATS matches your keywords from here.")));
        checks.add(check("sec-experience", "Sections", "Experience or projects", exp ? 6 : 0, 6, exp ? "Found." : "No \"Experience\", \"Internship\" or \"Projects\" heading found.",
                List.of("Add at least one project or internship. Freshers should lead with projects.")));

        // ---- bullet quality (25)
        List<String> bullets = new ArrayList<>();
        for (String l : lines) {
            Matcher m = BULLET.matcher(l);
            if (m.matches()) bullets.add(m.group(1).trim());
        }
        int n = bullets.size();
        int withVerb = 0, withMetric = 0, totalWords = 0, weak = 0, firstPerson = 0;
        for (String b : bullets) {
            String first = b.split("\\s+")[0].toLowerCase(Locale.ROOT).replaceAll("[^a-z-]", "");
            if (VERBS.contains(first)) withVerb++;
            if (METRIC.matcher(b).find()) withMetric++;
            totalWords += b.split("\\s+").length;
            if (WEAK.matcher(b).find()) weak++;
            if (FIRST_PERSON.matcher(" " + b + " ").find()) firstPerson++;
        }
        double avg = n == 0 ? 0 : (double) totalWords / n;
        checks.add(check("bullet-count", "Content", "Achievement bullets", Math.min(5, n), 5,
                n >= 5 ? n + " bullet points." : n == 0 ? "No bullet points found." : "Only " + n + " bullet points.",
                List.of("Describe each project or role in 2 to 4 bullets (aim for 5 or more in total).")));
        int verbPts = n == 0 ? 0 : (int) Math.round(8.0 * Math.min(1.0, (withVerb / (double) n) / 0.7));
        checks.add(check("action-verbs", "Content", "Bullets start with action verbs", verbPts, 8,
                n == 0 ? "No bullets to check." : withVerb + " of " + n + " bullets start with a strong verb.",
                List.of("Start bullets with verbs like Built, Designed, Reduced, Led. Avoid \"Responsible for\".")));
        int metricPts = n == 0 ? 0 : (int) Math.round(7.0 * Math.min(1.0, (withMetric / (double) n) / 0.3));
        checks.add(check("metrics", "Content", "Numbers and results", metricPts, 7,
                n == 0 ? "No bullets to check." : withMetric + " of " + n + " bullets contain a number.",
                List.of("Add numbers: users, speed-up, % improvement, team size, marks. Example: \"Cut API response time by 40%\".")));
        boolean lenOk = n > 0 && avg >= 8 && avg <= 30;
        checks.add(check("bullet-length", "Content", "Bullet length", lenOk ? 3 : 0, 3, n == 0 ? "No bullets to check." : "Average " + Math.round(avg) + " words per bullet.",
                List.of("Keep bullets between 8 and 30 words: one line or two.")));
        boolean clean = n > 0 && weak == 0 && firstPerson == 0;
        checks.add(check("weak-phrases", "Content", "No weak phrases", clean ? 2 : 0, 2,
                n == 0 ? "No bullets to check." : weak + firstPerson == 0 ? "None found." : (weak + firstPerson) + " bullets use weak or first-person phrases.",
                List.of("Remove \"responsible for\", \"worked on\", \"I\" and \"my\". Say what you did and what changed.")));

        // ---- length and format (10)
        boolean wordsOk = words >= 180 && words <= 800;
        checks.add(check("word-count", "Format", "Length of content", wordsOk ? 4 : words >= 120 && words <= 1000 ? 2 : 0, 4, words + " words.",
                List.of(words < 180 ? "Too short. Add projects, skills or achievements." : "Too long. Trim to the most relevant 1 to 2 pages (180 to 800 words).")));
        if (pages > 0) {
            checks.add(check("pages", "Format", "Page count", pages == 1 ? 3 : pages == 2 ? 2 : 0, 3, pages + (pages == 1 ? " page." : " pages."),
                    List.of("Freshers should fit on one page. Never go beyond two.")));
        }
        boolean years = YEAR.matcher(t).find();
        checks.add(check("dates", "Format", "Dates", years ? 3 : 0, 3, years ? "Dates found." : "No years found.", List.of("Add years to your education, projects and experience.")));

        // ---- parsing (15), only when there is a real PDF
        if (fromPdf) {
            long odd = t.chars().filter(c -> c == 0xFFFD || (c >= 0xE000 && c <= 0xF8FF)).count();
            boolean readable = words >= 60;
            checks.add(check("pdf-text", "Parsing", "Text can be read from the PDF", readable ? 4 : 0, 4, readable ? "Text extracted." : "Only " + words + " words could be read: the resume is nearly empty, or the PDF is an image.",
                    List.of("Add content. If this is a scanned image, export the resume as a text PDF instead.")));
            boolean noGarble = t.length() > 0 && odd * 100.0 / t.length() < 1.0;
            checks.add(check("pdf-glyphs", "Parsing", "No broken characters", noGarble ? 4 : 0, 4, noGarble ? "Characters read cleanly." : "Some characters are not readable.",
                    List.of("Icons and decorative fonts turn into broken characters. Use plain text for contact details.")));
            String head = String.join(" ", lines.stream().limit(6).toList());
            boolean contactTop = EMAIL.matcher(head).find() || hasPhone(head);
            checks.add(check("pdf-top", "Parsing", "Contact details at the top", contactTop ? 3 : 0, 3, contactTop ? "Found near the top." : "Contact details are not at the top of the text.",
                    List.of("Keep name and contact details at the very top, not in a header or footer.")));
            boolean nameFirst = !lines.isEmpty() && lines.get(0).matches("^[\\p{L}.' -]{3,40}$") && lines.get(0).trim().split("\\s+").length <= 5;
            checks.add(check("pdf-name", "Parsing", "Name is the first line", nameFirst ? 4 : 0, 4, nameFirst ? "Found." : "The first line is not your name.",
                    List.of("The first line of the resume should be only your name. Multi-column layouts can break the reading order.")));
        }

        // ---- keywords (25), only with a job description
        Keywords kw = new Keywords(false, 0, 0, List.of(), List.of());
        if (jobDescription != null && !jobDescription.isBlank()) {
            List<AtsKeywords.Term> terms = AtsKeywords.extract(jobDescription);
            String norm = AtsKeywords.normalize(t);
            List<String> found = new ArrayList<>(), missing = new ArrayList<>();
            int got = 0, all = 0;
            for (AtsKeywords.Term term : terms) {
                all += term.weight();
                if (AtsKeywords.contains(norm, term.term())) { got += term.weight(); found.add(term.term()); } else missing.add(term.term());
            }
            kw = new Keywords(true, found.size(), terms.size(), found, missing);
            int pts = all == 0 ? 0 : (int) Math.round(25.0 * got / all);
            checks.add(check("keywords", "Keywords", "Matches the job description", pts, 25,
                    all == 0 ? "No skills could be found in the job description." : found.size() + " of " + terms.size() + " keywords found.",
                    List.of("Add the missing keywords that you really have, in Skills and in your bullets.")));
        }

        int earned = 0, max = 0;
        for (Check c : checks) { earned += c.earned(); max += c.max(); }
        int score = max == 0 ? 0 : (int) Math.round(100.0 * earned / max);
        String band = score >= 80 ? "Excellent" : score >= 60 ? "Good" : score >= 40 ? "Needs work" : "Poor";
        return new Report(score, band, checks, kw, fromPdf, words, pages);
    }

    private static Check check(String key, String group, String label, int earned, int max, String detail, List<String> tips) {
        Status s = earned >= max ? Status.PASS : earned * 2 >= max ? Status.WARN : Status.FAIL;
        return new Check(key, group, label, earned, max, s, detail, s == Status.PASS ? List.of() : tips);
    }

    private static boolean hasPhone(String t) {
        Matcher m = PHONE.matcher(t);
        while (m.find()) {
            if (m.group().replaceAll("\\D", "").length() >= 10 && !YEAR.matcher(m.group()).matches()) return true;
        }
        return false;
    }

    /** Which standard sections appear as a heading line (short line made of a known heading word). */
    private static Set<String> headings(List<String> lines) {
        Set<String> found = new HashSet<>();
        for (String l : lines) {
            String s = l.toLowerCase(Locale.ROOT).replaceAll("[^a-z ]", "").trim();
            if (s.isEmpty() || s.split(" ").length > 4) continue;
            for (String[] names : SECTION_NAMES) {
                for (int i = 1; i < names.length; i++) if (s.equals(names[i]) || s.equals(names[i] + "s")) found.add(names[0]);
            }
        }
        return found;
    }
}
