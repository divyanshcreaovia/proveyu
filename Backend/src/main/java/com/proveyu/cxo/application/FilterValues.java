package com.proveyu.cxo.application;

import com.proveyu.cxo.application.SpecSanitizer.CollegeRef;
import com.proveyu.cxo.domain.CxoModel.Dimension;
import com.proveyu.cxo.domain.CxoModel.Filter;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The values a filter can take, read from the college's own records (recruiters, tiers, topics) or fixed by the platform (gender,
 * level, language), and the filters a question names in words: "TCS offers", "girls placed", "hard problems", "graphs",
 * "python submissions", "CGPA above 7.5". Nothing about any one college is written here.
 */
final class FilterValues {

    private FilterValues() {}

    static final List<String> LEVELS = List.of("Easy", "Medium", "Hard");
    static final List<String> GENDERS = List.of("Male", "Female", "Other", "Not given");
    static final List<String> LANGUAGES = List.of("cpp", "python", "java", "javascript");
    static final List<String> BACKLOGS = List.of("With backlogs", "No backlogs", "Not given");
    /** Drive types (and DIRECT: an offer recorded without a drive). */
    static final List<String> TYPES = List.of("ON_CAMPUS", "OFF_CAMPUS", "POOL", "INTERNSHIP", "PPO", "DIRECT");
    static final List<String> PERCENT_BANDS = List.of("Below 60%", "60-70%", "70-80%", "80-90%", "90% and above", "Not given");
    static final List<String> CTC_BANDS = List.of("Below 3 LPA", "3-5 LPA", "5-8 LPA", "8-12 LPA", "12-20 LPA", "20+ LPA");

    private static final Map<String, String> GENDER_WORDS = Map.ofEntries(
            Map.entry("female", "Female"), Map.entry("females", "Female"), Map.entry("girl", "Female"), Map.entry("girls", "Female"),
            Map.entry("women", "Female"), Map.entry("woman", "Female"), Map.entry("ladki", "Female"), Map.entry("ladkiyan", "Female"),
            Map.entry("ladkiyon", "Female"), Map.entry("f", "Female"),
            Map.entry("male", "Male"), Map.entry("males", "Male"), Map.entry("boy", "Male"), Map.entry("boys", "Male"), Map.entry("men", "Male"),
            Map.entry("man", "Male"), Map.entry("ladke", "Male"), Map.entry("ladkon", "Male"), Map.entry("m", "Male"),
            Map.entry("other", "Other"), Map.entry("not given", "Not given"));
    private static final Map<String, String> LANGUAGE_WORDS = Map.of("c++", "cpp", "cpp", "cpp", "python", "python", "py", "python",
            "java", "java", "javascript", "javascript", "js", "javascript", "node", "javascript");

    /** Words in company names that do not tell one recruiter from another. */
    private static final Set<String> COMPANY_NOISE = Set.of("ltd", "limited", "pvt", "private", "inc", "llp", "llc", "corp", "corporation", "co",
            "company", "group", "india", "technologies", "technology", "tech", "systems", "services", "solutions", "software", "consulting",
            "consultancy", "global", "international", "the", "and", "of");

    // ------------------------------------------------------------------ one value, as the college stores it

    /**
     * A value written by someone else (the model, a saved dashboard) as the value stored for this college: "tcs" is
     * "Tata Consultancy Services", "girls" is "Female", "c++" is "cpp". Null when it matches nothing on record.
     */
    static String resolve(Dimension dim, String raw, CollegeRef ref) {
        if (raw == null || raw.isBlank()) return null;
        String v = raw.strip();
        return switch (dim) {
            case GENDER -> GENDER_WORDS.getOrDefault(v.toLowerCase(Locale.ROOT), exact(v, GENDERS));
            case DIFFICULTY -> exact(v, LEVELS);
            case LANGUAGE -> LANGUAGE_WORDS.getOrDefault(v.toLowerCase(Locale.ROOT), exact(v, LANGUAGES));
            case COMPANY -> company(v, ref.companies());
            case TIER -> exact(v, ref.tiers());
            case TOPIC -> topic(v, ref.topics());
            case BACKLOG -> v.toLowerCase(Locale.ROOT).matches("(with|has|have|having|active)( active)? backlogs?|yes|true") ? "With backlogs"
                    : v.toLowerCase(Locale.ROOT).matches("(no|without|zero|clear)( active)? backlogs?|no|false|none") ? "No backlogs" : exact(v, BACKLOGS);
            case TYPE -> {
                String t = v.toUpperCase(Locale.ROOT).replaceAll("[\\s-]+", "_");
                yield t.startsWith("INTERN") ? "INTERNSHIP" : t.matches("PRE_?PLACEMENT(_OFFER)?") ? "PPO" : exact(t, TYPES);
            }
            case TENTH_BAND, TWELFTH_BAND -> exact(v, PERCENT_BANDS);
            case BRANCH -> BranchNames.resolve(v, ref);
            case CTC_BAND -> exact(v, CTC_BANDS);
            default -> null;
        };
    }

