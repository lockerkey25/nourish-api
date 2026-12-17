package com.nourish.supplement;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import com.nourish.contract.ApiTest;
import org.junit.jupiter.api.Test;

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
}
