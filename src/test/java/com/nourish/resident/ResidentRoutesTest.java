package com.nourish.resident;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import com.nourish.contract.ApiTest;
import org.junit.jupiter.api.Test;

/** Each route's answer must match the recording from the Python server. */
class ResidentRoutesTest extends ApiTest {

    @Test
    void listResidents() throws Exception {
        check(2, get("/api/residents")); // 02-residents.json
    }
}