    private static String exact(String v, List<String> known) {
        for (String k : known) if (k.equalsIgnoreCase(v)) return k;
        return null;
    }

    /** A recruiter by its name, its name without "Ltd", "Pvt", "Technologies"..., or its initials ("TCS", "L&T" style). */
    static String company(String v, List<String> companies) {
        String exact = exact(v, companies);
        if (exact != null) return exact;
        String lower = v.toLowerCase(Locale.ROOT).strip(), key = core(v);
        String found = null;
        for (String c : companies) {
            List<String> aliases = companyAliases(c, companies); // unambiguous names only ("tata" with two Tata recruiters is none)
            if (aliases.contains(lower) || !key.isEmpty() && aliases.contains(key)) {
                if (found != null && !found.equals(c)) return null; // two recruiters fit: not a safe guess
                found = c;
            }
        }
        return found;
    }

    /** A topic by its title or one part of it: "graphs", "BST" and "trees" are "Trees and BST". */
    static String topic(String v, List<String> topics) {
        String exact = exact(v, topics);
        if (exact != null) return exact;
        String key = singular(v.toLowerCase(Locale.ROOT).strip());
        String found = null;
        for (String t : topics) {
            for (String part : parts(t)) {
                if (singular(part).equals(key)) {
                    if (found != null && !found.equals(t)) return null;
                    found = t;
                }
            }
        }
        return found;
    }

    // ------------------------------------------------------------------ filters named in a question

