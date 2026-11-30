package com.proveyu.cxo.application;

import com.proveyu.cxo.application.SpecSanitizer.CollegeRef;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Finds the branch a question (or a model's answer) means among the college's own branches, read from its records (code and name):
 * by the code ("COMP"), by the name or a word only that branch's name has ("Computer Engineering", "data science" for "Computer
 * Science (Data Science)"), or by the name people commonly use ("CSE", "mechanical", "E&TC"). Codes that are also ordinary words
 * ("IT", "ME", "BE") count only when written in capitals or followed by "branch" / "department", so "how is it going" is not IT.
 * It also tells when a question names a branch the college does not have, so the answer never silently becomes the whole college.
 */
final class BranchNames {

    private BranchNames() {}

    /** Families of codes that name the same kind of branch, with the words people use for it (a help on top of the college's own names). */
    private static final List<Family> FAMILIES = List.of(
            new Family("Computer", List.of("COMP", "CSE", "CS", "CO", "CMPN", "COMPS"), List.of("computer science", "computer engineering", "computers?", "comp", "cse", "comps")),
            new Family("Information Technology", List.of("IT", "INFT"), List.of("information technology")),
            new Family("Electronics and Telecommunication", List.of("EXTC", "ENTC", "E&TC", "ETC", "ECE", "EC", "ETRX"), List.of("electronics and telecommunications?",
                    "electronics & telecommunications?", "electronics and communications?", "e ?& ?tc", "extc", "entc", "telecommunications?", "telecom",
                    "electronics", "ece")),
            new Family("Mechanical", List.of("MECH", "ME", "MECHANICAL"), List.of("mechanical", "mech")),
            new Family("Civil", List.of("CIVIL", "CE", "CVL"), List.of("civil")),
            new Family("Electrical", List.of("EE", "EEE", "ELEC", "ELECTRICAL"), List.of("electrical", "eee")),
            new Family("AI and Data Science", List.of("AIDS", "AI&DS", "ADS", "AID"), List.of("artificial intelligence (and|&) data science", "ai ?(and|&|-)? ?ds", "aids", "data science")),
            new Family("AI and Machine Learning", List.of("AIML", "AI&ML", "CSE-AIML"), List.of("artificial intelligence (and|&) machine learning", "ai ?(and|&|-)? ?ml",
                    "aiml", "machine learning")),
            new Family("Chemical", List.of("CHEM", "CHE", "CHEMICAL"), List.of("chemical")),
            new Family("Instrumentation", List.of("INST", "INSTRU"), List.of("instrumentation")));

    private record Family(String name, List<String> codes, List<String> words) {}

    /** Short words that must never be read as a branch code unless written in capitals ("it", "me", "be", "an", "or"...). */
    private static final Set<String> COMMON = Set.of("it", "me", "ce", "cs", "co", "ee", "ec", "ai", "etc", "aid", "be", "an", "or", "in", "on", "at",
            "as", "is", "to", "of", "by", "do", "go", "no", "so", "up", "us", "we", "all", "and", "any", "are", "art", "arts", "bio", "can", "for",
            "had", "has", "her", "him", "his", "how", "law", "man", "may", "new", "not", "now", "off", "old", "one", "our", "out", "own", "per",
            "she", "the", "top", "two", "use", "was", "way", "who", "why", "yes", "you", "hai", "kya", "aur", "kis", "har", "sab", "ki", "ke",
            "ka", "ko", "se", "ne", "hi", "pe", "par", "mba", "phd", "ms");

    /** Words in branch names that do not tell one branch from another. */
    private static final Set<String> NAME_NOISE = Set.of("engineering", "and", "of", "the", "in", "science", "sciences", "technology", "department",
            "dept", "b", "tech", "be", "me", "m", "with", "&", "studies", "program", "programme", "bachelor", "master", "degree", "honours", "hons");

    // ------------------------------------------------------------------ finding a branch

    /** The college's branch code the text names, or null. When it names several, the first one in the text wins. */
    static String find(String text, CollegeRef ref) {
        return find(text, ref.branches(), ref.branchNames());
    }

    static String find(String text, List<String> branches) {
        return find(text, branches, Map.of());
    }

    static String find(String text, List<String> branches, Map<String, String> names) {
        if (text == null || branches == null || branches.isEmpty()) return null;
        String best = null;
        int bestAt = Integer.MAX_VALUE;
        for (String code : branches) {
            for (Pattern p : patterns(code, branches, names)) {
                Matcher m = p.matcher(text);
                if (m.find() && m.start() < bestAt) {
                    bestAt = m.start();
                    best = code;
                }
            }
        }
        return best;
    }

    /** Every branch of the college the text names, in the order they are written ("CSE vs MECH" -> [CSE, MECH]). */
    static List<String> findAll(String text, CollegeRef ref) {
        if (text == null || ref.branches() == null || ref.branches().isEmpty()) return List.of();
        Map<String, Integer> at = new HashMap<>();
        for (String code : ref.branches()) {
            for (Pattern p : patterns(code, ref.branches(), ref.branchNames())) {
                Matcher m = p.matcher(text);
                if (m.find()) at.merge(code, m.start(), Math::min);
            }
        }
        return at.entrySet().stream().sorted(Map.Entry.comparingByValue()).map(Map.Entry::getKey).toList();
    }

    /** The branch the text names when it names exactly one; null for none or several (several are a comparison, see {@link #findAll}). */
    static String one(String text, CollegeRef ref) {
        List<String> all = findAll(text, ref);
        return all.size() == 1 ? all.get(0) : null;
    }

    /** A code written by someone else (the model, a saved dashboard) as the college's own code: "CSE" -> "COMP"; null when it is none. */
    static String resolve(String code, CollegeRef ref) {
        return resolve(code, ref.branches(), ref.branchNames());
    }

    static String resolve(String code, List<String> branches) {
        return resolve(code, branches, Map.of());
    }

    static String resolve(String code, List<String> branches, Map<String, String> names) {
        if (code == null || code.isBlank() || branches == null) return null;
        String c = code.strip();
        for (String b : branches) if (b.equalsIgnoreCase(c)) return b;
        for (Map.Entry<String, String> e : names.entrySet()) if (e.getValue() != null && e.getValue().equalsIgnoreCase(c) && branches.contains(e.getKey())) return e.getKey();
        String upper = c.toUpperCase(Locale.ROOT);
        for (Family f : FAMILIES) {
            if (f.codes().contains(upper) || f.words().stream().anyMatch(w -> Pattern.compile("^(" + w + ")$", Pattern.CASE_INSENSITIVE).matcher(c).find())) {
                String b = member(f, branches, names);
                if (b != null) return b;
            }
        }
        // the whole text must name one branch ("Data Science" for "Computer Science (Data Science)"); a part of it ("cse" in "cse-ds") is no answer
        for (String b : branches) {
            for (String w : distinctive(b, names)) if (w.equalsIgnoreCase(c)) return b;
        }
        return null;
    }

    /**
     * The kind of branch a question names that the college does not have ("civil" at a college without a civil branch), or null.
     * Only the common branch names are known this way; a name that is no branch at all is not guessed at.
     */
    static String missing(String text, CollegeRef ref) {
        if (text == null || find(text, ref) != null) return null;
        for (Family f : FAMILIES) {
            if (member(f, ref.branches(), ref.branchNames()) != null) continue;
            for (String w : f.words()) {
                if (w.length() < 4 && !w.contains(" ")) continue; // short forms ("comp", "ece") are too easy to misread
                if (Pattern.compile("\\b(" + w + ")\\b", Pattern.CASE_INSENSITIVE).matcher(text).find()) return f.name();
            }
            for (String code : f.codes()) {
                if (code.length() >= 3 && !COMMON.contains(code.toLowerCase(Locale.ROOT))
                        && Pattern.compile("(?<![A-Za-z&])" + Pattern.quote(code) + "(?![A-Za-z&])").matcher(text).find()) return f.name();
            }
        }
        return null;
    }

    /** The college's branch of this family, by code or by name. */
    private static String member(Family f, List<String> branches, Map<String, String> names) {
        for (String b : branches) { // by code, unless the college's own name says it is another kind ("CE" = Computer Engineering somewhere)
            String name = names.getOrDefault(b, "");
            if (f.codes().contains(b.toUpperCase(Locale.ROOT)) && (name.isBlank() || named(f, name) || FAMILIES.stream().noneMatch(o -> o != f && named(o, name)))) return b;
        }
        for (String b : branches) {
            String name = names.getOrDefault(b, "");
            if (!name.isBlank() && named(f, name)) return b;
        }
        return null;
    }

    /** Whether a branch name says this kind ("Mechanical Engineering" is Mechanical). */
    private static boolean named(Family f, String name) {
        return f.words().stream().anyMatch(w -> w.length() >= 4 && Pattern.compile("\\b(" + w + ")\\b", Pattern.CASE_INSENSITIVE).matcher(name).find());
    }

    // ------------------------------------------------------------------ patterns for one branch

    private static List<Pattern> patterns(String code, List<String> branches, Map<String, String> names) {
        List<Pattern> out = new ArrayList<>();
        String upper = code.toUpperCase(Locale.ROOT);
        String quoted = Pattern.quote(code);
        if (wordLike(code)) {
            out.add(Pattern.compile("(?<![A-Za-z])" + Pattern.quote(upper) + "(?![A-Za-z])")); // as written: capitals
            out.add(Pattern.compile("\\b" + quoted + "\\s+(branch|department|dept|stream|students?)\\b", Pattern.CASE_INSENSITIVE));
        } else {
            out.add(Pattern.compile("(?<![A-Za-z&])" + quoted + "(?![A-Za-z&])", Pattern.CASE_INSENSITIVE));
        }
        // the college's own name for it, whole or by a word no other branch's name has
        String name = names.getOrDefault(code, "");
        if (!name.isBlank()) {
            out.add(Pattern.compile("\\b" + Pattern.quote(name.strip()) + "\\b", Pattern.CASE_INSENSITIVE));
            for (String w : distinctive(code, names)) out.add(Pattern.compile("\\b" + Pattern.quote(w) + "\\b", Pattern.CASE_INSENSITIVE));
        }
        // the common names of its kind, when no other branch of the college is of the same kind
        for (Family f : FAMILIES) {
            if (!code.equals(member(f, branches, names))) continue;
            f.words().stream().sorted(Comparator.comparingInt(String::length).reversed())
                    .forEach(w -> out.add(Pattern.compile("\\b(" + w + ")\\b", Pattern.CASE_INSENSITIVE)));
            for (String other : f.codes()) { // another college's code for the same branch ("CSE" for COMP)
                if (other.equalsIgnoreCase(code) || wordLike(other)) continue;
                out.add(Pattern.compile("(?<![A-Za-z&])" + Pattern.quote(other) + "(?![A-Za-z&])", Pattern.CASE_INSENSITIVE));
            }
        }
        return out;
    }

    /** A code that is also an ordinary word, or very short: matched only in capitals or as "<code> branch". */
    private static boolean wordLike(String code) {
        String c = code.toLowerCase(Locale.ROOT);
        return c.length() <= 2 || COMMON.contains(c);
    }

    /**
     * Words (5 letters or more, or two-word phrases) in this branch's name that no other branch's name has: "mechanical" in
     * "Mechanical Engineering", "data science" in "Computer Science (Data Science)" next to "Computer Science and Engineering".
     */
    private static List<String> distinctive(String code, Map<String, String> names) {
        List<String> mine = words(names.getOrDefault(code, ""));
        Map<String, Integer> elsewhere = new HashMap<>();
        for (Map.Entry<String, String> e : names.entrySet()) {
            if (e.getKey().equals(code)) continue;
            for (String w : words(e.getValue())) elsewhere.merge(w, 1, Integer::sum);
        }
        List<String> out = new ArrayList<>();
        for (int i = 0; i < mine.size(); i++) {
            String w = mine.get(i);
            if (w.length() >= 5 && !elsewhere.containsKey(w)) out.add(w);
            if (i + 1 < mine.size()) {
                String pair = w + " " + mine.get(i + 1);
                boolean other = names.entrySet().stream().anyMatch(e -> !e.getKey().equals(code) && e.getValue() != null
                        && e.getValue().toLowerCase(Locale.ROOT).contains(pair));
                if (!other && !out.contains(pair) && !elsewhere.containsKey(w) && !elsewhere.containsKey(mine.get(i + 1))) out.add(pair);
            }
        }
        return out;
    }

    private static List<String> words(String name) {
        List<String> out = new ArrayList<>();
        if (name == null) return out;
        for (String w : name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9& ]", " ").split("\\s+")) {
            if (!w.isBlank() && !NAME_NOISE.contains(w)) out.add(w);
        }
        return out;
    }
}
