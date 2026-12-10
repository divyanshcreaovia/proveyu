package com.proveyu.student.resume.application;

import java.util.*;
import java.util.regex.Pattern;

/** Pulls the skills and requirements out of a job description and finds them again in a resume. No AI, so the result is repeatable. */
final class AtsKeywords {

    private AtsKeywords() {}

    record Term(String term, int weight) {}

    /** Skills and phrases worth matching exactly. A term that appears here and in the job description counts double. */
    private static final Set<String> TECH = new LinkedHashSet<>(List.of(
            "java", "python", "javascript", "typescript", "c", "cpp", "csharp", "go", "golang", "rust", "kotlin", "swift", "php", "ruby", "scala", "sql", "nosql",
            "html", "css", "sass", "react", "angular", "vue", "svelte", "nextjs", "node", "express", "spring", "spring boot", "hibernate", "jpa", "django", "flask",
            "fastapi", "dotnet", "laravel", "redux", "rxjs", "jquery", "bootstrap", "tailwind", "webpack", "vite", "graphql", "rest", "rest api", "restful", "grpc",
            "microservices", "kafka", "rabbitmq", "redis", "mysql", "postgresql", "mongodb", "oracle", "sqlite", "dynamodb", "elasticsearch", "cassandra", "firebase",
            "aws", "azure", "gcp", "docker", "kubernetes", "terraform", "ansible", "jenkins", "ci cd", "cicd", "github actions", "gitlab", "git", "github", "linux",
            "bash", "shell", "nginx", "devops", "agile", "scrum", "jira", "maven", "gradle", "junit", "mockito", "selenium", "cypress", "jest", "postman", "swagger",
            "machine learning", "deep learning", "data science", "data analysis", "data structures", "algorithms", "oop", "object oriented", "design patterns",
            "system design", "nlp", "computer vision", "tensorflow", "pytorch", "keras", "scikit learn", "pandas", "numpy", "matplotlib", "tableau", "power bi",
            "excel", "spark", "hadoop", "airflow", "etl", "data warehouse", "big data", "llm", "generative ai", "prompt engineering", "android", "ios", "flutter",
            "react native", "unity", "iot", "embedded", "arduino", "raspberry pi", "blockchain", "solidity", "cyber security", "networking", "penetration testing",
            "oauth", "jwt", "websocket", "multithreading", "concurrency", "unit testing", "tdd", "api", "uml", "figma", "seo", "salesforce", "sap", "autocad"));

    private static final Map<String, String> SYNONYMS = Map.ofEntries(
            Map.entry("js", "javascript"), Map.entry("ts", "typescript"), Map.entry("reactjs", "react"), Map.entry("vuejs", "vue"),
            Map.entry("angularjs", "angular"), Map.entry("nodejs", "node"), Map.entry("expressjs", "express"), Map.entry("k8s", "kubernetes"),
            Map.entry("postgres", "postgresql"), Map.entry("mongo", "mongodb"), Map.entry("golang", "go"), Map.entry("restful", "rest"),
            Map.entry("ml", "machine learning"), Map.entry("dl", "deep learning"), Map.entry("ds", "data structures"), Map.entry("dsa", "data structures"),
            Map.entry("oops", "oop"), Map.entry("gen ai", "generative ai"), Map.entry("genai", "generative ai"), Map.entry("springboot", "spring boot"),
            Map.entry("ci", "ci cd"), Map.entry("cicd", "ci cd"), Map.entry("amazon web services", "aws"), Map.entry("google cloud", "gcp"),
            Map.entry("scikit", "scikit learn"), Map.entry("sklearn", "scikit learn"), Map.entry("powerbi", "power bi"), Map.entry("restapi", "rest api"),
            Map.entry("restapis", "rest api"), Map.entry("apis", "api"), Map.entry("algorithm", "algorithms"), Map.entry("microservice", "microservices"));