    /**
     * The filters a question names. A split asked for ("gender wise", "easy medium and hard", "language wise") is not a filter: only
     * one value of a split, or a few named recruiters / topics, narrows the rows.
     */
    static List<Filter> inQuestion(String prompt, CollegeRef ref, boolean coding) {
        String p = " " + prompt.toLowerCase(Locale.ROOT).replaceAll("[?!,;:()\"]", " ").replaceAll("\\s+", " ") + " ";
        List<Filter> out = new ArrayList<>();
        // recruiters (the college's own list), longest names first so "Tata Consultancy Services" wins over "Tata"
        Set<String> companies = new LinkedHashSet<>();
        List<String> byLength = new ArrayList<>(ref.companies());
        byLength.sort((a, b) -> b.length() - a.length());
        String rest = p;
        for (String c : byLength) {
            for (String alias : companyAliases(c, ref.companies())) {
                Matcher m = word(alias).matcher(rest);
                if (m.find()) {
                    companies.add(c);
                    rest = rest.substring(0, m.start()) + " " + rest.substring(m.end()); // a shorter name inside it is not another recruiter
                    break;
                }
            }
        }
        if (!companies.isEmpty() && companies.size() <= 10) out.add(new Filter(Dimension.COMPANY, new ArrayList<>(companies), null, null));
        else if (companies.isEmpty()) {
            // a recruiter that is not on record ("offers from Google"): its numbers are 0, which is the truth, and a note says why;
            // never the whole college's numbers under its name
            String unknown = unknownCompany(prompt, ref);
            if (unknown != null) out.add(Filter.of(Dimension.COMPANY, unknown));
        }
        // gender: one named, not "male vs female" / "gender wise"
        Set<String> genders = new LinkedHashSet<>();
        for (Map.Entry<String, String> e : GENDER_WORDS.entrySet()) {
            if (e.getKey().length() > 2 && !e.getKey().equals("other") && !e.getKey().equals("not given") && word(e.getKey()).matcher(p).find()) genders.add(e.getValue());
        }
        if (genders.size() == 1 && !p.contains("gender")) out.add(Filter.of(Dimension.GENDER, genders.iterator().next()));
        if (coding || p.contains("interview")) { // levels: of Code ground problems, or of AI interviews ("hard ai interviews")
            Set<String> levels = new LinkedHashSet<>();
            for (String l : LEVELS) if (word(l.toLowerCase(Locale.ROOT)).matcher(p).find()) levels.add(l);
            if (!levels.isEmpty() && levels.size() < LEVELS.size() && !p.contains("difficulty") && !p.contains("level wise")) {
                out.add(new Filter(Dimension.DIFFICULTY, new ArrayList<>(levels), null, null));
            }
        }
        if (coding) {
            Set<String> langs = new LinkedHashSet<>();
            for (Map.Entry<String, String> e : LANGUAGE_WORDS.entrySet()) {
                if (e.getKey().length() > 2 && (e.getKey().equals("c++") ? p.contains("c++") : word(e.getKey()).matcher(p).find())) langs.add(e.getValue());
            }
            if (p.contains(" java ") && langs.contains("javascript") && !word("javascript|js|node").matcher(p).find()) langs.remove("javascript");
            if (!langs.isEmpty() && langs.size() < LANGUAGES.size() && !p.contains("language wise") && !p.contains("languages")) {
                out.add(new Filter(Dimension.LANGUAGE, new ArrayList<>(langs), null, null));
            }
            Set<String> topics = new LinkedHashSet<>();
            for (String t : ref.topics()) {
                for (String part : parts(t)) {
                    if (part.length() >= 3 && word(part + "s?").matcher(p).find()) { topics.add(t); break; }
                }
            }
            if (!topics.isEmpty() && topics.size() <= 5 && !p.contains("topic wise") && !p.contains("by topic")) {
                out.add(new Filter(Dimension.TOPIC, new ArrayList<>(topics), null, null));
            }
        }
        // tiers named with the word "tier" or as "<name> companies / offers" ("dream companies", "super dream offers")
        Set<String> tiers = new LinkedHashSet<>();
        List<String> tierByLength = new ArrayList<>(ref.tiers());
        tierByLength.sort((a, b) -> b.length() - a.length());
        String tierRest = p;
        for (String t : tierByLength) {
            Matcher m = Pattern.compile("\\b" + Pattern.quote(t.toLowerCase(Locale.ROOT)) + "\\s+(tier|compan|offer|package|recruiter)").matcher(tierRest);
            if (m.find()) { tiers.add(t); tierRest = tierRest.substring(0, m.start()) + " " + tierRest.substring(m.end()); }
        }
        if (!tiers.isEmpty() && !p.contains("tier wise") && !p.contains("by tier")) out.add(new Filter(Dimension.TIER, new ArrayList<>(tiers), null, null));
        Filter cgpa = cgpa(p);
        if (cgpa != null) out.add(cgpa);
        List<String> branches = BranchNames.findAll(prompt, ref); // several branches named: a comparison of just those ("CSE vs MECH")
        if (branches.size() >= 2) out.add(new Filter(Dimension.BRANCH, branches, null, null));
        Filter ctc = ctc(p);
        if (ctc != null) out.add(ctc);
        Filter twelfth = percent(p, Dimension.TWELFTH_BAND, TWELFTH_WORDS), tenth = percent(p, Dimension.TENTH_BAND, TENTH_WORDS);
        if (twelfth != null) out.add(twelfth);
        if (tenth != null) out.add(tenth);
        String backlog = backlog(p);
        if (backlog != null) out.add(Filter.of(Dimension.BACKLOG, backlog));
        List<String> types = types(p);
        if (!types.isEmpty()) out.add(new Filter(Dimension.TYPE, types, null, null));
        return out;
    }

    // ------------------------------------------------------------------ package, 10th / 12th, backlogs, drive type

    private static final String AMT = "(?<![\\d.])(\\d{1,3}(?:\\.\\d{1,2})?)(?![\\d])"; // a whole number ("026" inside "2026" is none)
    private static final String LPA = "\\s*(?:lpa|lakhs?(?:\\s+per\\s+annum)?|lacs?|l\\.?p\\.?a\\.?)";
    private static final String UP = "(?:above|over|more than|greater than|at least|minimum|min|atleast|>=?)";
    private static final String DOWN = "(?:below|under|less than|lower than|at most|maximum|max|upto|up to|<=?)";
    private static final Pattern CTC_BETWEEN = Pattern.compile("(?:between|from)?\\s*" + AMT + "\\s*(?:-|to|and|se)\\s*" + AMT + LPA);
    private static final Pattern CTC_UP = Pattern.compile(UP + "\\s*" + AMT + LPA + "|" + AMT + LPA + "\\s*(?:\\+|and above|or above|or more|se (?:upar|zyada|jyada))"
            + "|" + AMT + "\\s*\\+" + LPA + "|(?:package|ctc|salary)\\s*(?:of\\s*)?" + UP + "\\s*" + AMT + "(?!\\s*%)");
    private static final Pattern CTC_DOWN = Pattern.compile(DOWN + "\\s*" + AMT + LPA + "|" + AMT + LPA + "\\s*(?:and below|or below|or less|se (?:kam|neeche))"
            + "|(?:package|ctc|salary)\\s*(?:of\\s*)?" + DOWN + "\\s*" + AMT + "(?!\\s*%)");

