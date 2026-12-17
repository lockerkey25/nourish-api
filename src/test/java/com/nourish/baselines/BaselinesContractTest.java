package com.nourish.baselines;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Checks Baselines against the answers recorded from the Python server.
 *
 * It reads the real recordings in contract/responses/:
 *   02-residents.json                    the three residents (sex, birth date, conditions, ...)
 *   16/17/18-intake-history-resident-N   their latest weight and the targets Python worked out
 * then runs Baselines.targets on each resident and compares every number.
 *
 * This is the closest test to "does Java give the app the same answer as Python".
 * Maven runs tests from the project folder, so the relative path below finds the files.
 */
class BaselinesContractTest {

    private static final LocalDate RECORDED_ON = LocalDate.of(2026, 12, 11); // contract/CAPTURED_ON
    private static final Path RESPONSES = Path.of("contract/responses");
    private static final JsonMapper JSON = JsonMapper.builder().build();

    // Runs once for each number: resident 1, 2 and 3.
    @ParameterizedTest(name = "resident {0}")
    @ValueSource(ints = {1, 2, 3})
    void targetsMatchTheRecordedPythonAnswer(int residentId) {
        JsonNode resident = findResident(residentId);
        JsonNode history = body("%d-intake-history-resident-%d.json".formatted(15 + residentId, residentId));

        var profile = new ResidentProfile(
                resident.get("sex").asString(),
                LocalDate.parse(resident.get("dob").asString()),
                strings(resident.get("conditions")),
                strings(resident.get("diet_flags")));

        var actual = Baselines.targets(profile, latestWeight(history.get("weight_kg")), RECORDED_ON);
        JsonNode expected = history.get("targets");

        // Same nutrients, nothing missing and nothing extra
        assertThat(actual.keySet()).isEqualTo(new HashSet<>(expected.propertyNames()));
        // Same min and max for each one. A JSON null means "no limit".
        for (var entry : actual.entrySet()) {
            JsonNode recorded = expected.get(entry.getKey());
            assertThat(entry.getValue().min()).as(entry.getKey() + " min").isEqualTo(number(recorded.get("min")));
            assertThat(entry.getValue().max()).as(entry.getKey() + " max").isEqualTo(number(recorded.get("max")));
        }
    }

    // ---- helpers ----

    /** Every recording is {"status": 200, "body": ...}. This returns the body. */
    private static JsonNode body(String fileName) {
        return JSON.readTree(RESPONSES.resolve(fileName).toFile()).get("body");
    }

    private static JsonNode findResident(int id) {
        for (JsonNode resident : body("02-residents.json")) {
            if (resident.get("id").asInt() == id) {
                return resident;
            }
        }
        throw new IllegalStateException("resident " + id + " is not in 02-residents.json");
    }

    private static List<String> strings(JsonNode array) {
        List<String> result = new ArrayList<>();
        for (JsonNode element : array) {
            result.add(element.asString());
        }
        return result;
    }

    /** The newest weight that is not null. The list is oldest first, and today's entry may be empty. */
    private static Double latestWeight(JsonNode weights) {
        Double latest = null;
        for (JsonNode weight : weights) {
            if (!weight.isNull()) {
                latest = weight.asDouble();
            }
        }
        return latest;
    }

    /** A JSON number as a Double, or null for a JSON null. */
    private static Double number(JsonNode node) {
        return node.isNull() ? null : node.asDouble();
    }
}
