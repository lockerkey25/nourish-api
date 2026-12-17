package com.nourish.supplement;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.nourish.contract.ApiTest;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

class SupplementRoutesTest extends ApiTest {

    @Test
    void theSupplementCatalogue() throws Exception {
        check(13, get("/api/supplements")); // 13-supplements.json
    }

    // Every supplement, with how many tablets this resident had on the day (0 if none logged).
    @Test
    void aResidentsSupplementsToday() throws Exception {
        check(14, get("/api/residents/1/supplements")); // 14-resident-1-supplements.json
    }

    private static MockHttpServletRequestBuilder logSupplements(int residentId, String body) {
        return post("/api/residents/" + residentId + "/supplements").contentType(MediaType.APPLICATION_JSON).content(body);
    }

    // The body maps supplement id to tablets: 2 tablets of Vitamin C (id 1), 1 of Vitamin B12 (id 3).
    @Test
    @Transactional
    void loggingSupplementsThenReadingThemBack() throws Exception {
        check(42, logSupplements(1, "{\"1\": 2, \"3\": 1}")); // 42-log-supplements.json
        check(43, get("/api/residents/1/supplements"));         // 43-resident-1-supplements-after.json
    }

    @Test
    @Transactional
    void loggingAgainReplacesTheTabletCount() throws Exception {
        mvc.perform(logSupplements(1, "{\"1\": 2}"));
        mvc.perform(logSupplements(1, "{\"1\": 5}"));
        var body = mvc.perform(get("/api/residents/1/supplements")).andReturn().getResponse().getContentAsString();

        org.assertj.core.api.Assertions.assertThat(body).contains("\"name\":\"Vitamin C\",\"nutrient\":\"vitamin_c_mg\",\"unit\":\"mg\",\"amount_per_tablet\":500.0,\"tablets\":5");
    }

    @Test
    @Transactional
    void anUnknownResidentIsNotFound() throws Exception {
        var response = mvc.perform(logSupplements(999999, "{\"1\": 2}")).andReturn().getResponse();

        org.assertj.core.api.Assertions.assertThat(response.getStatus()).isEqualTo(404);
        org.assertj.core.api.Assertions.assertThat(response.getContentAsString()).isEqualTo("{\"detail\":\"resident not found\"}");
    }

    // Python crashed here with a 500. A clear 422 is better and the app only needs "not OK".
    @Test
    @Transactional
    void anUnknownSupplementIsRejected() throws Exception {
        var status = mvc.perform(logSupplements(1, "{\"99\": 2}")).andReturn().getResponse().getStatus();

        org.assertj.core.api.Assertions.assertThat(status).isEqualTo(422);
    }
}

