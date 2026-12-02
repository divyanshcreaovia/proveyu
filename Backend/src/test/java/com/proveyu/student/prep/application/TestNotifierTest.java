package com.proveyu.student.prep.application;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class TestNotifierTest {
    @Test
    void oneTestIsNamed() {
        assertEquals("Results of \"Infosys screening\" are out. Open Placement tests to see your score.", TestNotifier.resultsMessage(List.of("Infosys screening")));
    }

    @Test
    void severalTestsGetOneSummary() {
        assertEquals("Results of 2 tests are out: \"TCS\", \"Wipro\". Open Placement tests to see your scores.", TestNotifier.resultsMessage(List.of("TCS", "Wipro")));
    }

    @Test
    void longListIsShortened() {
        assertEquals("Results of 5 tests are out: \"A\", \"B\", \"C\" and 2 more. Open Placement tests to see your scores.",
                TestNotifier.resultsMessage(List.of("A", "B", "C", "D", "E")));
    }
}