    /** A package cut-off: "offers above 10 LPA", "10+ lpa", "5 to 10 lpa", "package below 4", "8 lpa se upar" (in LPA). */
    static Filter ctc(String p) {
        Matcher b = CTC_BETWEEN.matcher(p);
        if (b.find()) {
            double lo = Double.parseDouble(b.group(1)), hi = Double.parseDouble(b.group(2));
            return Filter.range(Dimension.CTC_BAND, Math.min(lo, hi), Math.max(lo, hi));
        }
        Double min = first(CTC_UP.matcher(p)), max = first(CTC_DOWN.matcher(p));
        if (min == null && max == null) return null;
        return Filter.range(Dimension.CTC_BAND, min, max);
    }

    private static final String TWELFTH_WORDS = "(?:12th|12 th|twelfth|xii|hsc|class 12|class xii|12th standard|inter(?:mediate)?)";
    private static final String TENTH_WORDS = "(?:10th|10 th|tenth|ssc|class 10|class x|matric(?:ulation)?)";
    private static final String MARKS = "\\s*(?:percentage|percent|marks|score|%)?\\s*(?:of\\s*|is\\s*|in\\s*)?";

    /** A class 10 / 12 cut-off: "12th above 80%", "10th marks below 60", "above 85% in 12th", "12th between 70 and 80". */
    static Filter percent(String p, Dimension dim, String words) {
        Matcher b = Pattern.compile(words + MARKS + "(?:between|from)\\s*" + AMT + "\\s*%?\\s*(?:-|to|and)\\s*" + AMT).matcher(p);
        if (b.find()) {
            double lo = Double.parseDouble(b.group(1)), hi = Double.parseDouble(b.group(2));
            if (hi <= 100) return Filter.range(dim, Math.min(lo, hi), Math.max(lo, hi));
        }
        Double min = first(Pattern.compile(words + MARKS + UP + "\\s*" + AMT + "|" + UP + "\\s*" + AMT + "\\s*%?\\s*(?:marks\\s*)?(?:in|on)\\s*" + words
                + "|" + words + MARKS + AMT + "\\s*%?\\s*(?:\\+|and above|or above|or more|se (?:upar|zyada|jyada))").matcher(p));
        Double max = first(Pattern.compile(words + MARKS + DOWN + "\\s*" + AMT + "|" + DOWN + "\\s*" + AMT + "\\s*%?\\s*(?:marks\\s*)?(?:in|on)\\s*" + words
                + "|" + words + MARKS + AMT + "\\s*%?\\s*(?:and below|or below|or less|se (?:kam|neeche))").matcher(p));
        if (min == null && max == null || min != null && min > 100 || max != null && max > 100) return null;
        return Filter.range(dim, min, max);
    }

    /** "students with backlogs" -> With backlogs, "no backlog" -> No backlogs; "backlog wise" / "with and without backlogs" is a split. */
    static String backlog(String p) {
        if (!p.contains("backlog") || p.matches(".*(backlog wise|backlog-wise|by backlog|with and without backlog|backlogs? vs|vs backlog|with or without backlog).*")) return null;
        if (p.matches(".*\\b(no|without|zero|clear|cleared|nil|free of)( active)? backlogs?.*|.*backlog[- ]free.*|.*all clear.*")) return "No backlogs";
        return "With backlogs";
    }

