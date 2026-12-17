package com.nourish.history;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import com.nourish.contract.ApiTest;
import com.nourish.resident.ResidentRepository;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class HealthAssessmentRoutesTest extends ApiTest {

    @Autowired
    ResidentRepository residents;

    @Autowired
    IntakeHistoryService history;

    @Test
    void theMockAssessment() throws Exception {
        check(22, get("/api/residents/1/health-assessment")); // 22-health-assessment-resident-1.json
    }

    @Test
    void anUnknownResidentIsNotFound() throws Exception {
        var response = mvc.perform(get("/api/residents/999999/health-assessment")).andReturn().getResponse();

        assertThat(response.getStatus()).isEqualTo(404);
    }

    // Live Gemini reads these three texts, so they must be Python's, word for word. The expected texts
    // come from contract/dump_health_prompts.py, which runs the Python code on the same data.
    @Test
    void theTextsSentToTheAiMatchPython() throws Exception {
        JsonNode expected = JsonMapper.builder().build().readTree(Path.of("src/test/resources/prompts/health-prompts.json").toFile());

        for (int id = 1; id <= 3; id++) {
            var resident = residents.find(id).orElseThrow();
            var prompts = HealthAssessmentService.prompts(resident, history.history(resident, 30), 30,
                    java.time.LocalDate.of(2026, 12, 11));

            JsonNode python = expected.get(String.valueOf(id));
            assertThat(prompts.profile()).as("profile of resident " + id).isEqualTo(python.get("profile").asString());
            assertThat(prompts.nutrients()).as("nutrients of resident " + id).isEqualTo(python.get("nutrients").asString());
            assertThat(prompts.signals()).as("signals of resident " + id).isEqualTo(python.get("signals").asString());
        }
    }
}
