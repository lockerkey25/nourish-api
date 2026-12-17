package com.nourish.weight;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.nourish.contract.ApiTest;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

class WeightRoutesTest extends ApiTest {

    // Nothing is logged today, so weight_kg is null.
    @Test
    void weightOnADayWithNoLog() throws Exception {
        check(15, get("/api/residents/1/weight")); // 15-resident-1-weight.json
    }

    @Test
    void weightOnADayWithALog() throws Exception {
        var body = mvc.perform(get("/api/residents/1/weight?log_date=2026-12-10")).andReturn().getResponse().getContentAsString();

        org.assertj.core.api.Assertions.assertThat(body).contains("\"log_date\":\"2026-12-10\"").doesNotContain("\"weight_kg\":null");
    }

    private static MockHttpServletRequestBuilder logWeight(int residentId, String body) {
        return post("/api/residents/" + residentId + "/weight").contentType(MediaType.APPLICATION_JSON).content(body);
    }

    // @Transactional: the test's changes are undone when it ends, so other tests see the original data.
    @Test
    @Transactional
    void loggingAWeightTwiceOnTheSameDayOverwrites() throws Exception {
        check(39, logWeight(1, "{\"weight_kg\": 71.5}"));  // 39-log-weight.json
        check(40, logWeight(1, "{\"weight_kg\": 72.0}"));  // 40-log-weight-again-overwrites.json
        check(41, get("/api/residents/1/weight"));          // 41-resident-1-weight-after.json
    }

    @Test
    @Transactional
    void aWeightOutsideThe30To200RangeIsRejected() throws Exception {
        check(25, logWeight(1, "{\"weight_kg\": 10}"));   // 25-err-weight-too-low.json
    }

    @Test
    @Transactional
    void anUnknownResidentIsNotFound() throws Exception {
        check(26, logWeight(999999, "{\"weight_kg\": 70}")); // 26-err-weight-unknown-resident.json
    }

    // The range is checked before the resident, so an out-of-range weight for an unknown resident is a 422.
    @Test
    @Transactional
    void aMissingWeightIsRejected() throws Exception {
        var status = mvc.perform(logWeight(999999, "{}")).andReturn().getResponse().getStatus();

        org.assertj.core.api.Assertions.assertThat(status).isEqualTo(422);
    }

    @Test
    @Transactional
    void aWeightCanBeLoggedForAnotherDate() throws Exception {
        mvc.perform(logWeight(2, "{\"weight_kg\": 55.0, \"log_date\": \"2026-12-01\"}"));
        var body = mvc.perform(get("/api/residents/2/weight?log_date=2026-12-01")).andReturn().getResponse().getContentAsString();

        org.assertj.core.api.Assertions.assertThat(body).contains("\"weight_kg\":55.0");
    }
}

