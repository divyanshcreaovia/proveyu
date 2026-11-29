package com.proveyu.student.codeground;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.proveyu.student.prep.domain.PrepModel.IoCase;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.*;

/**
 * The Code ground topics, learning guides and problems students see. They live in the database: code_ground_topics,
 * code_ground_problems (published_spec) and code_ground_tests, loaded from the problem bank (scripts/codeground-bank, exported as
 * SQL) or written by a platform admin. Built-in topics from {@code classpath:codeground/*.json} are still read when present (the
 * tests ship a few); the application itself ships none. The merged view is cached briefly; an admin change on this server shows
 * at once, on another server within the cache time.
 */
@Slf4j
@Component
public class CodeGroundContent {

    /** A picture on a guide slide: one self-contained SVG (checked by the validator), shown as an image. */
    public record Visual(String svg, String caption) {}

    /**
     * level: Beginner, Intermediate or Advanced. tag: Why it matters, Core idea, Pattern, Template, ... code: one snippet per language
     * key, or null. pattern: the pattern this slide teaches. problems: practice problem keys for it, in order.
     */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Slide(String tag, String title, List<String> points, Map<String, String> code, String level, Visual visual, String pattern,
                        List<String> problems) {}

    /** One parameter of solve(). type: int, str, ints, words, rows, tree (admin problems) or int, int[], int[][], string, string[], ListNode, TreeNode (bank). */
    public record Arg(String name, String type) {}