    /** Drive / offer types named: internship, PPO, pool campus, on campus, full-time (every type but internship). "internship vs full time" is a split. */
    static List<String> types(String p) {
        if (p.matches(".*(offer type|drive type|type of offer|type wise|by type|internships? vs|vs internships?|internship and full|full[- ]time and internship).*")) return List.of();
        Set<String> out = new LinkedHashSet<>();
        if (word("internships?|interns?|stipend").matcher(p).find()) out.add("INTERNSHIP");
        if (word("ppos?|pre[- ]placement offers?").matcher(p).find()) out.add("PPO");
        if (word("pool campus|pool drives?|pool placements?|pooled").matcher(p).find()) out.add("POOL");
        if (word("on campus|on-campus").matcher(p).find()) out.add("ON_CAMPUS");
        if (word("full[- ]time|fte|permanent").matcher(p).find()) out.addAll(List.of("ON_CAMPUS", "OFF_CAMPUS", "POOL", "PPO", "DIRECT"));
        return out.size() >= TYPES.size() ? List.of() : new ArrayList<>(out);
    }

    /** "offers from X", "hired by X", "placements at X", "X ne kitne offers", "X ke offers". */
    private static final Pattern RECRUITER_CONTEXT = Pattern.compile(
            "(?i:\\b(?:offers?|placements?|placed|hired|hiring|selected|selections?|packages?|ctc|drives?|recruited|joined|interviews?|students)\\s+"
            + "(?:from|by|at|in|with|of|for)\\s+(?:the\\s+)?)([A-Za-z][A-Za-z0-9&.\\-]*(?:\\s+[A-Z][A-Za-z0-9&.\\-]*){0,3})"
            + "|\\b([A-Z][A-Za-z0-9&.\\-]+(?:\\s+[A-Z][A-Za-z0-9&.\\-]+){0,2})\\s+(?:ne|ke|ki|se)\\s+(?i:kitne|offers?|placements?|offer|students)"
            // "placement rate of Google", "average CGPA of Infosys", "students applied to Google": a capitalised name after a measure
            + "|(?i:\\b(?:rate|average|avg|cgpa|score|count|number|total|applied|applications?)\\s+(?:of|for|at|in|to|by|from)\\s+(?:the\\s+)?)"
            + "([A-Z][A-Za-z0-9&.\\-]*(?:\\s+[A-Z][A-Za-z0-9&.\\-]*){0,3})"
            // "Amazon vs Neolytix offers" and "only Amazon" (a follow-up): a capitalised name set against another, or after only / just
            + "|\\b([A-Z][A-Za-z0-9&.\\-]+)\\s+(?i:vs\\.?|versus)\\s+[A-Z][A-Za-z0-9&.\\-]+"
            + "|(?i:\\b(?:only|just|sirf)\\s+)([A-Z][A-Za-z0-9&.\\-]+(?:\\s+[A-Z][A-Za-z0-9&.\\-]+){0,2})");
    /** Words that follow "offers from / in / by" without being a recruiter. */
    private static final Set<String> NOT_A_RECRUITER = Set.copyOf(List.of("last", "risk", "eligible", "eligibility", "override", "overrides", "bond", "stipend", "noc", "audit", "import", "storage", "tickets", "ticket", "team", "members", "invites",
            "proctoring", "utilisation", "utilization", "readiness", "completion", "reschedule", "withdrawal", "engagement", "gap", "drive", "drives", "mode", "location", "source", "panel", "industry", "sector", "reason", "this", "next", "previous", "each", "every", "all", "our", "the", "my", "which",
            "any", "other", "different", "month", "months", "branch", "branches", "batch", "batches", "company", "companies", "recruiters", "recruiter",
            "tier", "tiers", "gender", "year", "years", "status", "type", "cgpa", "topic", "topics", "language", "week", "weeks", "day", "days",
            "total", "overall", "campus", "college", "colleges", "students", "student", "girls", "boys", "female", "male", "women", "men", "average",
            "median", "highest", "lowest", "top", "one", "two", "three", "a", "an", "it", "us", "them", "each", "per", "january", "february", "march",
            "april", "may", "june", "july", "august", "september", "october", "november", "december", "jan", "feb", "mar", "apr", "jun", "jul",
            "aug", "sep", "sept", "oct", "nov", "dec", "today", "yesterday", "kitne", "kitni", "sabse", "mein", "me", "se", "ka", "ki", "ke",
            "department", "dept", "stream", "pool", "drive", "drives", "offcampus", "off", "on", "time", "tests", "test", "india", "mumbai", "pune",
            "dream", "super", "normal", "core", "it", "service", "product", "mnc", "mncs", "startups", "startup", "coding", "interview", "hr",
            // the name of a split or a field, said after "by" ("interviews by difficulty", "offers by package")
            "difficulty", "level", "levels", "package", "packages", "ctc", "salary", "role", "roles", "location", "city", "state", "mode", "round",
            "rounds", "score", "scores", "result", "results", "name", "date", "range", "band", "bands", "skill", "skills", "domain", "sector",
            "category", "categories", "position", "designation", "source", "stage", "stages", "decision", "decisions", "outcome", "percentage",
            // the splits of the examination portal ("exam papers by subject", "students by programme", "duties by lab")
            "subject", "subjects", "cycle", "cycles", "lab", "labs", "section", "sections", "division", "divisions", "semester", "semesters", "programme",
            "programmes", "program", "programs", "degree", "degrees", "notice", "notices", "seat", "seats", "duty", "duties", "staff", "paper", "papers",
            "exam", "exams", "course", "courses", "elective", "electives", "teacher", "teachers", "member", "members",
            // "only placed students", "just verified"
            "placed", "unplaced", "selected", "active", "pending", "verified", "rejected", "accepted", "joined", "offered", "completed", "submitted", "open", "closed", "new", "old", "latest"));

