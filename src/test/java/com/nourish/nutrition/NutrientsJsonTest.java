package com.nourish.nutrition;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.json.AutoConfigureJson;
import org.springframework.boot.test.context.SpringBootTest;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * The JSON field names must be exactly what the phone app reads, for example "vitamin_c_mg".
 *
 * Jackson's snake_case setting does not split two capital letters in a row, so the Java name
 * vitaminCMg would become "vitamin_cmg". Those fields need an explicit name. This test uses the
 * JsonMapper Spring builds from application.properties, so it also checks the snake_case setting.
 */
@SpringBootTest(classes = com.nourish.NourishApiApplication.class,
        webEnvironment = SpringBootTest.WebEnvironment.NONE,
        properties = {"spring.autoconfigure.exclude="
                + "org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration,"
                + "org.springframework.boot.flyway.autoconfigure.FlywayAutoConfiguration"})
class NutrientsJsonTest {

    @Autowired
    JsonMapper json;

    @Test
    void everyFieldHasTheNameTheAppExpects() {
        JsonNode node = json.valueToTree(Nutrients.ZERO);
        List<String> names = new ArrayList<>(node.propertyNames());

        assertThat(names).containsExactlyInAnyOrder(
                "kcal", "protein_g", "fat_g", "cholesterol_mg", "iron_mg", "calcium_mg",
                "sodium_mg", "sugar_g", "vitamin_c_mg", "vitamin_d_mcg", "vitamin_b12_mcg");
    }
}
