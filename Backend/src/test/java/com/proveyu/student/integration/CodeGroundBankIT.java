package com.proveyu.student.integration;

import com.fasterxml.jackson.databind.JsonNode;
import com.proveyu.student.codeground.CodeGroundContent;
import com.proveyu.student.codeground.CodeGroundTests;
import com.proveyu.student.prep.application.CodeExecutionService;
import com.proveyu.support.IntegrationTestBase;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

/**
 * Problem-bank problems (harness 2), as the SQL export writes them: one run judges many cases, the first failing test decides the
 * verdict, hidden tests come from code_ground_tests, the problem page shows the limits. The judge is faked: it "runs" a program that
 * doubles its input, printing the case markers the real starters print.
 */
@TestPropertySource(properties = {"code.execution.rate-limit-seconds=0", "code.ground.leaderboard-cache-seconds=0"})
class CodeGroundBankIT extends IntegrationTestBase {

    private static final String BASE = "/api/v1/college/student/code-ground";
    private static final String SVG = "<svg xmlns=\"http://www.w3.org/2000/svg\" viewBox=\"0 0 100 40\"><rect x=\"1\" y=\"1\" width=\"98\" height=\"38\"/></svg>";

    @MockBean private CodeExecutionService runner;
    @Autowired private CodeGroundContent content;
    @Autowired private CodeGroundTests bankTests;
    @Autowired private JdbcTemplate jdbc;

    /** Answers each case with 2 x input; a case whose input is wrongAt gets a wrong answer, one equal to stopAt stops the run. */
    private void judge(String wrongAt, String stopAt, boolean timeout) {
        when(runner.run(anyString(), anyString(), anyList(), any(CodeExecutionService.Limits.class))).thenAnswer(call -> {
            List<String> stdins = call.getArgument(2);
            List<CodeExecutionService.Output> outs = new ArrayList<>();
            for (String stdin : stdins) {
                String[] lines = stdin.split("\n", -1);
                int n = Integer.parseInt(lines[0]);
                StringBuilder out = new StringBuilder();
                boolean stopped = false;
                for (int i = 0; i < n; i++) {
                    String in = lines[1 + i].strip();
                    out.append("\n##PROVEYU-CASE ").append(i).append("##\n");
                    if (in.equals(stopAt)) {
                        stopped = true;
                        break;
                    }
                    long v = Long.parseLong(in) * 2 + (in.equals(wrongAt) ? 1 : 0);
                    out.append("\n##PROVEYU-ANSWER ").append(i).append(" 2.5##\n").append(v).append('\n');
                }
                outs.add(stopped ? new CodeExecutionService.Output(out.toString(), "", timeout ? 124 : 1, timeout)
                        : new CodeExecutionService.Output(out.toString(), "", 0, false));
            }
            return new CodeExecutionService.Result(null, outs);
        });
    }

    private void insertBankProblem() {
        String guide = "[{\"level\":\"Beginner\",\"tag\":\"Pattern\",\"title\":\"Doubling\",\"points\":[\"Multiply by two.\"],\"code\":null,"
                + "\"visual\":{\"svg\":" + com.fasterxml.jackson.databind.node.TextNode.valueOf(SVG) + ",\"caption\":\"Two boxes\"},"
                + "\"pattern\":\"Doubling\",\"problems\":[\"bank-double\"]}]";
        jdbc.update("insert into code_ground_topics (topic_key, title, summary, guide, position, prerequisites) values (?, ?, ?, ?, ?, ?)"
                + " on duplicate key update guide = values(guide)", "bank-test", "Bank test", "A bank topic", guide, 99, "basics");
        String spec = "{\"key\":\"bank-double\",\"topicKey\":\"bank-test\",\"title\":\"Double it\",\"difficulty\":\"EASY\","
                + "\"statement\":\"Return 2n.\\n\\nConstraints: 0 <= n <= 100\",\"args\":[{\"name\":\"n\",\"type\":\"int\"}],\"returnType\":\"int\","
                + "\"hint\":\"Add n to itself.\",\"note\":null,\"tests\":[{\"input\":\"2\",\"output\":\"4\"},{\"input\":\"3\",\"output\":\"6\"}],"
                + "\"hiddenTests\":[],\"solution\":{\"language\":\"cpp\",\"code\":\"int main(){}\"},\"harness\":2,"
                + "\"starters\":{\"python\":\"def solve(n):\\n    pass\\n\",\"javascript\":\"function solve(n) {}\",\"java\":\"public class Main {}\","
                + "\"cpp\":\"int solve(int n) { return 0; }\"},\"inputFormat\":[\"n: an integer\"],\"timeLimitMs\":1000,\"pattern\":\"Doubling\","
                + "\"hiddenCount\":3,\"position\":1}";
        jdbc.update("insert into code_ground_problems (problem_key, topic_key, spec, published_spec) values (?, ?, ?, ?)"
                + " on duplicate key update spec = values(spec), published_spec = values(published_spec)", "bank-double", "bank-test", spec, spec);
        jdbc.update("insert into code_ground_tests (problem_key, hidden_tests) values (?, ?) on duplicate key update hidden_tests = values(hidden_tests)",
                "bank-double", "[{\"input\":\"5\",\"output\":\"10\"},{\"input\":\"7\",\"output\":\"14\"},{\"input\":\"9\",\"output\":\"18\"}]");
        bankTests.evict();
        content.refresh();
    }