    /** A recruiter the question names that is not one of the college's (and not a branch, month, tier, topic or common word), or null. */
    static String unknownCompany(String prompt, CollegeRef ref) {
        Matcher m = RECRUITER_CONTEXT.matcher(prompt);
        while (m.find()) {
            String raw = java.util.stream.Stream.of(m.group(1), m.group(2), m.group(3), m.group(4), m.group(5)).filter(java.util.Objects::nonNull).findFirst().orElse("").strip();
            if (raw.isEmpty()) continue;
            if (m.group(1) != null && Character.isLowerCase(raw.charAt(0))) {
                // written in small letters: only a word that ends the phrase is a name ("offers from google"), not the start of one
                // ("offers from data science students")
                String after = prompt.substring(m.end(1)).strip().toLowerCase(Locale.ROOT);
                String next = after.isEmpty() ? "" : after.split("[\\s?.!,]+")[0];
                if (!next.isEmpty() && !Set.of("this", "last", "in", "for", "of", "so", "till", "until", "since", "during", "ko", "me", "mein",
                        "ne", "ke", "ki", "se", "kitne", "kitni", "year", "month", "batch").contains(next)) continue;
            }
            // trailing words that are not part of a name ("Google company", "Amazon this year")
            List<String> words = new ArrayList<>(List.of(raw.split("\\s+")));
            while (!words.isEmpty() && NOT_A_RECRUITER.contains(words.get(words.size() - 1).toLowerCase(Locale.ROOT).replaceAll("[.\\-]", ""))) words.remove(words.size() - 1);
            if (words.isEmpty()) continue;
            String name = String.join(" ", words).replaceAll("[.\\-]+$", "");
            String lower = name.toLowerCase(Locale.ROOT);
            if (NOT_A_RECRUITER.contains(lower) || lower.length() < 2 || lower.matches(".*\\d.*")) continue;
            if (company(name, ref.companies()) != null || exact(name, ref.tiers()) != null || topic(name, ref.topics()) != null) continue;
            if (BranchNames.find(name, ref) != null || BranchNames.missing(name, ref) != null || GENDER_WORDS.containsKey(lower)) continue;
            if (ref.branchNames().values().stream().anyMatch(n -> n.equalsIgnoreCase(name))) continue;
            return name;
        }
        return null;
    }

    private static final Pattern NUM = Pattern.compile("(\\d{1,2}(?:\\.\\d{1,2})?)");
    private static final Pattern ABOVE = Pattern.compile("c?gpa\\s*(?:of\\s*)?(?:above|over|more than|greater than|at least|minimum|min|>=?|se (?:upar|zyada|jyada))\\s*"
            + NUM.pattern() + "|" + NUM.pattern() + "\\s*(?:\\+|and above|or above|or more|se (?:upar|zyada|jyada))\\s*(?:c?gpa|pointer)?"
            + "|(?:above|over|more than)\\s*" + NUM.pattern() + "\\s*(?:c?gpa|pointer)");
    private static final Pattern BELOW = Pattern.compile("c?gpa\\s*(?:of\\s*)?(?:below|under|less than|lower than|at most|maximum|max|<=?|se (?:kam|neeche))\\s*"
            + NUM.pattern() + "|(?:below|under|less than)\\s*" + NUM.pattern() + "\\s*(?:c?gpa|pointer)");
    private static final Pattern BETWEEN = Pattern.compile("c?gpa\\s*(?:between|from)?\\s*" + NUM.pattern() + "\\s*(?:-|to|and)\\s*" + NUM.pattern());

