package com.proveyu.student.codeground;

import com.proveyu.student.prep.application.CodeExecutionService;
import com.proveyu.student.prep.domain.PrepModel.IoCase;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Judges problems from the problem bank (harness 2), the way LeetCode does: the program is compiled once per run and its starter
 * calls solve() once per test case, printing a marker and the answer after each one. Light tests share a run, a large test runs
 * alone; the runs of one submission go to the judge as one batch (in parallel). Each run has the problem's time limit for the
 * language. When a run is stopped, the case that was running hit the limit and the later ones did not run.
 *
 * <p>Must match scripts/codeground-bank/lib/judge.py and harness.py (the bank is checked with the same limits and chunks).
 */
@Component
public class CodeGroundJudge {

    /** Time limit per run = the problem's limit (C++) x multiplier + start-up allowance; Java 2x and Python 5x as on common judges. */
    static final Map<String, Double> MULTIPLIER = Map.of("cpp", 1.0, "java", 2.0, "javascript", 3.0, "python", 5.0);
    static final Map<String, Integer> STARTUP_MS = Map.of("cpp", 0, "java", 500, "javascript", 300, "python", 100);
    static final long MAX_CPU_MS = 10_000;
    static final int HEAVY = 64 * 1024;
    static final int CHUNK = 256 * 1024;
    static final int CHUNK_CASES = 64;
    /** stdout kept per run: the answers of a whole chunk plus what the student printed. */
    static final int MAX_OUTPUT = 1_048_576;
    static final String CASE = "##PROVEYU-CASE";
    static final String ANSWER = "##PROVEYU-ANSWER";

    public enum Status { PASSED, WRONG_ANSWER, TIME_LIMIT, RUNTIME_ERROR, NOT_RUN }

    /** actual: the answer printed; printed: what solve() printed while debugging; ms: the time solve() took (null if unfinished). */
    public record Outcome(Status status, String actual, String printed, String error, Double ms) {
        public boolean passed() {
            return status == Status.PASSED;
        }
    }

    /** compileError set = nothing ran. */
    public record Judged(String compileError, List<Outcome> outcomes) {}

    private final CodeExecutionService runner;
    private final String cppOptions;

    public CodeGroundJudge(CodeExecutionService runner, @Value("${codeground.judge.cpp-compiler-options:-O2}") String cppOptions) {
        this.runner = runner;
        this.cppOptions = cppOptions == null || cppOptions.isBlank() ? null : cppOptions.strip();
    }

    /** The CPU limit of one run in this language, in milliseconds. */
    public static long limitMs(int baseMs, String language) {
        return Math.min(MAX_CPU_MS, Math.round(baseMs * MULTIPLIER.getOrDefault(language, 5.0) + STARTUP_MS.getOrDefault(language, 500)));
    }

    /** Every language's limit, for the problem page. */
    public static Map<String, Long> limits(int baseMs) {
        return Map.of("cpp", limitMs(baseMs, "cpp"), "java", limitMs(baseMs, "java"), "javascript", limitMs(baseMs, "javascript"),
                "python", limitMs(baseMs, "python"));
    }

