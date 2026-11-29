package com.proveyu.student.codeground;

import com.proveyu.student.prep.application.CodeExecutionService;
import com.proveyu.student.prep.domain.PrepModel.IoCase;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class CodeGroundJudgeTest {

    /** A judge stand-in: "runs" a program that answers each case with its input doubled, and can stop at one case. */
    static final class FakeRunner implements CodeExecutionService {
        final List<String> stdins = new ArrayList<>();
        Limits limits;
        Integer stopAt;        // case index (within a run) where the program stops
        boolean timeout;       // how it stops: time limit, or a crash

        @Override
        public Result run(String language, String code, List<String> inputs) {
            return run(language, code, inputs, null);
        }

        @Override
        public Result run(String language, String code, List<String> inputs, Limits limits) {
            this.limits = limits;
            stdins.addAll(inputs);
            List<Output> outs = new ArrayList<>();
            for (String stdin : inputs) {
                String[] lines = stdin.split("\n", -1);
                int count = Integer.parseInt(lines[0]);
                StringBuilder out = new StringBuilder();
                boolean stopped = false;
                for (int i = 0; i < count; i++) {
                    out.append("\n##PROVEYU-CASE ").append(i).append("##\n");
                    out.append("debug ").append(i).append('\n');
                    if (stopAt != null && stopAt == i) {
                        stopped = true;
                        break;
                    }
                    long v = Long.parseLong(lines[1 + i].strip());
                    out.append("\n##PROVEYU-ANSWER ").append(i).append(" 1.5##\n").append(v * 2).append('\n');
                }
                outs.add(stopped ? new Output(out.toString(), timeout ? "" : "Segmentation fault", timeout ? 124 : 1, timeout)
                        : new Output(out.toString(), "", 0, false));
            }
            return new Result(null, outs);
        }
    }

    private static List<IoCase> tests(int n) {
        List<IoCase> t = new ArrayList<>();
        for (int i = 0; i < n; i++) t.add(new IoCase(String.valueOf(i), String.valueOf(i * 2)));
        return t;
    }

    @Test
    void passesWhenEveryAnswerMatches_andSendsOneRunForLightTests() {
        FakeRunner runner = new FakeRunner();
        CodeGroundJudge judge = new CodeGroundJudge(runner, "-O2");
        CodeGroundJudge.Judged j = judge.judge("cpp", "code", 1000, tests(50));
        assertThat(j.compileError()).isNull();
        assertThat(j.outcomes()).hasSize(50).allMatch(CodeGroundJudge.Outcome::passed);
        assertThat(j.outcomes().get(3).printed()).isEqualTo("debug 3\n");
        assertThat(j.outcomes().get(3).ms()).isEqualTo(1.5);
        assertThat(runner.stdins).hasSize(1);
        assertThat(runner.stdins.get(0)).startsWith("50\n0\n1\n");
        assertThat(runner.limits.cpuSeconds()).isEqualTo(1.0);
        assertThat(runner.limits.compilerOptions()).isEqualTo("-O2");
    }

    @Test
    void wrongAnswerIsPerCase() {
        FakeRunner runner = new FakeRunner();
        List<IoCase> t = new ArrayList<>(tests(5));
        t.set(2, new IoCase("2", "5"));
        CodeGroundJudge.Judged j = new CodeGroundJudge(runner, "").judge("python", "code", 1000, t);
        assertThat(j.outcomes().get(2).status()).isEqualTo(CodeGroundJudge.Status.WRONG_ANSWER);
        assertThat(j.outcomes().get(2).actual()).isEqualTo("4");
        assertThat(j.outcomes().stream().filter(CodeGroundJudge.Outcome::passed)).hasSize(4);
        assertThat(runner.limits.compilerOptions()).isNull();
        assertThat(runner.limits.cpuSeconds()).isEqualTo(5.1);   // python: 5 x 1000 ms + 100 ms
    }

    @Test
    void theCaseRunningAtTheTimeLimitTimesOut_andLaterOnesDidNotRun() {
        FakeRunner runner = new FakeRunner();
        runner.stopAt = 3;
        runner.timeout = true;
        CodeGroundJudge.Judged j = new CodeGroundJudge(runner, "").judge("java", "code", 1000, tests(6));
        assertThat(j.outcomes().subList(0, 3)).allMatch(CodeGroundJudge.Outcome::passed);
        assertThat(j.outcomes().get(3).status()).isEqualTo(CodeGroundJudge.Status.TIME_LIMIT);
        assertThat(j.outcomes().get(4).status()).isEqualTo(CodeGroundJudge.Status.NOT_RUN);
        assertThat(j.outcomes().get(5).status()).isEqualTo(CodeGroundJudge.Status.NOT_RUN);
    }

    @Test
    void aCrashIsARuntimeErrorWithTheMessage() {
        FakeRunner runner = new FakeRunner();
        runner.stopAt = 0;
        CodeGroundJudge.Judged j = new CodeGroundJudge(runner, "").judge("cpp", "code", 1000, tests(2));
        assertThat(j.outcomes().get(0).status()).isEqualTo(CodeGroundJudge.Status.RUNTIME_ERROR);
        assertThat(j.outcomes().get(0).error()).isEqualTo("Segmentation fault");
        assertThat(j.outcomes().get(0).printed()).isEqualTo("debug 0\n");
    }

    @Test
    void heavyTestsRunAlone_andCasesKeepTheirEmptyLastLine() {
        List<IoCase> t = new ArrayList<>(tests(3));
        t.add(1, new IoCase("1".repeat(70_000), null));
        List<List<Integer>> groups = CodeGroundJudge.chunks(t);
        assertThat(groups).containsExactly(List.of(0), List.of(1), List.of(2, 3));

        FakeRunner runner = new FakeRunner();
        List<IoCase> withEmpty = List.of(new IoCase("5\n", null));   // an int, then an empty array
        new CodeGroundJudge(runner, "").judge("cpp", "x", 1000, withEmpty);
        assertThat(runner.stdins.get(0)).isEqualTo("1\n5\n\n");
    }

    /** The stdout of real programs (the bank's C++ and Python references for two-sum, run by scripts/codeground-bank). */
    @Test
    void readsTheOutputOfRealStarterPrograms() throws Exception {
        com.fasterxml.jackson.databind.JsonNode f = new com.fasterxml.jackson.databind.ObjectMapper().readTree(
                getClass().getResourceAsStream("/codeground-judge-fixture.json"));
        List<IoCase> tests = new ArrayList<>();
        f.get("tests").forEach(t -> tests.add(new IoCase(t.get("input").asText(), t.get("output").asText())));
        for (String language : List.of("cpp", "python")) {
            String stdout = f.get("stdout").get(language).asText();
            CodeExecutionService runner = new CodeExecutionService() {
                @Override
                public Result run(String l, String c, List<String> inputs) {
                    return new Result(null, List.of(new Output(stdout, "", 0, false)));
                }

                @Override
                public Result run(String l, String c, List<String> inputs, Limits limits) {
                    assertThat(inputs).hasSize(1);   // all of these light tests go in one run
                    return run(l, c, inputs);
                }
            };
            CodeGroundJudge.Judged j = new CodeGroundJudge(runner, "-O2").judge(language, "code", f.get("timeLimitMs").asInt(), tests);
            assertThat(j.outcomes()).as(language).hasSize(tests.size()).allMatch(CodeGroundJudge.Outcome::passed);
            assertThat(j.outcomes()).as(language).allMatch(o -> o.ms() != null && o.printed().isEmpty());
        }
    }

    @Test
    void limitsFollowTheMultipliersAndTheCap() {
        assertThat(CodeGroundJudge.limitMs(1000, "cpp")).isEqualTo(1000);
        assertThat(CodeGroundJudge.limitMs(1000, "java")).isEqualTo(2500);
        assertThat(CodeGroundJudge.limitMs(1000, "javascript")).isEqualTo(3300);
        assertThat(CodeGroundJudge.limitMs(2000, "python")).isEqualTo(10_000);   // capped
    }
}