    @Test
    void bankProblemsAreJudgedOnAllTestsInOneGo() throws Exception {
        insertBankProblem();
        String tpo = registerCollege("cgb");
        String branch = addBranch(tpo, "CSE");
        String email = addStudent(tpo, branch, "B" + uid(), 8.0, 0).get("email").asText();
        String student = activate(email);

        JsonNode topic = null;
        for (JsonNode t : get(BASE, student).data().get("topics")) if (t.get("key").asText().equals("bank-test")) topic = t;
        assertThat(topic).isNotNull();
        assertThat(topic.get("prerequisites").get(0).asText()).isEqualTo("basics");
        assertThat(topic.get("problems").get(0).get("pattern").asText()).isEqualTo("Doubling");

        JsonNode guide = get(BASE + "/topics/bank-test/guide", student).data();
        assertThat(guide.get("slides").get(0).get("level").asText()).isEqualTo("Beginner");
        assertThat(guide.get("slides").get(0).get("visual").get("svg").asText()).startsWith("<svg");
        assertThat(guide.get("slides").get(0).get("problems").get(0).asText()).isEqualTo("bank-double");

        JsonNode p = get(BASE + "/problems/bank-double", student).data();
        assertThat(p.get("testCount").asInt()).isEqualTo(2);
        assertThat(p.get("hiddenCount").asInt()).isEqualTo(3);
        assertThat(p.get("examples")).hasSize(2);
        assertThat(p.get("timeLimitMs").asInt()).isEqualTo(1000);
        assertThat(p.get("limits").get("cpp").asLong()).isEqualTo(1000);
        assertThat(p.get("limits").get("python").asLong()).isEqualTo(5100);
        assertThat(p.get("starters").get("cpp").asText()).contains("int solve(int n)");

        // Run on the student's own input: the answer, no verdict
        judge(null, null, false);
        JsonNode run = post(BASE + "/problems/bank-double/run", student, Map.of("language", "cpp", "code", "x", "input", "21")).data();
        assertThat(run.get("actual").asText()).isEqualTo("42");
        assertThat(run.get("passed").isNull()).isTrue();
        assertThat(run.get("ms").asDouble()).isEqualTo(2.5);

        // a wrong answer on one hidden test
        judge("7", null, false);
        JsonNode wrong = post(BASE + "/problems/bank-double/submit", student, Map.of("language", "java", "code", "x")).data();
        assertThat(wrong.get("verdict").asText()).isEqualTo("WRONG_ANSWER");
        assertThat(wrong.get("passedCount").asInt()).isEqualTo(4);
        assertThat(wrong.get("totalCount").asInt()).isEqualTo(5);
        assertThat(wrong.get("hidden").get(1).get("status").asText()).isEqualTo("WRONG_ANSWER");
        assertThat(wrong.get("solved").asBoolean()).isFalse();

        // too slow on the last hidden test: time limit, earlier tests still count as passed
        judge(null, "9", true);
        JsonNode slow = post(BASE + "/problems/bank-double/submit", student, Map.of("language", "python", "code", "x")).data();
        assertThat(slow.get("verdict").asText()).isEqualTo("TIME_LIMIT");
        assertThat(slow.get("passedCount").asInt()).isEqualTo(4);
        assertThat(slow.get("hidden").get(2).get("status").asText()).isEqualTo("TIME_LIMIT");

        // everything right: accepted and solved, with the slowest time
        judge(null, null, false);
        JsonNode ok = post(BASE + "/problems/bank-double/submit", student, Map.of("language", "cpp", "code", "x")).data();
        assertThat(ok.get("verdict").asText()).isEqualTo("ACCEPTED");
        assertThat(ok.get("allPassed").asBoolean()).isTrue();
        assertThat(ok.get("solved").asBoolean()).isTrue();
        assertThat(ok.get("passedCount").asInt()).isEqualTo(5);
        assertThat(ok.get("runtimeMs").asDouble()).isEqualTo(2.5);
        JsonNode history = get(BASE + "/problems/bank-double/submissions", student).data();
        assertThat(history.get(0).get("verdict").asText()).isEqualTo("ACCEPTED");
        assertThat(history.get(0).get("total").asInt()).isEqualTo(5);
    }

    /** Other tests count the topics: take the bank topic out again. */
    @org.junit.jupiter.api.AfterEach
    void removeBankProblem() {
        jdbc.update("delete from code_ground_tests where problem_key = 'bank-double'");
        jdbc.update("delete from code_ground_problems where problem_key = 'bank-double'");
        jdbc.update("delete from code_ground_topics where topic_key = 'bank-test'");
        bankTests.evict();
        content.refresh();
    }

    private String activate(String email) throws Exception {
        String roll = jdbc.queryForObject("select roll_number from college_students where email = ?", String.class, email);
        var start = post("/api/v1/college/auth/student-signup", null, Map.of("email", email, "rollNumber", roll));
        post("/api/v1/auth/reset-password", null, Map.of("email", email, "resetToken", start.data().get("devOtp").asText(), "newPassword", "Student123"));
        return login(email, "Student123");
    }
}
