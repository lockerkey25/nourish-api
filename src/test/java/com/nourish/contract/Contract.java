package com.nourish.contract;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Reads the answers recorded from the Python server (contract/responses/) and says whether
 * an answer from the Java server counts as "the same". The rules are in contract/README.md:
 *
 *   1. The status code must match exactly.
 *   2. A success body must match as JSON: key order does not matter, and 2000 equals 2000.0.
 *   3. A hand-written error ({"detail": "text"}) must match the text, because the app shows it.
 *   4. A framework validation error ({"detail": [ ... ]}) only needs the same status.
 */
public final class Contract {

    private static final Path DIR = Path.of("contract/responses");
    private static final JsonMapper JSON = JsonMapper.builder().build();

    private Contract() {}

    /** One recorded answer. */
    public record Recorded(String file, int status, JsonNode body) {}

    /** Loads the recording whose file name starts with the number, e.g. load(8) reads 08-meal-1.json. */
    public static Recorded load(int number) {
        String prefix = "%02d-".formatted(number);
        try (Stream<Path> files = Files.list(DIR)) {
            Path file = files.filter(p -> p.getFileName().toString().startsWith(prefix)).findFirst()
                    .orElseThrow(() -> new IllegalStateException("no recording starts with " + prefix));
            JsonNode root = JSON.readTree(file.toFile());
            return new Recorded(file.getFileName().toString(), root.get("status").asInt(), root.get("body"));
        } catch (java.io.IOException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Parses a response body. Returns a JSON string node holding the raw text if it is not JSON. */
    public static JsonNode parse(String body) {
        try {
            return JSON.readTree(body);
        } catch (RuntimeException e) {
            return JSON.valueToTree(body);
        }
    }

    /** What is different between the recording and the answer? An empty list means the same. */
    public static List<String> differences(Recorded expected, int actualStatus, String actualBody) {
        List<String> problems = new ArrayList<>();
        if (expected.status() != actualStatus) {
            problems.add("status: expected " + expected.status() + " but was " + actualStatus);
            return problems;
        }
        JsonNode expectedDetail = expected.body().isObject() ? expected.body().get("detail") : null;
        if (expectedDetail != null && expectedDetail.isArray()) {
            return problems; // framework validation error: the status is enough
        }
        compare("$", expected.body(), withoutNewAlerts(parse(actualBody)), problems);
        return problems;
    }

    // Java has one alert Python never had (see README.md, "Deliberate differences").
    // Only that one entry is removed, so every other alert must still match.
    private static JsonNode withoutNewAlerts(JsonNode body) {
        if (body.path("summary").path("severe_alerts") instanceof tools.jackson.databind.node.ArrayNode alerts) {
            for (int i = alerts.size() - 1; i >= 0; i--) {
                if (alerts.get(i).asString().equals("Weight loss")) {
                    alerts.remove(i);
                }
            }
        }
        return body;
    }

    /**
     * Like differences(), but leaves out some top-level fields on both sides.
     * For a field the test cannot control, such as an id that comes from a counter shared by all tests.
     */
    public static List<String> differencesIgnoring(Recorded expected, int actualStatus, String actualBody, Set<String> fields) {
        JsonNode expectedBody = expected.body().deepCopy();
        JsonNode actual = parse(actualBody).deepCopy();
        if (expectedBody instanceof tools.jackson.databind.node.ObjectNode object) {
            object.remove(fields);
        }
        if (actual instanceof tools.jackson.databind.node.ObjectNode object) {
            object.remove(fields);
        }
        return differences(new Recorded(expected.file(), expected.status(), expectedBody), actualStatus, actual.toString());
    }

    private static void compare(String path, JsonNode expected, JsonNode actual, List<String> problems) {
        if (problems.size() >= 10) {
            return; // enough to see what is wrong
        }
        if (expected.isNumber() && actual.isNumber()) {
            if (expected.asDouble() != actual.asDouble()) {
                problems.add(path + ": expected " + expected + " but was " + actual);
            }
        } else if (expected.isObject() && actual.isObject()) {
            for (String name : expected.propertyNames()) {
                if (!actual.has(name)) {
                    problems.add(path + "." + name + ": missing");
                } else {
                    compare(path + "." + name, expected.get(name), actual.get(name), problems);
                }
            }
            for (String name : actual.propertyNames()) {
                if (!expected.has(name)) {
                    problems.add(path + "." + name + ": not expected");
                }
            }
        } else if (expected.isArray() && actual.isArray()) {
            if (expected.size() != actual.size()) {
                problems.add(path + ": expected " + expected.size() + " items but was " + actual.size());
                return;
            }
            for (int i = 0; i < expected.size(); i++) {
                compare(path + "[" + i + "]", expected.get(i), actual.get(i), problems);
            }
        } else if (!expected.equals(actual)) {
            problems.add(path + ": expected " + expected + " but was " + actual);
        }
    }
}
