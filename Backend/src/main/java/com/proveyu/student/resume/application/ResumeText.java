package com.proveyu.student.resume.application;

import com.fasterxml.jackson.databind.JsonNode;

import java.util.ArrayList;
import java.util.List;

/**
 * The resume as plain text, in the order an ATS reads it (name, contact line, then each visible section top to bottom).
 * Used to score a resume that has no PDF yet, and to give the AI the content of the resume.
 */
public final class ResumeText {

    private ResumeText() {}

    public static String from(JsonNode data) {
        List<String> out = new ArrayList<>();
        JsonNode b = data.path("basics");
        add(out, text(b, "name"));
        add(out, text(b, "headline"));
        List<String> contact = new ArrayList<>();
        for (String k : new String[]{"email", "phone", "location", "linkedin", "github", "website"}) {
            String v = text(b, k);
            if (!v.isEmpty()) contact.add(v);
        }
        add(out, String.join(" | ", contact));
        for (JsonNode s : data.path("sections")) {
            if (!s.path("visible").asBoolean(true)) continue;
            JsonNode items = s.path("items");
            if (!items.isArray() || items.isEmpty()) continue;
            add(out, text(s, "title").toUpperCase());
            String type = text(s, "type");
            for (JsonNode it : items) {
                if (type.equals("summary")) { add(out, strip(text(it, "text"))); continue; }
                if (type.equals("skills")) {
                    String label = text(it, "title");
                    add(out, (label.isEmpty() ? "" : label + ": ") + strip(text(it, "text")));
                    continue;
                }
                List<String> head = new ArrayList<>();
                for (String k : new String[]{"title", "subtitle", "location", "meta"}) {
                    String v = text(it, k);
                    if (!v.isEmpty()) head.add(v);
                }
                String dates = dates(it);
                if (!dates.isEmpty()) head.add(dates);
                add(out, String.join(" | ", head));
                String body = strip(text(it, "text"));
                if (!body.isEmpty()) add(out, body);
                for (JsonNode bl : it.path("bullets")) add(out, "• " + strip(bl.asText("")));
            }
        }
        return String.join("\n", out);
    }

    public static String dates(JsonNode it) {
        String start = text(it, "start"), end = text(it, "end");
        if (start.isEmpty() && end.isEmpty()) return "";
        if (it.path("current").asBoolean(false) || end.isEmpty()) return start + " - Present";
        return start.isEmpty() ? end : start + " - " + end;
    }

    static String text(JsonNode n, String field) {
        JsonNode v = n.path(field);
        return v.isMissingNode() || v.isNull() ? "" : v.asText("").trim();
    }

    /** Removes the **bold** markers the editor allows inside text. */
    static String strip(String s) {
        return s == null ? "" : s.replace("**", "").trim();
    }

    private static void add(List<String> out, String line) {
        if (line != null && !line.isBlank()) out.add(line);
    }
}