    /** A CGPA cut-off in words: "CGPA above 7.5", "8+ CGPA", "cgpa below 6", "cgpa between 7 and 8" (on a 10-point scale). */
    static Filter cgpa(String p) {
        Matcher b = BETWEEN.matcher(p);
        if (b.find()) {
            double lo = Double.parseDouble(b.group(1)), hi = Double.parseDouble(b.group(2));
            if (lo <= 10 && hi <= 10) return Filter.cgpa(Math.min(lo, hi), Math.max(lo, hi));
        }
        Double min = first(ABOVE.matcher(p)), max = first(BELOW.matcher(p));
        if (min == null && max == null) return null;
        if (min != null && min > 10 || max != null && max > 10) return null; // not a 10-point CGPA
        return Filter.cgpa(min, max);
    }

    private static Double first(Matcher m) {
        if (!m.find()) return null;
        for (int i = 1; i <= m.groupCount(); i++) if (m.group(i) != null) return Double.parseDouble(m.group(i));
        return null;
    }

    // ------------------------------------------------------------------ helpers

    /**
     * The ways a question can name a recruiter: its full name, its distinctive name ("Persistent" for "Persistent Systems"), its
     * initials ("tcs", "l&t"). A short name that would also fit another recruiter ("Tata" with Tata Motors on the list) is not used.
     */
    static List<String> companyAliases(String c, List<String> all) {
        List<String> out = new ArrayList<>();
        out.add(c.toLowerCase(Locale.ROOT));
        String core = core(c);
        boolean coreUnique = all.stream().filter(o -> !o.equals(c)).noneMatch(o -> core.equals(core(o)) || word(core).matcher(" " + core(o) + " ").find());
        if (core.length() >= 3 && !out.contains(core) && coreUnique) out.add(core);
        String ini = initials(c);
        boolean iniUnique = all.stream().filter(o -> !o.equals(c)).noneMatch(o -> ini.equals(initials(o)) || ini.equals(core(o)));
        if (ini.length() >= 3 && !out.contains(ini) && iniUnique) out.add(ini);
        if (c.contains("&")) { // "Larsen & Toubro" -> "l&t"
            StringBuilder amp = new StringBuilder();
            for (String part : c.toLowerCase(Locale.ROOT).split("&")) {
                String t = part.strip();
                if (!t.isEmpty()) amp.append(amp.length() == 0 ? "" : "&").append(t.charAt(0));
            }
            if (amp.length() >= 3 && !out.contains(amp.toString())) out.add(amp.toString());
        }
        return out;
    }

    private static String core(String name) {
        List<String> words = new ArrayList<>();
        for (String w : name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9& ]", " ").split("\\s+")) {
            if (!w.isBlank() && !COMPANY_NOISE.contains(w)) words.add(w);
        }
        return String.join(" ", words);
    }

    private static String initials(String name) {
        StringBuilder b = new StringBuilder();
        for (String w : name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9 ]", " ").split("\\s+")) {
            if (!w.isBlank() && !Set.of("ltd", "limited", "pvt", "private", "inc", "llp", "the", "and", "of").contains(w)) b.append(w.charAt(0));
        }
        return b.length() >= 2 ? b.toString() : "";
    }

    /** "Trees and BST" -> trees, bst; "Recursion & Backtracking" -> recursion, backtracking; also the whole title. */
    private static List<String> parts(String title) {
        List<String> out = new ArrayList<>();
        String t = title.toLowerCase(Locale.ROOT).strip();
        out.add(t);
        for (String p : t.split("\\s+(?:and|&)\\s+|\\s*[,/]\\s*")) if (!p.isBlank() && !out.contains(p.strip())) out.add(p.strip());
        return out;
    }

    private static String singular(String w) {
        return w.length() > 3 && w.endsWith("s") && !w.endsWith("ss") ? w.substring(0, w.length() - 1) : w;
    }

    private static Pattern word(String w) {
        return Pattern.compile("(?<![a-z0-9])(?:" + (w.matches("[a-z0-9 ]+\\??s?\\??") || w.contains("|") ? w : Pattern.quote(w)) + ")(?![a-z0-9])");
    }
}
