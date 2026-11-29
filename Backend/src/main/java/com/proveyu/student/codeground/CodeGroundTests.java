package com.proveyu.student.codeground;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.proveyu.student.prep.domain.PrepModel.IoCase;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Hidden tests of problem-bank problems (table code_ground_tests). They are large (up to a few MB per problem), so they are not
 * part of the content snapshot: they are read on Submit and kept for a short while for the most used problems.
 */
@Repository
@RequiredArgsConstructor
public class CodeGroundTests {

    private static final int CACHED_PROBLEMS = 24;
    private static final long CACHE_NANOS = 60_000_000_000L;

    private record Cached(List<IoCase> tests, long at) {}

    private final JdbcTemplate jdbc;
    private final ObjectMapper json;
    private final Map<String, Cached> cache = new LinkedHashMap<>(32, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, Cached> eldest) {
            return size() > CACHED_PROBLEMS;
        }
    };

    /** The hidden tests of this problem; empty when it has none stored. */
    public List<IoCase> hidden(String problemKey) {
        synchronized (cache) {
            Cached c = cache.get(problemKey);
            if (c != null && System.nanoTime() - c.at() < CACHE_NANOS) return c.tests();
        }
        List<IoCase> tests = jdbc.query("select hidden_tests from code_ground_tests where problem_key = ?",
                (rs, n) -> rs.getString(1), problemKey).stream().findFirst().map(this::read).orElse(List.of());
        synchronized (cache) {
            cache.put(problemKey, new Cached(tests, System.nanoTime()));
        }
        return tests;
    }

    public Optional<Integer> count(String problemKey) {
        List<IoCase> t = hidden(problemKey);
        return t.isEmpty() ? Optional.empty() : Optional.of(t.size());
    }

    public void delete(String problemKey) {
        jdbc.update("delete from code_ground_tests where problem_key = ?", problemKey);
        evict();
    }

    public void evict() {
        synchronized (cache) {
            cache.clear();
        }
    }

    private List<IoCase> read(String text) {
        try {
            return List.copyOf(json.readValue(text, new TypeReference<List<IoCase>>() {}));
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Stored hidden tests are unreadable", e);
        }
    }
}
