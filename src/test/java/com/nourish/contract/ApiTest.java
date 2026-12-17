package com.nourish.contract;

import static org.assertj.core.api.Assertions.assertThat;

import com.nourish.TestcontainersConfiguration;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.RequestBuilder;

/**
 * Base class for tests that call a route and compare the answer with the recording.
 *
 * Each test class that extends this shares one app and one PostgreSQL container, because
 * Spring reuses a context whose settings are identical. Tests that CHANGE data must not
 * extend this class, or the next test would see the changes. They use WriteApiTest.
 *
 * MockMvc is a pretend client: it sends requests straight into the app without opening a port.
 */
@SpringBootTest(properties = {"nourish.today=2026-12-11", "nourish.mode=mock", "nourish.dev-endpoints=true"})
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
public abstract class ApiTest {

    @Autowired
    protected MockMvc mvc;

    /**
     * Sends the request, then checks the answer against the recording with that number.
     * For example check(8, get("/api/meals/1")) compares with contract/responses/08-meal-1.json.
     */
    protected void check(int recording, RequestBuilder request) throws Exception {
        var expected = Contract.load(recording);
        var result = mvc.perform(request).andReturn().getResponse();
        List<String> problems = Contract.differences(
                expected, result.getStatus(), result.getContentAsString(StandardCharsets.UTF_8));

        assertThat(problems).as(expected.file()).isEmpty();
    }

    /** Like check(), but ignores some top-level fields, for example "analysis_id" (see Contract.differencesIgnoring). */
    protected void checkIgnoring(int recording, RequestBuilder request, String... fields) throws Exception {
        var expected = Contract.load(recording);
        var result = mvc.perform(request).andReturn().getResponse();
        List<String> problems = Contract.differencesIgnoring(
                expected, result.getStatus(), result.getContentAsString(StandardCharsets.UTF_8), java.util.Set.of(fields));

        assertThat(problems).as(expected.file()).isEmpty();
    }
}
