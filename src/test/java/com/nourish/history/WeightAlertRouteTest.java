package com.nourish.history;

import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.nourish.TestcontainersConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

/** Log a much lower weight, then check the alert reaches the answer the app reads. */
@SpringBootTest(properties = {"nourish.today=2026-12-11", "nourish.mode=mock"})
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class WeightAlertRouteTest {

    @Autowired
    MockMvc mvc;

    @Test
    @Transactional // undo the logged weight afterwards
    void aSharpDropShowsAsASevereAlert() throws Exception {
        mvc.perform(post("/api/residents/1/weight").contentType(MediaType.APPLICATION_JSON)
                .content("{\"weight_kg\": 70}")).andExpect(status().isOk());

        mvc.perform(get("/api/residents/1/intake-history"))
                .andExpect(jsonPath("$.summary.severe_alerts", hasItem("Weight loss")));
    }
}