    private static final Set<String> STOP = new HashSet<>(Arrays.asList((
            "a an the and or of to in on for with at by from as is are be been was were this that these those it its we you your our their they them he she "
                    + "will can should must may have has had do does did not no yes more most other such than then so if but about into over under per via etc "
                    + "experience experienced ability able strong good excellent knowledge understanding skills skill work working works team teams role roles "
                    + "job position candidate candidates required requirement requirements preferred plus years year months month minimum least looking "
                    + "responsible responsibilities responsibility including include includes ensure develop developing development design designing build "
                    + "building using use used new help join company opportunity opportunities environment business communication collaborate collaboration "
                    + "across within also well high quality client clients customers customer product products solutions solution support based related "
                    + "relevant degree bachelor bachelors master masters computer science engineering technology technical fresher freshers graduate "
                    + "graduates intern internship apply applicants ideal passion passionate eager willing hands basic basics concepts tools tool "
                    + "like etc eg ie data").split(" ")));

    private static final Pattern NON_WORD = Pattern.compile("[^a-z0-9+# ]+");

    /** Lowercase, with C++, C#, .NET and Node.js turned into plain words, and every other symbol turned into a space. */
    static String normalize(String s) {
        String t = " " + s.toLowerCase(Locale.ROOT) + " ";
        t = t.replace("c++", " cpp ").replace("c#", " csharp ").replace(".net", " dotnet ").replace("node.js", " node ").replace("next.js", " nextjs ")
                .replace("react.js", " react ").replace("vue.js", " vue ").replace("express.js", " express ").replace("ci/cd", " ci cd ")
                .replace("ml/ai", " ml ai ").replace("a.i", " ai ");
        t = NON_WORD.matcher(t.replace('/', ' ').replace('-', ' ').replace('.', ' ')).replaceAll(" ");
        String[] tokens = t.trim().split("\\s+");
        StringBuilder out = new StringBuilder(" ");
        for (String tok : tokens) {
            String canon = SYNONYMS.getOrDefault(tok, tok);
            out.append(canon).append(' ');
        }
        String joined = out.toString();
        // two-word synonyms ("amazon web services", "gen ai") after the single-word pass
        for (var e : SYNONYMS.entrySet()) if (e.getKey().indexOf(' ') > 0) joined = joined.replace(" " + e.getKey() + " ", " " + e.getValue() + " ");
        return joined;
    }

    /** The terms to look for: skills from the vocabulary found in the description, plus words it repeats. At most 30. */
    static List<Term> extract(String jobDescription) {
        String jd = normalize(jobDescription);
        Map<String, Integer> found = new LinkedHashMap<>();
        for (String t : TECH) if (jd.contains(" " + t + " ")) found.put(t, 2);

        Map<String, Integer> freq = new HashMap<>();
        for (String tok : jd.trim().split(" ")) {
            if (tok.length() < 4 || STOP.contains(tok) || TECH.contains(tok) || tok.chars().allMatch(Character::isDigit)) continue;
            freq.merge(tok, 1, Integer::sum);
        }
        freq.entrySet().stream().filter(e -> e.getValue() >= 2).sorted((a, b) -> b.getValue() - a.getValue()).limit(8)
                .forEach(e -> found.putIfAbsent(e.getKey(), 1));
        // "spring" next to "spring boot" or "rest" next to "rest api" is one skill, not two
        List<String> phrases = found.keySet().stream().filter(t -> t.indexOf(' ') > 0).toList();
        found.keySet().removeIf(t -> t.indexOf(' ') < 0 && phrases.stream().anyMatch(ph -> (" " + ph + " ").contains(" " + t + " ")));
        List<Term> terms = new ArrayList<>();
        found.forEach((k, v) -> terms.add(new Term(k, v)));
        terms.sort((a, b) -> b.weight() - a.weight());
        return terms.size() > 30 ? terms.subList(0, 30) : terms;
    }

    /** Is the term in the (normalised) resume? A trailing s is ignored, so "api" finds "apis" and "tests" finds "test". */
    static boolean contains(String normalizedResume, String term) {
        if (normalizedResume.contains(" " + term + " ")) return true;
        if (term.endsWith("s") && term.length() > 4 && normalizedResume.contains(" " + term.substring(0, term.length() - 1) + " ")) return true;
        return normalizedResume.contains(" " + term + "s ");
    }
}
