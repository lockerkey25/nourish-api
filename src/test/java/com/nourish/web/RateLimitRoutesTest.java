package com.nourish.web;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.nourish.TestcontainersConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

/** The limit through the real app, set to 1 so the second AI call is refused. */
@SpringBootTest(properties = {"nourish.mode=mock", "nourish.ai-limit-per-hour=1"})
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class RateLimitRoutesTest {

    @Autowired
    MockMvc mvc;

    @Test
    void aiRoutesAreLimitedAndOtherRoutesAreNot() throws Exception {
        mvc.perform(get("/api/residents/1/health-assessment")).andExpect(status().isOk());
        mvc.perform(get("/api/residents/1/health-assessment"))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.detail").exists());

        mvc.perform(get("/api/residents")).andExpect(status().isOk());
    }
}
