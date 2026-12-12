/*
 * =====================================================================
 * WHY TESTS?
 *   A test is code that runs your code and checks the result. After any
 *   change, one command tells you whether something broke.
 *
 * TDD (test-driven development)
 *   Red (failing test) -> Green (make it pass) -> Refactor (tidy up).
 *
 * KINDS OF TEST
 *   Unit test        one class, no Spring. Fastest.
 *   Slice test       one layer of Spring. This file: only the web layer.
 *   Integration test the whole app (NourishApiApplicationTests). It needs
 *                    Docker here because it starts a real database.
 *
 * Run just this file:  ./mvnw test -Dtest=HealthControllerTest
 * =====================================================================
 */
package com.nourish;

import org.junit.jupiter.api.Test; // JUnit: the library that finds and runs tests
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.web.servlet.MockMvc;

// "import static" lets us write get(...) instead of MockMvcRequestBuilders.get(...)
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*; // * = all of them

@WebMvcTest(HealthController.class) // start only the web layer, for this one controller. No database.
@EnableConfigurationProperties(NourishProperties.class) // the web slice skips settings records, so ask for this one
class HealthControllerTest {

    @Autowired // "Spring, give me this object" (dependency injection)
    MockMvc mockMvc; // a pretend client: sends requests without starting a real server

    @Test // marks a method JUnit should run
    void healthReturnsOkTrue() throws Exception { // void = returns nothing; throws Exception = errors fail the test
        mockMvc.perform(get("/api/health"))              // 1. send the request
                .andExpect(status().isOk())              // 2. expect HTTP 200 (success)
                .andExpect(jsonPath("$.ok").value(true))  // 3. expect field "ok" to be true; $ = top of the JSON
                .andExpect(jsonPath("$.mode").value("mock"))  // 4. same values the Python API returned,
                .andExpect(jsonPath("$.model").value("gemini-3.8-flash")); // see contract/responses/01-health.json
    }
}