    /**
     * harness 2: a problem-bank problem (the starter runs all test cases in one process, see CodeGroundJudge); its hidden tests are in
     * code_ground_tests and hiddenTests is empty here. timeLimitMs: the C++ time limit of one run (other languages get more).
     */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Problem(String key, String title, String difficulty, String statement, List<String> inputFormat, String hint,
                          String note, List<Arg> args, String returnType, Map<String, String> starters, List<IoCase> tests,
                          List<IoCase> hiddenTests, int harness, int timeLimitMs, String pattern, int hiddenCount) {

        public boolean bank() {
            return harness == 2;
        }

        /** The number of hidden tests, also for a bank problem whose hidden tests are not loaded. */
        public int hiddenTotal() {
            return bank() ? hiddenCount : hiddenTests == null ? 0 : hiddenTests.size();
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Topic(String key, String title, String summary, List<Slide> guide, List<Problem> problems, List<String> prerequisites) {}

    /** A problem with the topic it belongs to. */
    public record Located(Topic topic, Problem problem) {}

    private record Snapshot(List<Topic> topics, Map<String, Topic> byTopic, Map<String, Located> byProblem, Map<String, String> difficulties,
                            long loadedAt) {}

    private static final long CACHE_NANOS = 15_000_000_000L;
    private static final List<String> LEVELS = List.of("EASY", "MEDIUM", "HARD");

    private final ObjectMapper json;
    private final CodeGroundAuthored authored;
    private final List<Topic> builtIn;
    private final Set<String> builtInProblems = new HashSet<>();
    /** Difficulties of problems that were once shipped with the application, so the points students earned on them stay. */
    private final Map<String, String> legacy;
    private volatile Snapshot snapshot;

    public CodeGroundContent(ObjectMapper json, CodeGroundAuthored authored) {
        this.json = json;
        this.authored = authored;
        try {
            PathMatchingResourcePatternResolver resolver = new PathMatchingResourcePatternResolver();
            Resource[] files = resolver.getResources("classpath*:codeground/*.json");
            Arrays.sort(files, Comparator.comparing(r -> String.valueOf(r.getFilename())));
            List<Topic> all = new ArrayList<>();
            for (Resource f : files) {
                try (InputStream in = f.getInputStream()) {
                    all.add(json.readValue(in, Topic.class));
                }
            }
            this.builtIn = List.copyOf(all);
            Resource old = resolver.getResource("classpath:codeground-legacy-difficulty.json");
            if (old.exists()) {
                try (InputStream in = old.getInputStream()) {
                    this.legacy = Map.copyOf(json.readValue(in, new TypeReference<Map<String, String>>() {}));
                }
            } else {
                this.legacy = Map.of();
            }
        } catch (IOException e) {
            throw new UncheckedIOException("Could not read the Code ground content", e);
        }
        Set<String> topicKeys = new HashSet<>();
        for (Topic t : builtIn) {
            if (!topicKeys.add(t.key())) throw new IllegalStateException("Duplicate Code ground topic " + t.key());
            for (Problem p : t.problems()) {
                if (!builtInProblems.add(p.key())) throw new IllegalStateException("Duplicate Code ground problem " + p.key());
            }
        }
    }

    /** Topics in roadmap order, each with its problems in roadmap order (or easy to hard). */
    public List<Topic> topics() {
        return current().topics();
    }

    public Optional<Topic> topic(String key) {
        return Optional.ofNullable(current().byTopic().get(key));
    }

    public Optional<Located> problem(String key) {
        return Optional.ofNullable(current().byProblem().get(key));
    }

    /** The difficulty of any problem ever offered, also one taken out of use since, so points already earned stay. */
    public Optional<String> difficultyOf(String key) {
        return Optional.ofNullable(current().difficulties().get(key));
    }

    /** The shipped topics, untouched by the admin. */
    public List<Topic> builtInTopics() {
        return builtIn;
    }

    public boolean isBuiltInProblem(String key) {
        return builtInProblems.contains(key);
    }

    public boolean isBuiltInTopic(String key) {
        return builtIn.stream().anyMatch(t -> t.key().equals(key));
    }

    /** Call after an admin change. */
    public void refresh() {
        snapshot = null;
    }

    private Snapshot current() {
        Snapshot s = snapshot;
        if (s == null || System.nanoTime() - s.loadedAt() > CACHE_NANOS) {
            s = load();
            snapshot = s;
        }
        return s;
    }

    private record Placed(Problem problem, int position) {}

    private Snapshot load() {
        Set<String> hidden = authored.hidden();
        Map<String, List<Placed>> added = new HashMap<>();
        Map<String, String> difficulties = new HashMap<>(legacy);
        builtIn.forEach(t -> t.problems().forEach(p -> difficulties.put(p.key(), p.difficulty())));
        for (CodeGroundAuthored.ProblemRow row : authored.problems()) {
            // an unpublished problem still counts for the points of students who solved it while it was published
            Spec spec = read(row.publishedSpec() != null ? row.publishedSpec() : row.spec(), Spec.class);
            if (spec == null || builtInProblems.contains(row.key())) continue;
            difficulties.put(row.key(), spec.difficulty());
            if (row.publishedSpec() != null && !hidden.contains(row.key())) {
                added.computeIfAbsent(spec.topicKey(), k -> new ArrayList<>()).add(new Placed(spec.toProblem(), spec.order()));
            }
        }

        List<Topic> all = new ArrayList<>(builtIn);
        for (CodeGroundAuthored.TopicRow row : authored.topics()) {
            if (isBuiltInTopic(row.key())) continue;
            List<Slide> guide = read(row.guide(), new TypeReference<List<Slide>>() {});
            all.add(new Topic(row.key(), row.title(), row.summary(), guide == null ? List.of() : guide, List.of(), row.prerequisites()));
        }

        List<Topic> topics = new ArrayList<>();
        Map<String, Topic> byTopic = new HashMap<>();
        Map<String, Located> byProblem = new HashMap<>();
        for (Topic t : all) {
            List<Placed> placed = new ArrayList<>(t.problems().stream().filter(p -> !hidden.contains(p.key())).map(p -> new Placed(p, 0)).toList());
            placed.addAll(added.getOrDefault(t.key(), List.of()));
            // roadmap order where the bank gives one; otherwise (and after it) easy to hard, keeping the authored order within a level
            placed.sort(Comparator.comparingInt(p -> p.position() > 0 ? p.position() : 100_000 + LEVELS.indexOf(p.problem().difficulty())));
            List<Problem> problems = placed.stream().map(Placed::problem).toList();
            if (problems.isEmpty() && !builtIn.contains(t)) continue;                     // a new topic appears with its first problem
            Topic merged = new Topic(t.key(), t.title(), t.summary(), t.guide(), problems, t.prerequisites() == null ? List.of() : t.prerequisites());
            topics.add(merged);
            byTopic.put(merged.key(), merged);
            problems.forEach(p -> byProblem.put(p.key(), new Located(merged, p)));
        }
        return new Snapshot(List.copyOf(topics), byTopic, byProblem, difficulties, System.nanoTime());
    }

    private <T> T read(String text, Class<T> type) {
        try {
            return json.readValue(text, type);
        } catch (JsonProcessingException e) {
            log.error("[CODE_GROUND] stored content could not be read: {}", e.getOriginalMessage());
            return null; // one bad row must not take Code ground down
        }
    }

    private <T> T read(String text, TypeReference<T> type) {
        try {
            return json.readValue(text, type);
        } catch (JsonProcessingException e) {
            log.error("[CODE_GROUND] stored content could not be read: {}", e.getOriginalMessage());
            return null;
        }
    }

    /**
     * A problem as stored in code_ground_problems: written by an admin (harness null: starters made from args), or exported from the
     * problem bank (harness 2: starters, input format, time limit and the order on the roadmap are given; solution is the full
     * reference program; the hidden tests are in code_ground_tests).
     */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Spec(String key, String topicKey, String title, String difficulty, String statement, List<Arg> args, String returnType,
                       String hint, String note, List<IoCase> tests, List<IoCase> hiddenTests, Solution solution,
                       Integer harness, Map<String, String> starters, List<String> inputFormat, Integer timeLimitMs, String pattern,
                       Integer hiddenCount, Integer position) {

        /** An admin-written problem. */
        public Spec(String key, String topicKey, String title, String difficulty, String statement, List<Arg> args, String returnType,
                    String hint, String note, List<IoCase> tests, List<IoCase> hiddenTests, Solution solution) {
            this(key, topicKey, title, difficulty, statement, args, returnType, hint, note, tests, hiddenTests, solution,
                    null, null, null, null, null, null, null);
        }

        public boolean bank() {
            return harness != null && harness == 2;
        }

        int order() {
            return position == null ? 0 : position;
        }

        Problem toProblem() {
            String n = note == null || note.isBlank() ? null : note;
            if (bank()) {
                return new Problem(key, title, difficulty, statement, inputFormat == null ? List.of() : inputFormat, hint, n, args, returnType,
                        starters, tests, List.of(), 2, timeLimitMs == null ? 1000 : timeLimitMs, pattern, hiddenCount == null ? 0 : hiddenCount);
            }
            return new Problem(key, title, difficulty, statement, CodeGroundStarters.inputFormat(args), hint, n, args, returnType,
                    CodeGroundStarters.starters(args, returnType), tests, hiddenTests, 0, 0, null, hiddenTests == null ? 0 : hiddenTests.size());
        }
    }

    /** The reference solution: solve() in one language (admin problems) or the whole program in C++ (bank problems). */
    public record Solution(String language, String code) {}
}
