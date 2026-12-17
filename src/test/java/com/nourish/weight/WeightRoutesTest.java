package com.nourish.weight;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import com.nourish.contract.ApiTest;
import org.junit.jupiter.api.Test;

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
}