    /**
     * Runs the program on the tests. A test's expected output may be null (the student's own input): it then counts as passed when
     * the program printed an answer. Results come in the order of the tests.
     */
    public Judged judge(String language, String code, int baseMs, List<IoCase> tests) {
        List<List<Integer>> groups = chunks(tests);
        List<String> stdins = new ArrayList<>(groups.size());
        for (List<Integer> g : groups) {
            StringBuilder b = new StringBuilder().append(g.size()).append('\n');
            for (int i : g) b.append(tests.get(i).input()).append('\n');   // exact: a case ending in an empty line keeps it
            stdins.add(b.toString());
        }
        long limit = limitMs(baseMs, language);
        CodeExecutionService.Limits limits = new CodeExecutionService.Limits(limit / 1000.0, limit / 1000.0 * 2 + 2, MAX_OUTPUT,
                "cpp".equals(language) ? cppOptions : null);
        CodeExecutionService.Result r = runner.run(language, code, stdins, limits);
        if (r.compileError() != null) return new Judged(r.compileError(), List.of());

        Outcome[] out = new Outcome[tests.size()];
        for (int k = 0; k < groups.size(); k++) {
            List<Integer> g = groups.get(k);
            CodeExecutionService.Output o = r.outputs().get(k);
            String stdout = o.stdout() == null ? "" : o.stdout().replace("\r\n", "\n");
            boolean cut = stdout.length() >= MAX_OUTPUT - 16;
            List<Parsed> parsed = parse(stdout, g.size());
            for (int j = 0; j < g.size(); j++) {
                int i = g.get(j);
                Parsed p = parsed.get(j);
                String expected = tests.get(i).output();
                if (p.finished()) {
                    boolean ok = expected == null || CodeExecutionService.sameOutput(expected, p.answer());
                    out[i] = new Outcome(ok ? Status.PASSED : Status.WRONG_ANSWER, p.answer(), p.printed(), null, p.ms());
                } else if (p.started()) {
                    if (o.timedOut()) out[i] = new Outcome(Status.TIME_LIMIT, "", p.printed(), "Time limit exceeded", null);
                    else if (cut) out[i] = new Outcome(Status.RUNTIME_ERROR, "", p.printed(), "Output limit exceeded: print less while debugging", null);
                    else out[i] = new Outcome(Status.RUNTIME_ERROR, "", p.printed(), errorText(o), null);
                } else {
                    out[i] = new Outcome(Status.NOT_RUN, "", "", null, null);
                }
            }
        }
        return new Judged(null, List.of(out));
    }

    private static String errorText(CodeExecutionService.Output o) {
        String err = o.stderr() == null ? "" : o.stderr().strip();
        if (!err.isEmpty()) return err;
        return o.exitCode() != 0 ? "Exited with code " + o.exitCode() : "The program stopped before printing an answer";
    }

    /** Indexes of the tests, grouped into runs: a test over HEAVY bytes alone, lighter ones together, in order. */
    static List<List<Integer>> chunks(List<IoCase> tests) {
        List<List<Integer>> out = new ArrayList<>();
        List<Integer> cur = new ArrayList<>();
        long size = 0;
        for (int i = 0; i < tests.size(); i++) {
            IoCase t = tests.get(i);
            long weight = t.input().length() + (t.output() == null ? 0 : t.output().length());
            if (weight > HEAVY) {
                if (!cur.isEmpty()) {
                    out.add(cur);
                    cur = new ArrayList<>();
                    size = 0;
                }
                out.add(List.of(i));
                continue;
            }
            if (!cur.isEmpty() && (size + weight > CHUNK || cur.size() >= CHUNK_CASES)) {
                out.add(cur);
                cur = new ArrayList<>();
                size = 0;
            }
            cur.add(i);
            size += weight;
        }
        if (!cur.isEmpty()) out.add(cur);
        return out;
    }

    record Parsed(boolean started, boolean finished, String printed, String answer, Double ms) {}

    /** Splits a run's stdout at the case markers (see harness.py parse_output). */
    static List<Parsed> parse(String out, int count) {
        List<Parsed> res = new ArrayList<>(count);
        int pos = 0;
        for (int i = 0; i < count; i++) {
            String mark = "\n" + CASE + " " + i + "##\n";
            int at = out.indexOf(mark, pos);
            if (at < 0 && pos == 0 && out.startsWith(mark.substring(1))) {
                at = 0;
                mark = mark.substring(1);
            }
            if (at < 0) {
                res.add(new Parsed(false, false, "", "", null));
                continue;
            }
            int start = at + mark.length();
            int next = out.indexOf("\n" + CASE + " " + (i + 1) + "##\n", start);
            String seg = next < 0 ? out.substring(start) : out.substring(start, next);
            String amark = "\n" + ANSWER + " " + i + " ";
            int a = seg.lastIndexOf(amark);
            if (a < 0) {
                res.add(new Parsed(true, false, seg, "", null));
            } else {
                int end = seg.indexOf("##\n", a + amark.length());
                Double ms = null;
                if (end >= 0) {
                    try {
                        ms = Double.parseDouble(seg.substring(a + amark.length(), end));
                    } catch (NumberFormatException ignored) {
                        // a student printed something that looks like a marker: the time is not known
                    }
                }
                String answer = end >= 0 ? seg.substring(end + 3) : "";
                if (answer.endsWith("\n")) answer = answer.substring(0, answer.length() - 1);
                res.add(new Parsed(true, end >= 0, seg.substring(0, a), answer, ms));
            }
            pos = start;
        }
        return res;
    }
}
